package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.FieldChange;
import de.vera.next.mandate.internal.MandateService.VersionStepResult;
import de.vera.next.organisation.VersionRules;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * Versions of the insurance certificate (020 US1, US3, US4, US5; research R1, R4 to R7): open,
 * close, discard and reset of the open version, and the closed versions with summary and history.
 * The content of the mandate is the draft while a version is open; every closed version is an
 * unchangeable snapshot in {@link MandateVersionStore}.
 */
@Service
public class MandateVersions {

  /** Time zone of calendar days. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Longest ID of an element to reset. */
  private static final int MAX_ITEM_ID = 64;

  /** Random bytes of a version ID. */
  private static final int ID_BYTES = 16;

  private final MandateService mandates;
  private final MandateVersionStore versions;
  private final ContentProtection protection;
  private final MandatePhotoStore photos;
  private final VersionRules rules;
  private final HandoverDates handoverDates;
  private final VersionDocuments documents;
  private final MandateVersionDocumentStore documentStore;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param mandates the mandates
   * @param versions the closed versions
   * @param protection the encryption
   * @param photos the photos, to keep only existing ones on restored positions
   * @param rules the valid-from limit set by administrators (FR-019)
   * @param handoverDates the rule for the handover (033 FR-007)
   * @param documents the creation of the PDF of a version (021)
   * @param documentStore the stored PDFs (021)
   * @param clock time source
   */
  MandateVersions(
      MandateService mandates,
      MandateVersionStore versions,
      ContentProtection protection,
      MandatePhotoStore photos,
      VersionRules rules,
      HandoverDates handoverDates,
      VersionDocuments documents,
      MandateVersionDocumentStore documentStore,
      Clock clock) {
    this.documents = documents;
    this.documentStore = documentStore;
    this.mandates = mandates;
    this.versions = versions;
    this.protection = protection;
    this.photos = photos;
    this.rules = rules;
    this.handoverDates = handoverDates;
    this.clock = clock;
  }

  /**
   * Opens a new version from the last closed one: „Versicherungsschein aktualisieren“ (FR-002).
   *
   * @param id the mandate
   * @param version the version of the mandate the step is based on
   * @return the mandate after the step
   * @throws StateConflictException {@code VERSION_ALREADY_OPEN}, {@code ARCHIVED}, {@code
   *     STALE_VERSION} or {@code ZEROED} while a termination with a version of 0,00 € counts (045
   *     FR-007)
   */
  public MandateView open(String id, long version) {
    return mandates.versionStep(
        id,
        version,
        (current, stored, now) -> {
          if (current.openVersion() != null) {
            throw new StateConflictException("VERSION_ALREADY_OPEN");
          }
          ZeroVersions.requireNotZeroed(current);
          // A mandate without any version predates the versioning; the start of the application
          // gives it version 1 first (research R8). Until then it cannot be opened.
          int number =
              versions
                  .nextNumber(current.id())
                  .orElseThrow(() -> new StateConflictException("STALE_VERSION"));
          return new VersionStepResult(
              stored.content(),
              new OpenVersion(number, now),
              null,
              ChangeAction.VERSION_OPENED,
              List.of(new FieldChange("versionNumber", null, Integer.toString(number))),
              UsageKind.MANDATE_CHANGE,
              null,
              current.documentsHandedOverOn());
        });
  }

