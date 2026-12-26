package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.draft.DraftStore;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.ValidatedMandate;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.organisation.ClearanceCostLimit;
import de.vera.next.organisation.Letterhead;
import de.vera.next.organisation.TodayVatRates;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.TrustedPersonContact;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Operations on mandates (FR-010 to FR-022, FR-033, FR-034, FR-045, FR-056).
 *
 * <p>Every operation first checks that the caller is a fully logged in trusted person, and works
 * only on mandates of this person. A change, its change log entry and the counted use are stored in
 * one transaction: without log entry no change (FR-034). Mandate data leaves the service only after
 * the read access is recorded (FR-045).
 */
@Service
public class MandateService {

  /** Bytes of a mandate ID: 128 random bits (FR-014, FR-057). */
  private static final int ID_BYTES = 16;

  /**
   * Attempts of a creation. Concurrent creations of the same person conflict on the usage counter
   * or the unique index; MongoDB then aborts one transaction, which is repeated after a short
   * random pause ({@link TransactionRetries}).
   */
  private static final int MAX_ATTEMPTS = 5;

  /** Format of a mandate ID: 128 bits in Base64url without padding. */
  private static final Pattern MANDATE_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

  /** Time zone of calendar days. */
  private static final java.time.ZoneId BERLIN = java.time.ZoneId.of("Europe/Berlin");

  /** Days after the handover until which an objection can be recorded (FR-068). */
  private static final int OBJECTION_PERIOD_DAYS = 20;

  /** Days after the handover within which the objection must have been received (FR-068). */
  private static final int OBJECTION_RECEIPT_DAYS = 14;

  /** ISO calendar date with four digit year. */
  private static final Pattern ISO_DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** Subject type in the change log. */
  private static final String SUBJECT_TYPE = "MANDATE";

  private final TrustedPersons trustedPersons;
  private final MandateInputValidator validator;
  private final MandateRepository mandates;
  private final MandateNumberAllocator numbers;
  private final ContentProtection protection;
  private final ChangeLog changeLog;
  private final SecurityEventLog events;
  private final UsageLimiter limiter;
  private final TransactionTemplate transactions;
  private final MandatePhotoStore photos;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore versionDocuments;
  private final DraftStore drafts;
  private final TodayVatRates vatRates;
  private final ClearanceCostLimit clearanceLimit;
  private final Letterhead letterhead;
  private final TrustedPersonContact details;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param trustedPersons check of the caller
   * @param validator check of inputs
   * @param mandates the repository
   * @param numbers allocation of mandate numbers
   * @param protection encryption of the content
   * @param changeLog the change log
   * @param events the security event log
   * @param limiter usage limits
   * @param transactionManager the MongoDB transaction manager
   * @param photos the photos of the positions, removed with the mandate (spec 010 FR-031)
   * @param versions the closed versions, removed with the mandate (spec 020 FR-014)
   * @param versionDocuments the PDFs of the versions, removed with the mandate (spec 021 FR-015)
   * @param drafts the drafts of the mandate forms, removed with the mandate (spec 025 FR-011)
   * @param vatRates the VAT rates of today, for converting positions (spec 010 FR-030)
   * @param clearanceLimit the highest share of the clearance costs (spec 013 FR-012)
   * @param letterhead the letterhead; without it no mandate is created (spec 021 FR-021)
   * @param details name and phone of the trusted person; without them no mandate is created (spec
   *     023 FR-007)
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one concern of the operation
  MandateService(
      TrustedPersons trustedPersons,
      MandateInputValidator validator,
      MandateRepository mandates,
      MandateNumberAllocator numbers,
      ContentProtection protection,
      ChangeLog changeLog,
      SecurityEventLog events,
      UsageLimiter limiter,
      PlatformTransactionManager transactionManager,
      MandatePhotoStore photos,
      MandateVersionStore versions,
      MandateVersionDocumentStore versionDocuments,
      DraftStore drafts,
      TodayVatRates vatRates,
      ClearanceCostLimit clearanceLimit,
      Letterhead letterhead,
      TrustedPersonContact details,
      Clock clock) {
    this.trustedPersons = trustedPersons;
    this.validator = validator;
    this.mandates = mandates;
    this.numbers = numbers;
    this.protection = protection;
    this.changeLog = changeLog;
    this.events = events;
    this.limiter = limiter;
    this.transactions = new TransactionTemplate(transactionManager);
    this.photos = photos;
    this.versions = versions;
    this.versionDocuments = versionDocuments;
    this.drafts = drafts;
    this.vatRates = vatRates;
    this.clearanceLimit = clearanceLimit;
    this.letterhead = letterhead;
    this.details = details;
    this.clock = clock;
  }