  /**
   * Closes the open version (FR-005, FR-006, FR-011): stores the snapshot with all master data as
   * they are now, the summary, the kind and the totals; the version can no longer be changed. The
   * closing of version 1 stores the handover of the documents with it (033 FR-006); it is the only
   * way to set that date; afterwards only {@link HandoverCorrections} changes it. A version whose
   * policyholder changed stores an own handover with that change (042 FR-008).
   *
   * @param id the mandate
   * @param version the version of the mandate the step is based on
   * @param validFrom the valid-from date from version 2 as ISO text; ignored for version 1, which
   *     takes the valid-from date of the mandate
   * @param documentsHandedOverOn the handover of policy and statutes as ISO text; required for
   *     version 1 and for a version whose policyholder changed, not allowed for other versions and
   *     for version 1 of a mandate taken over from the old system
   * @return the mandate after the step
   * @throws StateConflictException {@code VERSION_NOT_OPEN}, {@code ARCHIVED} or {@code
   *     STALE_VERSION}
   * @throws ValidationFailedException field {@code validFrom} with {@code REQUIRED}, {@code FORMAT}
   *     or {@code DATE_RANGE}; field {@code documentsHandedOverOn} with {@code REQUIRED}, {@code
   *     FORMAT}, {@code DATE_RANGE} or {@code NOT_ALLOWED}; field {@code version} with {@code
   *     NO_CHANGES}
   */
  public MandateView close(
      String id, long version, @Nullable String validFrom, @Nullable String documentsHandedOverOn) {
    return mandates.versionStep(
        id,
        version,
        (current, draft, now) -> {
          OpenVersion open = requireOpen(current);
          LocalDate handover = handover(open, documentsHandedOverOn, draft.content());
          StoredContent stored = withHandover(open, handover, draft);
          Optional<MandateVersion> previous = versions.latest(current);
          MandateContent base = previous.map(p -> snapshot(current, p).content()).orElse(null);
          VersionSummary summary = VersionChanges.between(base, stored.content());
          LocalDate from =
              open.number() == 1
                  ? stored.content().validFrom()
                  : validFrom(validFrom, previous.map(MandateVersion::validFrom).orElse(null));
          if (open.number() > 1 && summary.isEmpty()) {
            throw new ValidationFailedException(List.of(new FieldError("version", "NO_CHANGES")));
          }
          MandateVersion closed = closed(current, open, now, from, summary, stored);
          // The PDF is created before the transaction and stored with the version (021 FR-002).
          VersionDocument document = documents.create(current, closed, stored);
          return new VersionStepResult(
              stored.content(),
              null,
              closed,
              ChangeAction.VERSION_CLOSED,
              List.of(
                  new FieldChange("versionNumber", null, Integer.toString(open.number())),
                  new FieldChange("versionValidFrom", null, from.toString())),
              UsageKind.MANDATE_CHANGE,
              document,
              open.number() == 1 && handover != null ? handover : current.documentsHandedOverOn());
        });
  }

  /**
   * Builds the snapshot of a version that is closed now, encrypted for its mandate and number.
   *
   * @param current the mandate
   * @param open number and start of the version
   * @param now the time of the closing
   * @param from from when the version applies
   * @param summary the changes against the previous version
   * @param stored the state to keep
   * @return the closed version
   */
  @SuppressWarnings("TooManyParameters") // the parts of one version
  MandateVersion closed(
      MandateDocument current,
      OpenVersion open,
      Instant now,
      LocalDate from,
      VersionSummary summary,
      StoredContent stored) {
    int number = open.number();
    return new MandateVersion(
        newId(),
        current.id(),
        number,
        open.startedAt(),
        now,
        from,
        VersionKind.of(number, summary.totals().before(), summary.totals().after()),
        summary.totals().after(),
        summary.totals().before(),
        protection.encryptVersion(stored, current.dataKey(), current.id(), number),
        protection.encryptSummary(summary, current.dataKey(), current.id(), number),
        null);
  }

  /**
   * Discards the open version from version 2 (FR-017): the insurance certificate goes back to the
   * last closed version, the master data stay, no version is created. A change of the policyholder
   * in it is discarded too, with the master data of the new one (042 FR-006).
   *
   * @param id the mandate
   * @param version the version of the mandate the step is based on
   * @return the mandate after the step
   * @throws StateConflictException {@code VERSION_NOT_OPEN}, {@code FIRST_VERSION}, {@code
   *     ARCHIVED}, {@code STALE_VERSION} or {@code TERMINATED} if the acquirer terminated because
   *     of the change in this version (042 FR-016)
   */
  public MandateView discard(String id, long version) {
    PhotoIds removed = new PhotoIds();
    MandateView view =
        mandates.versionStep(
            id,
            version,
            (current, stored, now) -> {
              OpenVersion open = requireOpen(current);
              MandateVersion previous =
                  versions
                      .latest(current)
                      .orElseThrow(() -> new StateConflictException("FIRST_VERSION"));
              if (stored.content().policyholderChangedIn(open.number())
                  && AcquirerTerminations.terminated(current)) {
                throw new StateConflictException("TERMINATED");
              }
              MandateContent base = snapshot(current, previous).content();
              MandateContent content =
                  withExistingPhotos(
                      current,
                      stored.content().asOfVersion(previous.number()).withCertificateOf(base));
              removed.between(stored.content(), content);
              return new VersionStepResult(
                  content,
                  null,
                  null,
                  ChangeAction.VERSION_DISCARDED,
                  List.of(new FieldChange("versionNumber", Integer.toString(open.number()), null)),
                  UsageKind.MANDATE_CHANGE,
                  null,
                  current.documentsHandedOverOn());
            });
    photos.remove(removed.ids);
    return view;
  }

  /**
   * Resets one position, group, room or building of the open version to its state at the beginning
   * of the version (FR-010, #55).
   *
   * @param id the mandate
   * @param version the version of the mandate the step is based on
   * @param kind {@code POSITION}, {@code GROUP} or {@code BUILDING}
   * @param itemId the ID of the element
   * @return the mandate after the step
   * @throws StateConflictException {@code VERSION_NOT_OPEN}, {@code ARCHIVED} or {@code
   *     STALE_VERSION}
   * @throws ValidationFailedException field {@code kind} with {@code FORMAT}, field {@code itemId}
   *     with {@code NOT_CHANGED}
   */
  public MandateView reset(
      String id, long version, @Nullable String kind, @Nullable String itemId) {
    if (kind == null || !VersionReset.KINDS.contains(kind)) {
      throw new ValidationFailedException(List.of(new FieldError("kind", "FORMAT")));
    }
    if (itemId == null || itemId.isBlank() || itemId.length() > MAX_ITEM_ID) {
      throw new ValidationFailedException(List.of(new FieldError("itemId", "NOT_CHANGED")));
    }
    VersionReset.Kind resetKind = VersionReset.Kind.valueOf(kind);
    PhotoIds removed = new PhotoIds();
    MandateView view =
        mandates.versionStep(
            id,
            version,
            (current, stored, now) -> {
              OpenVersion open = requireOpen(current);
              MandateContent base =
                  versions.latest(current).map(p -> snapshot(current, p).content()).orElse(null);
              MandateContent content =
                  withExistingPhotos(
                      current, VersionReset.apply(base, stored.content(), resetKind, itemId));
              removed.between(stored.content(), content);
              return new VersionStepResult(
                  content,
                  open,
                  null,
                  ChangeAction.VERSION_ITEM_RESET,
                  List.of(new FieldChange("versionResetItem", null, kind + ":" + itemId)),
                  UsageKind.POSITION_CHANGE,
                  null,
                  current.documentsHandedOverOn());
            });
    photos.remove(removed.ids);
    return view;
  }

  /**
   * The photos that a step takes away; removed after the step is stored, like the photo of a
   * removed position (010 FR-031).
   */
  private static final class PhotoIds {

    private final java.util.Set<String> ids = new java.util.HashSet<>();

    /**
     * Remembers the photos of the content before the step that the content after it no longer
     * names; a repeated attempt of the step computes them anew.
     *
     * @param before the content before the step
     * @param after the content after the step
     */
    void between(MandateContent before, MandateContent after) {
      ids.clear();
      before
          .positions()
          .forEach(position -> {
            String photo = position.photoId();
            if (photo != null) {
              ids.add(photo);
            }
          });
      after.positions().forEach(position -> ids.remove(position.photoId()));
    }
  }