  /**
   * Creates a mandate owned by the caller (US2, FR-011, FR-012, FR-018 to FR-021).
   *
   * <p>A repeated submission of the same form with the same content returns the existing mandate;
   * with other content it is a conflict. The usage limit is checked before a number is handed out,
   * so rejected creations do not use up numbers.
   *
   * @param creationRequestId ID of the form
   * @param input the unchecked content
   * @return the mandate, and whether it was created now
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.ValidationFailedException if the input is invalid
   * @throws StateConflictException {@code SETTINGS_INCOMPLETE} while the letterhead lacks a
   *     required part (021 FR-021), {@code TRUSTED_PERSON_INCOMPLETE} while her name or phone are
   *     missing or unreadable (023 FR-007), {@code ALREADY_CREATED} or {@code
   *     MANDATE_NUMBERS_EXHAUSTED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 10 creations of the day
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public Creation create(UUID creationRequestId, MandateInput input) {
    UserId owner = trustedPersons.current();
    // Every certificate of the mandate carries the letterhead as it is at closing (021 FR-021).
    if (letterhead.current().incomplete()) {
      throw new StateConflictException("SETTINGS_INCOMPLETE");
    }
    // Her name and phone stand on every certificate of the mandate (023 FR-007).
    if (!details.complete(owner)) {
      throw new StateConflictException(VersionDocuments.TRUSTED_PERSON_INCOMPLETE);
    }
    Instant now = clock.instant();
    ValidatedMandate checked = validator.validate(input, now);
    // A new mandate has no positions, so each of the sums 1 to 4 must be 0.00 (017 FR-002).
    requireSumsOfPositions(checked.content().insuredSums(), List.of());
    ClearanceCap.require(checked.content().insuredSums(), clearanceLimit.clearanceMaxPercent());
    if (mandates.createdAndDeleted(owner, creationRequestId)) {
      throw new StateConflictException("ALREADY_CREATED");
    }
    Optional<MandateDocument> existing = mandates.findByCreationRequest(owner, creationRequestId);
    if (existing.isPresent()) {
      return repeated(owner, existing.get(), checked);
    }
    StoredContent stored =
        new StoredContent(
            checked.content(), TotalSums.forCreation(checked.content().insuredSums()));
    MandateDocument created = null;
    Integer number = null;
    for (int attempt = 1; created == null; attempt++) {
      limiter.requireAvailable(owner, UsageKind.MANDATE_CREATE);
      if (number == null) {
        number = numbers.next();
      }
      int taken = number;
      try {
        created =
            transactions.execute(
                status -> insert(owner, creationRequestId, taken, checked, stored, now));
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        // After a transient conflict the number is used again: usually nothing was stored. If a
        // commit with unknown result did store the mandate, the lookup below finds it; if not,
        // the unique index rejects the number again and the next attempt draws a new one. After a
        // unique index conflict the number may be taken.
        if (conflict instanceof DataIntegrityViolationException) {
          number = null;
        }
        if (mandates.createdAndDeleted(owner, creationRequestId)) {
          throw new StateConflictException("ALREADY_CREATED");
        }
        Optional<MandateDocument> other = mandates.findByCreationRequest(owner, creationRequestId);
        if (other.isPresent()) {
          return repeated(owner, other.get(), checked);
        }
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
    recordRead(owner, created.id());
    return new Creation(MandateDeadlines.view(created, stored, clock.instant()), true);
  }

  /**
   * Lists own mandates with an effective status, sorted by number (US3, FR-023, FR-045).
   *
   * <p>The page is decrypted, the read with all IDs of the page is recorded, and only then
   * returned. The list contains no bank account; the caller maps only the summary fields.
   *
   * @param status {@code ACTIVE} or {@code ARCHIVED}
   * @param page the page, starting at 0
   * @param size the page size, at most 100
   * @return the decrypted mandates of the page and the number of all matching mandates
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public Listing list(MandateStatus status, int page, int size) {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_READ);
    Instant now = clock.instant();
    MandateRepository.Page found =
        mandates.page(owner, status, EffectiveStatus.firstDayOfYear(now), page, size);
    List<MandateView> items =
        found.items().stream()
            .map(document -> MandateDeadlines.view(document, protection.decrypt(document), now))
            .toList();
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.MANDATE_LIST_READ,
            owner,
            sourceAddress(),
            CorrelationIds.current(),
            items.stream().map(item -> item.document().id()).toList(),
            null));
    return new Listing(items, found.total());
  }

  /**
   * Opens an own mandate with all fields (US3, FR-013, FR-024, FR-045).
   *
   * <p>Foreign, deleted, unknown and malformed IDs take the same path and give the same answer; the
   * attempt is recorded as {@code MANDATE_NOT_ACCESSIBLE}.
   *
   * @param id the public ID from the link
   * @return the decrypted mandate
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws de.vera.next.shared.UsageLimitExceededException after 300 reads in 10 minutes
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public MandateView get(String id) {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_READ);
    Instant now = clock.instant();
    MandateDocument found = findOwnOrReject(owner, id, now);
    MandateView view = MandateDeadlines.view(found, protection.decrypt(found), now);
    recordRead(owner, id);
    return view;
  }

  /**
   * Changes all fields entered by the trusted person of an own active mandate (US4, FR-025, FR-026,
   * FR-028, FR-033, FR-034, FR-070, FR-071).
   *
   * <p>Order of the checks: own mandate (otherwise as not existing), not archived, current version,
   * valid input, handover date still changeable. Without effective change nothing is counted,
   * stored or logged. Otherwise the content, the new version and the change log entry with the
   * changed fields only are stored in one transaction, whose update filters on ID, owner, status
   * and version, so a concurrent change is never overwritten (research R8).
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param input the unchecked content
   * @return the mandate after the change
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   * @throws de.vera.next.shared.ValidationFailedException if the input is invalid
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public MandateView update(String id, long version, MandateInput input) {
    return update(id, version, input, null);
  }

  /**
   * Changes all fields entered by the trusted person, as {@link #update(String, long,
   * MandateInput)}; when the mandate becomes VAT-deductible and the trusted person accepted the
   * conversion, the amounts of the positions are converted with it (spec 010 FR-030). The sums
   * entered must then match the converted positions.
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param input the unchecked content
   * @param positionsVatRate the rate the positions are converted with; {@code null} keeps them
   * @return the mandate after the change
   * @throws de.vera.next.shared.ValidationFailedException field {@code positionsVatRate} with
   *     {@code NOT_ALLOWED} if the mandate does not become VAT-deductible, {@code FORMAT} if the
   *     rate does not apply today
   */
  public MandateView update(
      String id, long version, MandateInput input, @Nullable String positionsVatRate) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(owner, current, version, now);
    ValidatedMandate checked = validator.validate(input, current.createdAt());
    requireHandoverChangeable(current, checked, now);
    StoredContent before = protection.decrypt(current);
    requireCertificateUnchanged(current, before.content(), checked.content(), positionsVatRate);
    List<Position> positions = before.content().positions();
    if (positionsVatRate != null) {
      positions = converted(before.content(), checked.content(), positions, positionsVatRate);
    }
    requireSumsOfPositions(checked.content().insuredSums(), positions);
    // Without open version the single values are unchanged (checked above); a limit lowered since
    // the last version must not block a change of master data (020 FR-004).
    if (current.openVersion() != null) {
      ClearanceCap.require(checked.content().insuredSums(), clearanceLimit.clearanceMaxPercent());
    }
    return storeContent(
        owner,
        current,
        before,
        checked
            .content()
            .withBuildings(before.content().buildings(), before.content().groups(), positions),
        checked.documentsHandedOverOn(),
        UsageKind.MANDATE_CHANGE,
        now);
  }

  /**
   * Rejects changes of the insurance certificate without open version and of the valid-from date of
   * the mandate after version 1 (020 FR-003, FR-004; research R3); master data stay changeable. One
   * field error per changed field, never a silent correction.
   *
   * @param current the stored mandate
   * @param stored the stored content
   * @param entered the checked input
   * @param positionsVatRate the requested conversion of the positions, if any
   * @throws ValidationFailedException with {@code VERSION_NOT_OPEN} per field
   */
  private static void requireCertificateUnchanged(
      MandateDocument current,
      MandateContent stored,
      MandateContent entered,
      @Nullable String positionsVatRate) {
    OpenVersion open = current.openVersion();
    List<FieldError> errors = new ArrayList<>();
    if (open == null) {
      Map<String, String> before = stored.values();
      Map<String, String> after = entered.values();
      for (String field : MandateContent.CERTIFICATE_FIELDS) {
        if (!java.util.Objects.equals(before.get(field), after.get(field))) {
          errors.add(new FieldError(field, "VERSION_NOT_OPEN"));
        }
      }
      if (positionsVatRate != null) {
        errors.add(new FieldError("positionsVatRate", "VERSION_NOT_OPEN"));
      }
    }
    if ((open == null || open.number() != 1) && !stored.validFrom().equals(entered.validFrom())) {
      errors.add(new FieldError("validFrom", "VERSION_NOT_OPEN"));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
  }

  /**
   * One step of the versioning of the insurance certificate (020 research R7), computed from the
   * stored mandate; may throw {@link ValidationFailedException} or {@link StateConflictException}.
   */
  @FunctionalInterface
  interface VersionStep {

    /**
     * Computes the step.
     *
     * @param current the stored mandate, own, active and of the expected version
     * @param stored its decrypted content
     * @param now the time of the step
     * @return what to store
     */
    VersionStepResult apply(MandateDocument current, StoredContent stored, Instant now);
  }

  /**
   * What a step of the versioning stores.
   *
   * @param content the content after the step
   * @param openVersion the version in progress after the step, or {@code null}
   * @param closed the version closed by the step, or {@code null}
   * @param action the action in the change log
   * @param details fields of the step for the change log besides the changed content
   * @param usage the usage limit the step counts against (020 FR-022)
   * @param document the PDF of the closed version, stored with it (021 FR-002), or {@code null}
   */
  record VersionStepResult(
      MandateContent content,
      @Nullable OpenVersion openVersion,
      @Nullable MandateVersion closed,
      ChangeAction action,
      List<FieldChange> details,
      UsageKind usage,
      @Nullable VersionDocument document) {}

  /**
   * Performs a step of the versioning of an own active mandate (020 FR-002, FR-005, FR-010,
   * FR-017): same checks, version and change log as every change; the mandate, the closed version
   * and the change log entry are stored in one transaction.
   *
   * @param id the public ID
   * @param version the version the step is based on
   * @param step computes the step
   * @return the mandate after the step
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  MandateView versionStep(String id, long version, VersionStep step) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(owner, current, version, now);
    StoredContent before = protection.decrypt(current);
    VersionStepResult result = step.apply(current, before, now);
    StoredContent after =
        new StoredContent(
            result.content(), before.totals().afterChange(result.content().insuredSums()));
    List<FieldChange> changes = new ArrayList<>(result.details());
    changes.addAll(
        MandateChanges.between(
            MandateChanges.values(before, current.documentsHandedOverOn()),
            MandateChanges.values(after, current.documentsHandedOverOn())));
    MandateDocument updated = null;
    for (int attempt = 1; updated == null; attempt++) {
      try {
        updated =
            transactions.execute(status -> storeStep(owner, current, after, result, changes, now));
      } catch (DuplicateKeyException taken) {
        throw new StateConflictException("STALE_VERSION");
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
    recordRead(owner, id);
    return MandateDeadlines.view(updated, after, clock.instant());
  }

  /**
   * Stores a step of the versioning; runs inside the transaction.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param after the content after the step
   * @param result the step
   * @param changes the change log fields
   * @param now the time of the step
   * @return the stored mandate
   */
  @SuppressWarnings("TooManyParameters") // the parts of one step
  private MandateDocument storeStep(
      UserId owner,
      MandateDocument current,
      StoredContent after,
      VersionStepResult result,
      List<FieldChange> changes,
      Instant now) {
    limiter.consume(owner, result.usage());
    MandateDocument updated =
        new MandateDocument(
            current.id(),
            current.mandateNumber(),
            current.ownerId(),
            current.status(),
            current.documentsHandedOverOn(),
            current.termination(),
            current.dataKey(),
            current.version() + 1,
            current.creationRequestId(),
            current.createdAt(),
            now,
            protection.encrypt(after, current.dataKey(), current.id()),
            result.openVersion());
    if (!mandates.replaceIfCurrent(updated, current.version())) {
      throw new StateConflictException("STALE_VERSION");
    }
    MandateVersion closed = result.closed();
    if (closed != null) {
      versions.insert(closed);
    }
    VersionDocument document = result.document();
    if (document != null) {
      versionDocuments.insert(document);
    }
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            current.id(),
            result.action(),
            changes,
            current.dataKey(),
            Map.of(),
            now));
    return updated;
  }

  /**
   * Records that the stored PDF of a version is damaged (021 FR-015); no contents.
   *
   * @param mandateId the mandate
   */
  void recordDocumentIntegrityFailure(String mandateId) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.DOCUMENT_INTEGRITY_FAILED,
            trustedPersons.current(),
            sourceAddress(),
            CorrelationIds.current(),
            List.of(mandateId),
            null));
  }

  /**
   * Reads an own mandate for the versions and records the read (020 FR-022, ADR 0007): the closed
   * versions, their summaries and the history are read like the mandate.
   *
   * @param id the public ID
   * @return the stored mandate and its decrypted content
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   */
  MandateView readOwn(String id) {
    UserId owner = trustedPersons.current();
    limiter.consume(owner, UsageKind.MANDATE_READ);
    Instant now = clock.instant();
    MandateDocument found = findOwnOrReject(owner, id, now);
    MandateView view = MandateDeadlines.view(found, protection.decrypt(found), now);
    recordRead(owner, id);
    return view;
  }

  /**
   * Changes the content of an own active mandate by a function, for the positions (spec 010 FR-001,
   * FR-005, FR-008). The same checks, limits, version and change log apply as for {@link #update}.
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param change computes the new content from the stored one; may throw {@link
   *     ValidationFailedException}
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or, without open version
   *     of the insurance certificate, {@code VERSION_NOT_OPEN} (020 FR-003)
   */
  MandateView changeContent(String id, long version, ContentChange change) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(owner, current, version, now);
    if (current.openVersion() == null) {
      throw new StateConflictException("VERSION_NOT_OPEN");
    }
    StoredContent before = protection.decrypt(current);
    MandateContent after = change.apply(before.content(), current, now);
    return storeContent(
        owner,
        current,
        before,
        after,
        current.documentsHandedOverOn(),
        UsageKind.POSITION_CHANGE,
        now);
  }

  /**
   * Reads an own mandate for a related resource, such as a photo, without recording a read of the
   * content.
   *
   * @param id the public ID
   * @return the stored mandate and its decrypted content
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   */
  MandateView findOwn(String id) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    return MandateDeadlines.view(current, protection.decrypt(current), now);
  }

  /**
   * Computes a content change of a mandate.
   *
   * <p>Used by the positions (spec 010).
   */
  @FunctionalInterface
  interface ContentChange {

    /**
     * Computes the new content.
     *
     * @param content the stored content
     * @param document the stored mandate
     * @param now the time of the change
     * @return the new content
     */
    MandateContent apply(MandateContent content, MandateDocument document, Instant now);
  }

  /**
   * The positions converted to amounts without VAT (spec 010 FR-030).
   *
   * @param stored the stored content
   * @param entered the checked input
   * @param positions the stored positions
   * @param rate the chosen rate
   * @return the converted positions
   * @throws ValidationFailedException if the mandate does not become VAT-deductible now or the rate
   *     does not apply today
   */
  private List<Position> converted(
      MandateContent stored, MandateContent entered, List<Position> positions, String rate) {
    boolean becomesDeductible =
        !Boolean.TRUE.equals(stored.vatDeductible())
            && Boolean.TRUE.equals(entered.vatDeductible());
    if (!becomesDeductible) {
      throw new ValidationFailedException(
          List.of(new FieldError("positionsVatRate", "NOT_ALLOWED")));
    }
    if (!vatRates.ratesToday().contains(rate)) {
      throw new ValidationFailedException(List.of(new FieldError("positionsVatRate", "FORMAT")));
    }
    return PositionVatConversion.convert(positions, rate);
  }

  /**
   * Rejects an entered sum 1 to 4 that differs from the total of its positions, or from 0.00
   * without positions; never corrects it (spec 017 FR-002, research R3). One field error per sum,
   * in contract order; the error names field and code only, no amount.
   *
   * @param entered the entered sums
   * @param positions the positions the sums must follow; empty for a new mandate
   * @throws ValidationFailedException with {@code COMPUTED_FROM_POSITIONS}
   */
  private static void requireSumsOfPositions(
      MandateContent.InsuredSums entered, List<Position> positions) {
    Map<String, BigDecimal> enteredByField = entered.byField();
    List<FieldError> errors = new ArrayList<>();
    for (Map.Entry<String, BigDecimal> expected :
        PositionSums.apply(entered, positions).byField().entrySet()) {
      String field = expected.getKey();
      BigDecimal value = enteredByField.get(field);
      if (MandateContent.InsuredSums.POSITION_SUMS.contains(field)
          && (value == null || value.compareTo(expected.getValue()) != 0)) {
        errors.add(new FieldError("insuredSums." + field, "COMPUTED_FROM_POSITIONS"));
      }
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
  }

  /**
   * Stores a changed content with new totals, version and change log entry; without effective
   * change nothing is counted, stored or logged (research R8).
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param before the stored content and totals
   * @param content the new content
   * @param documentsHandedOverOn the handover date after the change
   * @param usage the usage limit the change counts against
   * @param now the time of the change
   * @return the mandate after the change
   */
  @SuppressWarnings("TooManyParameters") // the parts of one content change
  private MandateView storeContent(
      UserId owner,
      MandateDocument current,
      StoredContent before,
      MandateContent content,
      @Nullable LocalDate documentsHandedOverOn,
      UsageKind usage,
      Instant now) {
    String id = current.id();
    StoredContent after =
        new StoredContent(content, before.totals().afterChange(content.insuredSums()));
    List<FieldChange> changes =
        MandateChanges.between(
            MandateChanges.values(before, current.documentsHandedOverOn()),
            MandateChanges.values(after, documentsHandedOverOn));
    if (changes.isEmpty()) {
      recordRead(owner, id);
      return MandateDeadlines.view(current, before, now);
    }
    MandateDocument updated = null;
    for (int attempt = 1; updated == null; attempt++) {
      try {
        updated =
            transactions.execute(status ->
                storeChange(owner, current, documentsHandedOverOn, after, changes, usage, now));
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
    recordRead(owner, id);
    return MandateDeadlines.view(updated, after, clock.instant());
  }

  /**
   * Shows the end of a termination and whether it archives at once; changes nothing (FR-027,
   * FR-069).
   *
   * @param id the public ID
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO text, for terminations
   * @param endsOn the day of the notice as ISO text, for exclusions
   * @return the decision of the rules
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code ALREADY_TERMINATED}
   * @throws de.vera.next.shared.ValidationFailedException if the input is invalid
   */
  public TerminationRules.Decision previewTermination(
      String id, Termination.Kind kind, @Nullable String receivedOn, @Nullable String endsOn) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    if (EffectiveStatus.of(current, now) != MandateStatus.ACTIVE) {
      throw new StateConflictException("ARCHIVED");
    }
    requireNotTerminated(current, kind);
    return decide(kind, receivedOn, endsOn, now);
  }

  /**
   * Records a termination or an exclusion after explicit confirmation (US5, FR-027, FR-063 to
   * FR-065, FR-069, FR-072).
   *
   * <p>A termination keeps the mandate active until the turn of the year after its end, unless that
   * already lies in the past; an exclusion archives at once and replaces an earlier termination.
   * Mandate, counted use and change log entry {@code TERMINATED} are stored in one transaction on
   * the current version.
   *
   * @param id the public ID
   * @param version the version the termination is based on
   * @param kind the kind of termination
   * @param receivedOn the receipt as ISO text, for terminations
   * @param endsOn the day of the notice as ISO text, for exclusions
   * @return the mandate after the termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or {@code
   *     ALREADY_TERMINATED}
   * @throws de.vera.next.shared.ValidationFailedException if the input is invalid
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView terminate(
      String id,
      long version,
      Termination.Kind kind,
      @Nullable String receivedOn,
      @Nullable String endsOn) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(owner, current, version, now);
    requireNotTerminated(current, kind);
    TerminationRules.Decision decision = decide(kind, receivedOn, endsOn, now);
    MandateStatus status =
        decision.archivesImmediately() ? MandateStatus.ARCHIVED : MandateStatus.ACTIVE;
    List<FieldChange> changes =
        MandateChanges.between(
            terminationValues(current.termination(), current.status()),
            terminationValues(decision.termination(), status));
    MandateDocument updated =
        storeState(
            owner, current, decision.termination(), status, ChangeAction.TERMINATED, changes, now);
    return readBack(owner, updated, now);
  }

  /**
   * Revokes a termination of an active mandate after confirmation in the interface (FR-064). An
   * exclusion cannot be revoked, because it archives the mandate at once.
   *
   * @param id the public ID
   * @param version the version the revocation is based on
   * @return the mandate without termination
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or {@code
   *     NOT_TERMINATED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView revokeTermination(String id, long version) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(owner, current, version, now);
    if (current.termination() == null) {
      throw new StateConflictException("NOT_TERMINATED");
    }
    List<FieldChange> changes =
        MandateChanges.between(
            terminationValues(current.termination(), current.status()),
            terminationValues(null, MandateStatus.ACTIVE));
    MandateDocument updated =
        storeState(
            owner,
            current,
            null,
            MandateStatus.ACTIVE,
            ChangeAction.TERMINATION_REVOKED,
            changes,
            now);
    return readBack(owner, updated, now);
  }

  /**
   * Revokes the direct debit authorisation of an own archived mandate after confirmation (027
   * FR-024), so a collection for an earlier day leaves it out (027 FR-020). It is the only change
   * an archived mandate allows; an active one is changed with {@link #update(String, long,
   * MandateInput)}.
   *
   * @param id the public ID
   * @param version the version the revocation is based on
   * @return the mandate without direct debit authorisation and bank account
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code NOT_ARCHIVED}, {@code ARCHIVED} after the deletion of
   *     data without retention duty, {@code STALE_VERSION} or {@code NO_DIRECT_DEBIT}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView revokeDirectDebit(String id, long version) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    if (EffectiveStatus.of(current, now) == MandateStatus.ACTIVE) {
      throw new StateConflictException("NOT_ARCHIVED");
    }
    RetentionMarks marks = current.retention();
    if (marks != null && marks.reduced()) {
      // Rejects as every other change of an archived mandate, with its security event.
      requireChangeable(owner, current, version, now);
    }
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
    StoredContent before = protection.decrypt(current);
    if (!before.content().directDebit()) {
      throw new StateConflictException("NO_DIRECT_DEBIT");
    }
    StoredContent after = new StoredContent(before.content().withoutDirectDebit(), before.totals());
    MandateDocument updated =
        current.withContent(protection.encrypt(after, current.dataKey(), id), now);
    storeRevokedDirectDebit(
        updated,
        version,
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.UPDATED,
            MandateChanges.between(before.content().values(), after.content().values()),
            current.dataKey(),
            Map.of(),
            now));
    return readBack(owner, updated, now);
  }

  /**
   * Counts and stores the revocation with its change log entry, in one transaction.
   *
   * @param updated the mandate after the revocation
   * @param version the version the revocation is based on
   * @param entry the change log entry
   * @throws StateConflictException {@code STALE_VERSION} if changed concurrently
   */
  private void storeRevokedDirectDebit(MandateDocument updated, long version, ChangeRecord entry) {
    for (int attempt = 1; ; attempt++) {
      try {
        transactions.executeWithoutResult(tx -> {
          limiter.consume(updated.ownerId(), UsageKind.MANDATE_CHANGE);
          if (!mandates.storeRevokedDirectDebit(updated, version)) {
            throw new StateConflictException("STALE_VERSION");
          }
          changeLog.record(entry);
        });
        return;
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Deletes an own mistaken creation after confirmation (US7, FR-066, FR-067, FR-072).
   *
   * <p>Possible for an active mandate without termination until 480 hours after its creation.
   * Content and data key are removed in the transaction of the change log entry {@code DELETED}, so
   * the values of all change log entries of the mandate become unreadable; the entry keeps the
   * field names. Rejections are recorded as {@code DELETION_REJECTED}.
   *
   * @param id the public ID
   * @param version the version the deletion is based on
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code TERMINATED} or
   *     {@code DELETION_PERIOD_EXPIRED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public void deleteErroneous(String id, long version) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireDeletable(owner, current, version, now);
    if (!now.isBefore(current.createdAt().plus(MandateDeadlines.AFTER_CREATION))) {
      throw deletionRejected(owner, current, now, "DELETION_PERIOD_EXPIRED");
    }
    delete(owner, current, ChangeAction.DELETED, Map.of(), now);
  }

  /**
   * Records an objection and deletes the mandate after confirmation (US7, FR-067, FR-068, FR-072).
   *
   * <p>Possible for an active mandate without termination with recorded handover, until the end of
   * the 20th day after the handover (Europe/Berlin). The receipt lies between the handover and 14
   * days after it and not in the future. The entry {@code OBJECTED} keeps handover and receipt.
   *
   * @param id the public ID
   * @param version the version the objection is based on
   * @param receivedOn the receipt as ISO date
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION}, {@code TERMINATED} or
   *     {@code OBJECTION_NOT_POSSIBLE}
   * @throws ValidationFailedException if the receipt is malformed or out of range
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public void recordObjection(String id, long version, String receivedOn) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireDeletable(owner, current, version, now);
    LocalDate handover = current.documentsHandedOverOn();
    LocalDate today = LocalDate.ofInstant(now, BERLIN);
    if (handover == null || today.isAfter(handover.plusDays(OBJECTION_PERIOD_DAYS))) {
      throw deletionRejected(owner, current, now, "OBJECTION_NOT_POSSIBLE");
    }
    List<FieldError> errors = new ArrayList<>();
    LocalDate received = isoDate("receivedOn", receivedOn, errors);
    if (received != null
        && (received.isBefore(handover)
            || received.isAfter(handover.plusDays(OBJECTION_RECEIPT_DAYS))
            || received.isAfter(today))) {
      errors.add(new FieldError("receivedOn", "DATE_RANGE"));
    }
    if (!errors.isEmpty() || received == null) {
      throw new ValidationFailedException(errors);
    }
    delete(
        owner,
        current,
        ChangeAction.OBJECTED,
        Map.of("documentsHandedOverOn", handover.toString(), "receivedOn", received.toString()),
        now);
  }

  /**
   * Common checks of both deletions.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param version the version the deletion is based on
   * @param now the current time
   * @throws StateConflictException {@code ARCHIVED}, {@code STALE_VERSION} or {@code TERMINATED}
   */
  private void requireDeletable(UserId owner, MandateDocument current, long version, Instant now) {
    if (EffectiveStatus.of(current, now) != MandateStatus.ACTIVE) {
      throw deletionRejected(owner, current, now, "ARCHIVED");
    }
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
    if (current.termination() != null) {
      throw deletionRejected(owner, current, now, "TERMINATED");
    }
  }

  /**
   * Records a rejected deletion and returns the conflict.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param now the current time
   * @param code the conflict code
   * @return the conflict to throw
   */
  private StateConflictException deletionRejected(
      UserId owner, MandateDocument current, Instant now, String code) {
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.DELETION_REJECTED,
            owner,
            sourceAddress(),
            CorrelationIds.current(),
            List.of(current.id()),
            null));
    return new StateConflictException(code);
  }

  /**
   * Deletes the mandate with counted use and change log entry, in one transaction.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param action {@code DELETED} or {@code OBJECTED}
   * @param details handover and receipt of an objection, otherwise empty
   * @param now the current time
   */
  private void delete(
      UserId owner,
      MandateDocument current,
      ChangeAction action,
      Map<String, String> details,
      Instant now) {
    List<FieldChange> fields =
        MandateChanges.values(protection.decrypt(current), current.documentsHandedOverOn())
            .keySet()
            .stream()
            .map(field -> new FieldChange(field, null, null))
            .toList();
    for (int attempt = 1; ; attempt++) {
      try {
        transactions.executeWithoutResult(tx -> {
          limiter.consume(owner, UsageKind.MANDATE_CHANGE);
          if (!mandates.markDeleted(current, now)) {
            throw new StateConflictException("STALE_VERSION");
          }
          photos.removeAllOf(current.id());
          versions.removeAllOf(current.id());
          versionDocuments.removeAllOf(current.id());
          // 025 FR-011: drafts go with an erroneously created or objected mandate.
          drafts.removeAllOf(current.id());
          changeLog.record(
              new ChangeRecord(
                  ChangeActor.user(owner),
                  SUBJECT_TYPE,
                  current.id(),
                  action,
                  fields,
                  null,
                  details,
                  now));
        });
        return;
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Rejects changes of archived mandates, with security event, and of outdated versions.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param version the version the change is based on
   * @param now the current time
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  private void requireChangeable(UserId owner, MandateDocument current, long version, Instant now) {
    if (EffectiveStatus.of(current, now) != MandateStatus.ACTIVE) {
      events.record(
          new SecurityEvent(
              now,
              SecurityEventType.ARCHIVED_CHANGE_REJECTED,
              owner,
              sourceAddress(),
              CorrelationIds.current(),
              List.of(current.id()),
              null));
      throw new StateConflictException("ARCHIVED");
    }
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
  }

  /**
   * Allows a second termination only as exclusion, which replaces the first (FR-069).
   *
   * @param current the stored mandate
   * @param kind the kind of the new termination
   * @throws StateConflictException {@code ALREADY_TERMINATED}
   */
  private static void requireNotTerminated(MandateDocument current, Termination.Kind kind) {
    if (current.termination() != null && kind != Termination.Kind.NON_PAYMENT) {
      throw new StateConflictException("ALREADY_TERMINATED");
    }
  }

  /**
   * Parses the dates and applies the termination rules.
   *
   * @param kind the kind
   * @param receivedOn the receipt as ISO text
   * @param endsOn the day of the notice as ISO text
   * @param now the current time
   * @return the decision
   * @throws ValidationFailedException if a date is malformed or a rule is broken
   */
  private static TerminationRules.Decision decide(
      Termination.Kind kind, @Nullable String receivedOn, @Nullable String endsOn, Instant now) {
    List<FieldError> errors = new ArrayList<>();
    LocalDate received = isoDate("receivedOn", receivedOn, errors);
    LocalDate ends = isoDate("endsOn", endsOn, errors);
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return TerminationRules.decide(kind, received, ends, now);
  }

  /**
   * Parses an optional ISO date.
   *
   * @param field the field name
   * @param text the text, or null
   * @param errors collected errors
   * @return the date, or null if missing or malformed
   */
  private static @Nullable LocalDate isoDate(
      String field, @Nullable String text, List<FieldError> errors) {
    if (text == null) {
      return null;
    }
    if (ISO_DATE.matcher(text).matches()) {
      try {
        return LocalDate.parse(text);
      } catch (java.time.DateTimeException malformed) {
        // reported below
      }
    }
    errors.add(new FieldError(field, "FORMAT"));
    return null;
  }

  /**
   * Values of termination and status for the change log (data-model.md: change_log).
   *
   * @param termination the termination, or null
   * @param status the stored status
   * @return field path to value
   */
  private static Map<String, String> terminationValues(
      @Nullable Termination termination, MandateStatus status) {
    Map<String, String> values = new java.util.LinkedHashMap<>();
    values.put("status", status.name());
    if (termination != null) {
      values.put("termination.kind", termination.kind().name());
      values.put("termination.endsOn", termination.endsOn().toString());
      if (termination.receivedOn() != null) {
        values.put("termination.receivedOn", termination.receivedOn().toString());
      }
    }
    return values;
  }

  /**
   * Stores a new termination state on the current version with counted use and change log entry.
   *
   * @param owner the trusted person
   * @param current the stored mandate
   * @param termination the new termination, or null
   * @param status the new stored status
   * @param action the action for the change log
   * @param changes the changed values
   * @param now the current time
   * @return the stored mandate
   */
  @SuppressWarnings("TooManyParameters") // the parts of one state change
  private MandateDocument storeState(
      UserId owner,
      MandateDocument current,
      @Nullable Termination termination,
      MandateStatus status,
      ChangeAction action,
      List<FieldChange> changes,
      Instant now) {
    MandateDocument updated = null;
    for (int attempt = 1; updated == null; attempt++) {
      try {
        updated =
            transactions.execute(tx -> {
              limiter.consume(owner, UsageKind.MANDATE_CHANGE);
              MandateDocument next =
                  new MandateDocument(
                      current.id(),
                      current.mandateNumber(),
                      current.ownerId(),
                      status,
                      current.documentsHandedOverOn(),
                      termination,
                      current.dataKey(),
                      current.version() + 1,
                      current.creationRequestId(),
                      current.createdAt(),
                      now,
                      current.content(),
                      current.openVersion());
              if (!mandates.replaceIfCurrent(next, current.version())) {
                throw new StateConflictException("STALE_VERSION");
              }
              changeLog.record(
                  new ChangeRecord(
                      ChangeActor.user(owner),
                      SUBJECT_TYPE,
                      current.id(),
                      action,
                      changes,
                      current.dataKey(),
                      Map.of(),
                      now));
              return next;
            });
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
    return updated;
  }

  /**
   * Decrypts a stored mandate, records the read and returns it.
   *
   * @param owner the trusted person
   * @param document the stored mandate
   * @param now the current time
   * @return the view
   */
  private MandateView readBack(UserId owner, MandateDocument document, Instant now) {
    MandateView view = MandateDeadlines.view(document, protection.decrypt(document), now);
    recordRead(owner, document.id());
    return view;
  }

  /**
   * Rejects a change of the handover date: once stored it stays, and it can be recorded only within
   * 480 hours after the creation (FR-071).
   *
   * @param current the stored mandate
   * @param checked the checked input
   * @param now the current time
   * @throws de.vera.next.shared.ValidationFailedException with {@code NOT_CHANGEABLE}
   */
  private static void requireHandoverChangeable(
      MandateDocument current, ValidatedMandate checked, Instant now) {
    LocalDate stored = current.documentsHandedOverOn();
    LocalDate wanted = checked.documentsHandedOverOn();
    boolean changed = !Objects.equals(stored, wanted);
    boolean periodOver = !now.isBefore(current.createdAt().plus(MandateDeadlines.AFTER_CREATION));
    if (changed && (stored != null || periodOver)) {
      throw new ValidationFailedException(
          List.of(new FieldError("documentsHandedOverOn", "NOT_CHANGEABLE")));
    }
  }

  /**
   * Counts the change, stores the new state if the version is still current and writes the change
   * log entry; runs inside the transaction.
   *
   * @param owner the trusted person
   * @param current the mandate the change is based on
   * @param documentsHandedOverOn the handover date after the change
   * @param after content and totals after the change
   * @param changes the changed fields
   * @param usage the usage limit the change counts against
   * @param now time of the change
   * @return the stored mandate
   * @throws StateConflictException {@code STALE_VERSION} if changed concurrently
   */
  @SuppressWarnings("TooManyParameters") // the parts of one content change
  private MandateDocument storeChange(
      UserId owner,
      MandateDocument current,
      @Nullable LocalDate documentsHandedOverOn,
      StoredContent after,
      List<FieldChange> changes,
      UsageKind usage,
      Instant now) {
    limiter.consume(owner, usage);
    MandateDocument updated =
        new MandateDocument(
            current.id(),
            current.mandateNumber(),
            current.ownerId(),
            current.status(),
            documentsHandedOverOn,
            current.termination(),
            current.dataKey(),
            current.version() + 1,
            current.creationRequestId(),
            current.createdAt(),
            now,
            protection.encrypt(after, current.dataKey(), current.id()),
            current.openVersion());
    if (!mandates.replaceIfCurrent(updated, current.version())) {
      throw new StateConflictException("STALE_VERSION");
    }
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            current.id(),
            ChangeAction.UPDATED,
            changes,
            current.dataKey(),
            Map.of(),
            now));
    return updated;
  }

  /**
   * Finds an own mandate; foreign, deleted, unknown and malformed IDs take the same path, are
   * recorded as {@code MANDATE_NOT_ACCESSIBLE} and answered as not existing (FR-013).
   *
   * @param owner the trusted person
   * @param id the public ID from the link
   * @param now the current time
   * @return the stored mandate
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   */
  private MandateDocument findOwnOrReject(UserId owner, String id, Instant now) {
    boolean wellFormed = MANDATE_ID.matcher(id).matches();
    Optional<MandateDocument> found = wellFormed ? mandates.findOwn(owner, id) : Optional.empty();
    if (found.isEmpty()) {
      events.record(
          new SecurityEvent(
              now,
              SecurityEventType.MANDATE_NOT_ACCESSIBLE,
              owner,
              sourceAddress(),
              CorrelationIds.current(),
              wellFormed ? List.of(id) : List.of(),
              null));
      throw new ResourceNotAccessibleException();
    }
    return found.get();
  }

  /**
   * Stores the mandate, counts the creation and writes the change log entry; runs inside the
   * transaction.
   *
   * @param owner the trusted person
   * @param creationRequestId ID of the form
   * @param number the mandate number
   * @param checked the checked input
   * @param stored content and totals
   * @param now creation time
   * @return the stored mandate
   */
  private MandateDocument insert(
      UserId owner,
      UUID creationRequestId,
      int number,
      ValidatedMandate checked,
      StoredContent stored,
      Instant now) {
    limiter.consume(owner, UsageKind.MANDATE_CREATE);
    String id = newId();
    WrappedDataKey key = protection.newDataKey();
    MandateDocument document =
        new MandateDocument(
            id,
            number,
            owner,
            MandateStatus.ACTIVE,
            checked.documentsHandedOverOn(),
            null,
            key,
            0,
            creationRequestId,
            now,
            now,
            protection.encrypt(stored, key, id),
            new OpenVersion(1, now));
    mandates.insert(document);
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.CREATED,
            creationValues(document, stored),
            key,
            Map.of(),
            now));
    return document;
  }

  /**
   * Answers a repeated submission of a form.
   *
   * @param owner the trusted person
   * @param existing the mandate created by the form
   * @param checked the checked input of the repetition
   * @return the existing mandate, not created now
   * @throws StateConflictException {@code ALREADY_CREATED} if the content differs
   */
  private Creation repeated(UserId owner, MandateDocument existing, ValidatedMandate checked) {
    StoredContent stored = protection.decrypt(existing);
    boolean same =
        stored.content().equals(checked.content())
            && Objects.equals(existing.documentsHandedOverOn(), checked.documentsHandedOverOn());
    if (!same) {
      throw new StateConflictException("ALREADY_CREATED", existing.id());
    }
    recordRead(owner, existing.id());
    return new Creation(MandateDeadlines.view(existing, stored, clock.instant()), false);
  }

  /**
   * All values of a new mandate for the change log, with the values kept by the system (FR-033).
   *
   * @param document the stored mandate
   * @param stored content and totals
   * @return one change per value, old value empty
   */
  private static List<FieldChange> creationValues(MandateDocument document, StoredContent stored) {
    List<FieldChange> changes = new ArrayList<>();
    changes.add(created("mandateNumber", Integer.toString(document.mandateNumber())));
    changes.add(created("ownerId", document.ownerId().toString()));
    changes.add(created("status", document.status().name()));
    MandateChanges.values(stored, document.documentsHandedOverOn())
        .forEach((field, value) -> changes.add(created(field, value)));
    return changes;
  }

  /**
   * A value set at the creation.
   *
   * @param field the field path
   * @param value the value
   * @return the change with empty old value
   */
  private static FieldChange created(String field, String value) {
    return new FieldChange(field, null, value);
  }

  /**
   * Records the read of one mandate before it is returned (FR-045).
   *
   * @param owner the trusted person
   * @param mandateId the mandate
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if recording fails
   */
  private void recordRead(UserId owner, String mandateId) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.MANDATE_READ,
            owner,
            sourceAddress(),
            CorrelationIds.current(),
            List.of(mandateId),
            null));
  }

  /**
   * Creates a new mandate ID.
   *
   * @return 128 random bits in Base64url without padding (22 characters)
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  /**
   * Address of the current request.
   *
   * @return the remote address, or null outside a request
   */
  private static @Nullable String sourceAddress() {
    if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet) {
      return servlet.getRequest().getRemoteAddr();
    }
    return null;
  }

  /**
   * A page of own mandates.
   *
   * @param items the mandates of the page
   * @param total the number of all matching mandates
   */
  public record Listing(List<MandateView> items, long total) {}

  /**
   * Result of a creation.
   *
   * @param mandate the mandate
   * @param created true if created now, false for a repeated submission
   */
  public record Creation(MandateView mandate, boolean created) {}
}