  /**
   * The net changes of the open version so far, for the preview (FR-011).
   *
   * @param view the mandate
   * @return the summary, or empty without open version
   */
  public Optional<VersionSummary> preview(MandateView view) {
    if (view.document().openVersion() == null) {
      return Optional.empty();
    }
    MandateContent base =
        versions
            .latest(view.document())
            .map(p -> snapshot(view.document(), p).content())
            .orElse(null);
    return Optional.of(VersionChanges.between(base, view.stored().content()));
  }

  /**
   * The last closed version of a mandate that counts, for the mandate page (FR-012).
   *
   * @param mandate the mandate
   * @return the version without decrypted parts, if any
   */
  public Optional<MandateVersion> latest(MandateDocument mandate) {
    return versions.latest(mandate);
  }

  /**
   * The closed versions of an own mandate with their summaries (US3, US5); the read is recorded.
   *
   * @param id the mandate
   * @return the versions, oldest first
   */
  public List<ClosedVersion> list(String id) {
    MandateView view = mandates.readOwn(id);
    List<ClosedVersion> closed = new ArrayList<>();
    for (MandateVersion version : versions.all(view.document().id())) {
      closed.add(
          new ClosedVersion(
              view.document().mandateNumber(),
              version,
              protection.decryptSummary(version, view.document().dataKey()),
              null,
              view.document().lifted(version.number())));
    }
    return closed;
  }

  /**
   * One closed version of an own mandate with its snapshot (FR-012); the read is recorded.
   *
   * @param id the mandate
   * @param number the number
   * @return the version with summary and snapshot, or empty if not closed
   */
  public Optional<ClosedVersion> get(String id, int number) {
    MandateView view = mandates.readOwn(id);
    return versions
        .find(view.document().id(), number)
        .map(version ->
            new ClosedVersion(
                view.document().mandateNumber(),
                version,
                protection.decryptSummary(version, view.document().dataKey()),
                snapshot(view.document(), version),
                view.document().lifted(version.number())));
  }

  /**
   * The stored PDF of a closed version of an own mandate (021 FR-013 to FR-015); the read is
   * recorded. A damaged document is never delivered.
   *
   * @param id the mandate
   * @param number the version number
   * @return the mandate number and the PDF, or empty if the version or its document does not exist
   * @throws StateConflictException {@code DOCUMENT_DAMAGED} if the checksum does not match
   */
  public Optional<StoredPdf> document(String id, int number) {
    MandateView view = mandates.readOwn(id);
    MandateDocument mandate = view.document();
    Optional<VersionDocument> stored = documentStore.find(mandate.id(), number);
    if (stored.isEmpty()) {
      return Optional.empty();
    }
    Optional<byte[]> pdf = documents.read(mandate, stored.get());
    if (pdf.isEmpty()) {
      mandates.recordDocumentIntegrityFailure(mandate.id());
      throw new StateConflictException("DOCUMENT_DAMAGED");
    }
    return Optional.of(new StoredPdf(mandate.mandateNumber(), number, pdf.get()));
  }

  /**
   * A PDF to deliver.
   *
   * @param mandateNumber the mandate number, for the file name
   * @param versionNumber the version number, for the file name
   * @param pdf the document
   */
  // equals and hashCode below compare the content of the document.
  @SuppressWarnings("ArrayRecordComponent")
  public record StoredPdf(int mandateNumber, int versionNumber, byte[] pdf) {

    @Override
    public boolean equals(Object other) {
      return other instanceof StoredPdf that
          && mandateNumber == that.mandateNumber
          && versionNumber == that.versionNumber
          && java.util.Arrays.equals(pdf, that.pdf);
    }

    @Override
    public int hashCode() {
      return java.util.Objects.hash(mandateNumber, versionNumber, java.util.Arrays.hashCode(pdf));
    }

    @Override
    public String toString() {
      return "StoredPdf[mandateNumber=" + mandateNumber + ", version=" + versionNumber + "]";
    }
  }

  /**
   * The history of every position, group, room and building of an own mandate (FR-008); the read is
   * recorded. Lifted versions are left out, because nothing stayed removed (045 FR-014).
   *
   * @param id the mandate
   * @return the entries
   */
  public List<VersionHistory.Item> history(String id) {
    return VersionHistory.of(
        list(id).stream().filter(version -> version.lifted() == null).toList());
  }

  /**
   * The state that applies on a day (FR-018; research R6): the insurance certificate of the closed
   * version with the highest valid-from date on or before the day, with the current master data of
   * its policyholder (042 FR-006).
   *
   * @param document the mandate
   * @param current its current content
   * @param day the day, in Europe/Berlin
   * @return the effective state, or empty if no version applies on that day
   */
  public Optional<StoredContent> effective(
      MandateDocument document, StoredContent current, LocalDate day) {
    return ApplyingVersion.on(versions.counting(document), day)
        .map(version -> stateOf(document, current, version));
  }

  /**
   * The certificate of a closed version with the current master data of its policyholder.
   *
   * @param document the mandate
   * @param current its current content
   * @param version the version
   * @return the state
   */
  private StoredContent stateOf(
      MandateDocument document, StoredContent current, MandateVersion version) {
    StoredContent snapshot = snapshot(document, version);
    return new StoredContent(
        current.content().asOfVersion(version.number()).withCertificateOf(snapshot.content()),
        snapshot.totals());
  }

  /**
   * The closed versions that apply on the two days of a contribution collection (027 FR-002 to
   * FR-004; research R3). Both sums come from the decrypted snapshots, which are protected against
   * changes in the database; the plain total of a version is not. Loads the versions once and
   * decrypts a version that applies on both days once.
   *
   * @param document the mandate
   * @param referenceDate the day whose state counts
   * @param cutoff the cutoff for reductions, or {@code null} if none is needed
   * @return the snapshot on the reference day and the total at the cutoff, or empty if no version
   *     applies on the reference day
   */
  Optional<CollectionStates> collectionStates(
      MandateDocument document, LocalDate referenceDate, @Nullable LocalDate cutoff) {
    List<MandateVersion> closed = versions.counting(document);
    Optional<MandateVersion> applying = ApplyingVersion.on(closed, referenceDate);
    if (applying.isEmpty()) {
      return Optional.empty();
    }
    MandateVersion onReferenceDate = applying.get();
    StoredContent snapshot = snapshot(document, onReferenceDate);
    if (cutoff == null || cutoff.isAfter(referenceDate)) {
      return Optional.of(new CollectionStates(onReferenceDate.number(), snapshot, null));
    }
    BigDecimal sumAtCutoff =
        ApplyingVersion.on(closed, cutoff)
            .map(version ->
                version.number() == onReferenceDate.number()
                    ? snapshot
                    : snapshot(document, version))
            .map(state -> state.totals().totalSumNew())
            .orElse(null);
    return Optional.of(new CollectionStates(onReferenceDate.number(), snapshot, sumAtCutoff));
  }

  /**
   * The totals of the closed versions that apply on some days, from the decrypted snapshots like
   * {@link #collectionStates} (027 FR-013). Loads the versions once and decrypts each at most once.
   *
   * @param document the mandate
   * @param days the days
   * @return the total per day; a day on which no version applies is missing
   */
  Map<LocalDate, BigDecimal> totalsOn(MandateDocument document, List<LocalDate> days) {
    List<MandateVersion> closed = versions.counting(document);
    Map<Integer, BigDecimal> decrypted = new HashMap<>();
    Map<LocalDate, BigDecimal> totals = new HashMap<>();
    for (LocalDate day : days) {
      ApplyingVersion.on(closed, day)
          .ifPresent(version ->
              totals.put(
                  day,
                  decrypted.computeIfAbsent(
                      version.number(),
                      number -> snapshot(document, version).totals().totalSumNew())));
    }
    return totals;
  }

  /**
   * The states of one mandate that a contribution collection compares (027 FR-002).
   *
   * @param versionNumber the number of the version on the reference day
   * @param onReferenceDate the snapshot of the version on the reference day
   * @param sumAtCutoff the total at the cutoff, or {@code null} if no version applies there or the
   *     cutoff is after the reference day (FR-003)
   */
  record CollectionStates(
      int versionNumber, StoredContent onReferenceDate, @Nullable BigDecimal sumAtCutoff) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "CollectionStates[redacted]";
    }
  }

  /**
   * Name of a payer and the day of the direct debit mandate (042 FR-013, FR-017).
   *
   * @param name the name in the certificate
   * @param signedOn the start of the insurance for the first policyholder, for later ones the day
   *     on which the version with the change was closed
   */
  record PayerState(String name, LocalDate signedOn) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "PayerState[redacted]";
    }
  }

  /**
   * The name of the payer from the certificate that applies, or the nearest one that names them.
   * Loads the versions again only for a mandate whose policyholder changed.
   *
   * @param document the mandate
   * @param content its current content
   * @param payer the payer
   * @param states the states on the days of the collection
   * @return name and day of the direct debit mandate
   */
  PayerState payerState(
      MandateDocument document,
      MandateContent content,
      PolicyholderChanges.Payer payer,
      CollectionStates states) {
    if (content.policyholderChanges().isEmpty()) {
      return new PayerState(name(states.onReferenceDate()), content.validFrom());
    }
    List<MandateVersion> closed = versions.counting(document);
    int named = payer.versionOfName(states.versionNumber(), closed.getLast().number());
    String name =
        named == states.versionNumber()
            ? name(states.onReferenceDate())
            : name(snapshot(document, byNumber(closed, named)));
    LocalDate signedOn =
        payer.position() == 1
            ? content.validFrom()
            : LocalDate.ofInstant(byNumber(closed, payer.firstVersion()).closedAt(), BERLIN);
    return new PayerState(name, signedOn);
  }

  /**
   * The name of the policyholder in a certificate.
   *
   * @param state the certificate
   * @return the name
   */
  private static String name(StoredContent state) {
    return state.content().policyholder().displayName();
  }

  /**
   * A closed version by its number.
   *
   * @param closed the closed versions
   * @param number the number
   * @return the version
   * @throws IllegalStateException if it is missing, so a collection is never wrong without notice
   */
  private static MandateVersion byNumber(List<MandateVersion> closed, int number) {
    return closed.stream()
        .filter(version -> version.number() == number)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("Closed version missing"));
  }

  /**
   * The insurance certificate of the last closed version with the current master data, for the full
   * export of a mandate whose versions do not apply yet (FR-015).
   *
   * @param document the mandate
   * @param current its current content
   * @return the state, or empty without closed version
   */
  public Optional<StoredContent> latestState(MandateDocument document, StoredContent current) {
    return versions.latest(document).map(version -> stateOf(document, current, version));
  }

  /**
   * Today in Europe/Berlin.
   *
   * @return the day
   */
  public LocalDate today() {
    return LocalDate.now(clock.withZone(BERLIN));
  }

  /**
   * A closed version with its decrypted parts.
   *
   * @param mandateNumber the number of its mandate
   * @param version the stored version
   * @param summary its summary
   * @param snapshot its snapshot, or {@code null} in lists
   * @param lifted why and since when it no longer counts (045 FR-014), or {@code null} if it does
   */
  public record ClosedVersion(
      int mandateNumber,
      MandateVersion version,
      VersionSummary summary,
      @Nullable StoredContent snapshot,
      @Nullable LiftedVersion lifted) {

    @Override
    public String toString() {
      return "ClosedVersion[number=" + version.number() + "]";
    }
  }

  /**
   * The open version of a mandate.
   *
   * @param current the mandate
   * @return the open version
   * @throws StateConflictException {@code VERSION_NOT_OPEN}
   */
  private static OpenVersion requireOpen(MandateDocument current) {
    OpenVersion open = current.openVersion();
    if (open == null) {
      throw new StateConflictException("VERSION_NOT_OPEN");
    }
    return open;
  }

  /**
   * Checks the valid-from date of a version from version 2 (FR-005, FR-019): from today up to the
   * limit of the settings, both included, and not before the previous version.
   *
   * @param text the entered date
   * @param previous the valid-from date of the previous version, if any
   * @return the date
   * @throws ValidationFailedException field {@code validFrom}
   */
  private LocalDate validFrom(@Nullable String text, @Nullable LocalDate previous) {
    LocalDate date = requiredDate("validFrom", text);
    LocalDate today = today();
    LocalDate last = today.plusMonths(rules.validFromMaxMonths());
    if (date.isBefore(today)
        || date.isAfter(last)
        || (previous != null && date.isBefore(previous))) {
      throw new ValidationFailedException(List.of(new FieldError("validFrom", "DATE_RANGE")));
    }
    return date;
  }

  /**
   * The handover of policy and statutes with the closing (033 FR-006 to FR-008). For version 1 and
   * for a version whose policyholder changed (042 FR-008) it lies between the closing day minus the
   * days of the setting valid on that day and the closing day itself, both included, in
   * Europe/Berlin. Other versions have none; version 1 of a mandate taken over from the old system
   * closes without one (FR-013).
   *
   * @param open the version to close
   * @param text the entered date
   * @param draft the content of the version
   * @return the date, or {@code null} for a version without handover
   * @throws ValidationFailedException field {@code documentsHandedOverOn}
   */
  private @Nullable LocalDate handover(
      OpenVersion open, @Nullable String text, MandateContent draft) {
    boolean required =
        open.number() == 1 ? !open.takenOver() : draft.policyholderChangedIn(open.number());
    if (!required) {
      if (text != null) {
        throw new ValidationFailedException(
            List.of(new FieldError(HandoverDates.FIELD, "NOT_ALLOWED")));
      }
      return null;
    }
    List<FieldError> errors = new ArrayList<>();
    LocalDate date = handoverDates.check(text, today(), errors);
    if (date == null) {
      throw new ValidationFailedException(errors);
    }
    return date;
  }

  /**
   * Stores the handover to a new policyholder with the change; that of version 1 is stored at the
   * mandate.
   *
   * @param open the version to close
   * @param handover the handover, or {@code null}
   * @param draft the content of the version
   * @return the content to close
   */
  private static StoredContent withHandover(
      OpenVersion open, @Nullable LocalDate handover, StoredContent draft) {
    return open.number() == 1 || handover == null
        ? draft
        : new StoredContent(
            draft.content().withPolicyholderHandover(open.number(), handover), draft.totals());
  }

  /**
   * Reads a required calendar day.
   *
   * @param field the field of the error
   * @param text the entered date
   * @return the day
   * @throws ValidationFailedException with {@code REQUIRED} or {@code FORMAT}
   */
  private static LocalDate requiredDate(String field, @Nullable String text) {
    List<FieldError> errors = new ArrayList<>();
    LocalDate date = IsoDates.parseRequired(field, text, errors);
    if (date == null) {
      throw new ValidationFailedException(errors);
    }
    return date;
  }

  /**
   * The snapshot of a closed version.
   *
   * @param document the mandate
   * @param version the version
   * @return the decrypted snapshot
   */
  StoredContent snapshot(MandateDocument document, MandateVersion version) {
    return protection.decryptVersion(version, document.dataKey());
  }

  /**
   * Removes references to photos that no longer exist from restored positions; a photo of a removed
   * position is removed with it (010 FR-031) and is no part of the certificate (research R4).
   *
   * @param document the mandate
   * @param content the content after the step
   * @return the content with existing photos only
   */
  MandateContent withExistingPhotos(MandateDocument document, MandateContent content) {
    if (content.positions().stream().allMatch(position -> position.photoId() == null)) {
      return content;
    }
    Set<String> existing = photos.idsOf(document.id());
    List<Position> positions =
        content.positions().stream()
            .map(position ->
                position.photoId() == null || existing.contains(position.photoId())
                    ? position
                    : position.withPhoto(null))
            .toList();
    return content.withBuildings(content.buildings(), content.groups(), positions);
  }

  /**
   * Creates a version ID.
   *
   * @return 128 random bits in Base64url without padding
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
