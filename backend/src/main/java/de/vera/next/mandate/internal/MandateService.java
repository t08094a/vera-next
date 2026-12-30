package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateRemoved;
import de.vera.next.mandate.TerminationChanged;
import de.vera.next.mandate.VersionClosed;
import de.vera.next.mandate.internal.MandateVersionStore.VersionClosing;
import de.vera.next.mandate.internal.draft.DraftStore;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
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
   * Attempts of a creation whose number turned out to be taken; each draws a new one. Write
   * conflicts are no such attempts; they are repeated by {@link TransactionRetries}.
   */
  private static final int MAX_NUMBERS = 5;

  /** Format of a mandate ID: 128 bits in Base64url without padding. */
  private static final Pattern MANDATE_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

  /** Time zone of calendar days. */
  private static final java.time.ZoneId BERLIN = java.time.ZoneId.of("Europe/Berlin");

  /** Days after the handover within which the objection must have been received (FR-068). */
  private static final int OBJECTION_RECEIPT_DAYS = 14;

  /** Subject type in the change log. */
  static final String SUBJECT_TYPE = "MANDATE";

  /** Change log field of the direct debit authorisation of a previous policyholder (042). */
  private static final String PREVIOUS_DIRECT_DEBIT = "policyholderChange.previousDirectDebit";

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
  private final MandateLetterStore letters;
  private final SignedDocumentStore signedDocuments;
  private final MandateQueryStore queries;
  private final TodayVatRates vatRates;
  private final ClearanceCostLimit clearanceLimit;
  private final Letterhead letterhead;
  private final TrustedPersonContact details;
  private final ApplicationEventPublisher publisher;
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
   * @param letters the letters of the terminations, removed with their place or the mandate (spec
   *     030 FR-007, FR-031)
   * @param signedDocuments the signed documents, removed with the mandate (spec 044 FR-041)
   * @param queries the queries of the office, removed with the mandate (spec 046 FR-024)
   * @param vatRates the VAT rates of today, for converting positions (spec 010 FR-030)
   * @param clearanceLimit the highest share of the clearance costs (spec 013 FR-012)
   * @param letterhead the letterhead; without it no mandate is created (spec 021 FR-021)
   * @param details name and phone of the trusted person; without them no mandate is created (spec
   *     023 FR-007)
   * @param publisher publishes closed versions, terminations and deletions in their transaction
   *     (046 research R1)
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
      MandateLetterStore letters,
      SignedDocumentStore signedDocuments,
      MandateQueryStore queries,
      TodayVatRates vatRates,
      ClearanceCostLimit clearanceLimit,
      Letterhead letterhead,
      TrustedPersonContact details,
      ApplicationEventPublisher publisher,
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
    this.letters = letters;
    this.signedDocuments = signedDocuments;
    this.queries = queries;
    this.vatRates = vatRates;
    this.clearanceLimit = clearanceLimit;
    this.letterhead = letterhead;
    this.details = details;
    this.publisher = publisher;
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
    MandateContent checked = validator.validateNew(input);
    // A new mandate has no positions, so each of the sums 1 to 4 must be 0.00 (017 FR-002).
    requireSumsOfPositions(checked.insuredSums(), List.of());
    ClearanceCap.require(checked.insuredSums(), clearanceLimit.clearanceMaxPercent());
    if (mandates.createdAndDeleted(owner, creationRequestId)) {
      throw new StateConflictException("ALREADY_CREATED");
    }
    Optional<MandateDocument> existing = mandates.findByCreationRequest(owner, creationRequestId);
    if (existing.isPresent()) {
      return repeated(owner, existing.get(), checked);
    }
    StoredContent stored = new StoredContent(checked, TotalSums.forCreation(checked.insuredSums()));
    MandateDocument created = null;
    Integer number = null;
    int numbersTaken = 0;
    TransactionRetries retries = TransactionRetries.start();
    while (created == null) {
      limiter.requireAvailable(owner, UsageKind.MANDATE_CREATE);
      if (number == null) {
        number = numbers.next();
      }
      int taken = number;
      try {
        created =
            transactions.execute(status -> insert(owner, creationRequestId, taken, stored, now));
      } catch (DataAccessException | TransactionException conflict) {
        // After a transient conflict the number is used again: usually nothing was stored. If a
        // commit with unknown result did store the mandate, the lookup below finds it; if not,
        // the unique index rejects the number again and the next attempt draws a new one. After a
        // unique index conflict the number may be taken. Spring reports a write conflict as
        // DataIntegrityViolationException too, so the transient errors are told apart first;
        // otherwise every repetition would use up a number.
        if (!TransactionRetries.transientError(conflict)) {
          if (!(conflict instanceof DataIntegrityViolationException)) {
            throw conflict;
          }
          number = null;
          numbersTaken++;
        }
        if (mandates.createdAndDeleted(owner, creationRequestId)) {
          throw new StateConflictException("ALREADY_CREATED");
        }
        Optional<MandateDocument> other = mandates.findByCreationRequest(owner, creationRequestId);
        if (other.isPresent()) {
          return repeated(owner, other.get(), checked);
        }
        if (numbersTaken == MAX_NUMBERS || !retries.pause()) {
          throw conflict;
        }
      }
    }
    recordRead(owner, created.id());
    return new Creation(MandateDeadlines.view(created, stored, clock.instant()), true);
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
   * FR-028, FR-033, FR-034, FR-070). The handover of the documents is no part of it; only the
   * closing of version 1 stores it (033 FR-005, FR-006).
   *
   * <p>Order of the checks: own mandate (otherwise as not existing), not archived, current version,
   * valid input. Without effective change nothing is counted, stored or logged. Otherwise the
   * content, the new version and the change log entry with the changed fields only are stored in
   * one transaction, whose update filters on ID, owner, status and version, so a concurrent change
   * is never overwritten (research R8).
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
    requireChangeable(current, version, now);
    MandateContent checked = validator.validate(input);
    StoredContent before = protection.decrypt(current);
    requireCertificateUnchanged(current, before.content(), checked, positionsVatRate);
    List<Position> positions = before.content().positions();
    if (positionsVatRate != null) {
      positions = converted(before.content(), checked, positions, positionsVatRate);
    }
    requireSumsOfPositions(checked.insuredSums(), positions);
    // Without open version the single values are unchanged (checked above); a limit lowered since
    // the last version must not block a change of master data (020 FR-004).
    if (current.openVersion() != null) {
      ClearanceCap.require(checked.insuredSums(), clearanceLimit.clearanceMaxPercent());
    }
    return storeContent(
        owner,
        current,
        before,
        checked
            .withHolder(checked.holder(), before.content().policyholderChanges())
            .withBuildings(before.content().buildings(), before.content().groups(), positions),
        UsageKind.MANDATE_CHANGE,
        now,
        null);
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
   * @param documentsHandedOverOn the handover of the documents after the step (033 FR-006); every
   *     step except the closing of version 1 passes on the stored one
   * @param zeroes whether the closed version sets the terminated mandate to 0,00 €; its number is
   *     then stored with the termination (045 FR-003)
   */
  record VersionStepResult(
      MandateContent content,
      @Nullable OpenVersion openVersion,
      @Nullable MandateVersion closed,
      ChangeAction action,
      List<FieldChange> details,
      UsageKind usage,
      @Nullable VersionDocument document,
      @Nullable LocalDate documentsHandedOverOn,
      boolean zeroes) {

    /**
     * A step that does not set the mandate to 0,00 €.
     *
     * @param content the content after the step
     * @param openVersion the version in progress after the step
     * @param closed the version closed by the step
     * @param action the action in the change log
     * @param details fields of the step for the change log
     * @param usage the usage limit
     * @param document the PDF of the closed version
     * @param documentsHandedOverOn the handover of the documents after the step
     */
    @SuppressWarnings("TooManyParameters") // the parts of one step
    VersionStepResult(
        MandateContent content,
        @Nullable OpenVersion openVersion,
        @Nullable MandateVersion closed,
        ChangeAction action,
        List<FieldChange> details,
        UsageKind usage,
        @Nullable VersionDocument document,
        @Nullable LocalDate documentsHandedOverOn) {
      this(
          content,
          openVersion,
          closed,
          action,
          details,
          usage,
          document,
          documentsHandedOverOn,
          false);
    }
  }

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
    requireChangeable(current, version, now);
    StoredContent before = protection.decrypt(current);
    VersionStepResult result = step.apply(current, before, now);
    StoredContent after =
        new StoredContent(
            result.content(), before.totals().afterChange(result.content().insuredSums()));
    List<FieldChange> changes = new ArrayList<>(result.details());
    changes.addAll(
        MandateChanges.between(
            MandateChanges.values(before, current.documentsHandedOverOn()),
            MandateChanges.values(after, result.documentsHandedOverOn())));
    MandateDocument updated;
    try {
      updated =
          TransactionRetries.run(() ->
              transactions.execute(
                  status -> storeStep(owner, current, after, result, changes, now)));
    } catch (DuplicateKeyException taken) {
      throw new StateConflictException("STALE_VERSION");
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
    MandateVersion closed = result.closed();
    Termination termination = current.termination();
    MandateDocument updated =
        new MandateDocument(
            current.id(),
            current.mandateNumber(),
            current.ownerId(),
            current.status(),
            result.documentsHandedOverOn(),
            result.zeroes() && termination != null && closed != null
                ? termination.withZeroVersion(closed.number())
                : termination,
            current.pastTerminations(),
            current.dataKey(),
            current.version() + 1,
            current.creationRequestId(),
            current.createdAt(),
            now,
            protection.encrypt(after, current.dataKey(), current.id()),
            result.openVersion(),
            current.sumsReviewedOn(),
            current.liftedVersions());
    if (!mandates.replaceIfCurrent(updated, current.version())) {
      throw new StateConflictException("STALE_VERSION");
    }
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
    if (closed != null) {
      publisher.publishEvent(
          new VersionClosed(
              current.id(), closed.number(), reportedKind(current, closed), closed.closedAt()));
    }
    return updated;
  }

  /**
   * What a closed version means for the office (046 FR-005).
   *
   * @param before the mandate before the closing, with the version in progress
   * @param closed the closed version
   * @return the kind
   */
  private static VersionClosed.Kind reportedKind(MandateDocument before, MandateVersion closed) {
    OpenVersion open = before.openVersion();
    return switch (closed.kind()) {
      case NEW ->
          open != null && open.takenOver()
              ? VersionClosed.Kind.TAKEN_OVER
              : VersionClosed.Kind.NEW_MANDATE;
      case INCREASE -> VersionClosed.Kind.INCREASE;
      case DECREASE -> VersionClosed.Kind.DECREASE;
      case DATA_CHANGE -> VersionClosed.Kind.DATA_CHANGE;
    };
  }

  /**
   * Records that the stored PDF of a version is damaged (021 FR-015); no contents.
   *
   * @param mandateId the mandate
   */
  void recordDocumentIntegrityFailure(String mandateId) {
    recordDocumentIntegrityFailure(mandateId, trustedPersons.current());
  }

  /**
   * Records that a stored PDF is damaged that another account than the trusted person reads (046
   * FR-011).
   *
   * @param mandateId the mandate
   * @param reader the account
   */
  void recordDocumentIntegrityFailure(String mandateId, UserId reader) {
    events.record(
        new SecurityEvent(
            clock.instant(),
            SecurityEventType.DOCUMENT_INTEGRITY_FAILED,
            reader,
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
    return changeContent(id, version, change, null);
  }

  /**
   * Changes the content like {@link #changeContent(String, long, ContentChange)} and runs a further
   * step in the same transaction, also if the content stays as it is (048 FR-001).
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param change computes the new content from the stored one
   * @param step the further step, or {@code null}; if it fails, nothing is stored
   * @return the mandate after the change
   */
  MandateView changeContent(
      String id, long version, ContentChange change, @Nullable StoredStep step) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(current, version, now);
    if (current.openVersion() == null) {
      throw new StateConflictException("VERSION_NOT_OPEN");
    }
    StoredContent before = protection.decrypt(current);
    MandateContent after = change.apply(before.content(), current, now);
    return storeContent(owner, current, before, after, UsageKind.POSITION_CHANGE, now, step);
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

  /** A further step in the transaction that stores a content. */
  @FunctionalInterface
  interface StoredStep {

    /**
     * Runs the step.
     *
     * @param owner the trusted person
     * @param content the content as stored
     * @param now the time of the change
     */
    void run(UserId owner, MandateContent content, Instant now);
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
   * @param usage the usage limit the change counts against
   * @param now the time of the change
   * @param step a further step in the transaction, or {@code null}
   * @return the mandate after the change
   */
  @SuppressWarnings("TooManyParameters") // the parts of one content change
  private MandateView storeContent(
      UserId owner,
      MandateDocument current,
      StoredContent before,
      MandateContent content,
      UsageKind usage,
      Instant now,
      @Nullable StoredStep step) {
    String id = current.id();
    StoredContent after =
        new StoredContent(content, before.totals().afterChange(content.insuredSums()));
    List<FieldChange> changes =
        MandateChanges.between(
            MandateChanges.values(before, current.documentsHandedOverOn()),
            MandateChanges.values(after, current.documentsHandedOverOn()));
    if (changes.isEmpty()) {
      if (step != null) {
        TransactionRetries.run(
            () -> transactions.executeWithoutResult(status -> step.run(owner, content, now)));
      }
      recordRead(owner, id);
      return MandateDeadlines.view(current, before, now);
    }
    MandateDocument updated =
        TransactionRetries.run(() ->
            transactions.execute(status -> {
              MandateDocument stored = storeChange(owner, current, after, changes, usage, now);
              if (step != null) {
                step.run(owner, content, now);
              }
              return stored;
            }));
    recordRead(owner, id);
    return MandateDeadlines.view(updated, after, clock.instant());
  }

  /**
   * Reads an own mandate without its content, for a preview of its terminations; not a reading
   * access, because nothing of the content is decrypted.
   *
   * @param id the public ID
   * @return the stored mandate
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   */
  MandateDocument findOwnDocument(String id) {
    return findOwnOrReject(trustedPersons.current(), id, clock.instant());
  }

  /** Tells whether a change of the terminations is allowed although the mandate is archived. */
  @FunctionalInterface
  interface TerminationGuard {

    /** No change of an archived mandate (001 FR-028). */
    TerminationGuard ACTIVE_ONLY = (current, now) -> false;

    /**
     * Checks the exception; may also reject the change for another reason.
     *
     * @param current the stored own mandate
     * @param now the time of the change
     * @return true if allowed at an archived mandate
     */
    boolean allowsArchived(MandateDocument current, Instant now);
  }

  /** Computes a change of the terminations from the stored mandate (030). */
  @FunctionalInterface
  interface TerminationStep {

    /**
     * Computes the change.
     *
     * @param current the stored own mandate of the expected version
     * @param now the time of the change
     * @return what to store
     */
    TerminationChange apply(MandateDocument current, Instant now);
  }

  /**
   * What a change of the terminations stores. Files of letters the terminations no longer refer to
   * are deleted with it (030 FR-007, FR-008, FR-013).
   *
   * @param status the stored status after the change
   * @param after the terminations after the change
   * @param action the action in the change log
   * @param changes the changed values
   * @param usage the usage limit the change counts against, or null if already counted
   * @param letter a new letter the terminations refer to, or null
   * @param certificate the insurance certificate that applies again, or null if it stays (045)
   */
  record TerminationChange(
      MandateStatus status,
      TerminationHistory after,
      ChangeAction action,
      List<FieldChange> changes,
      @Nullable UsageKind usage,
      @Nullable CheckedLetter letter,
      @Nullable CertificateChange certificate) {

    /**
     * A change that leaves the insurance certificate as it is.
     *
     * @param status the stored status after the change
     * @param after the terminations after the change
     * @param action the action in the change log
     * @param changes the changed values
     * @param usage the usage limit, or null
     * @param letter a new letter, or null
     */
    TerminationChange(
        MandateStatus status,
        TerminationHistory after,
        ChangeAction action,
        List<FieldChange> changes,
        @Nullable UsageKind usage,
        @Nullable CheckedLetter letter) {
      this(status, after, action, changes, usage, letter, null);
    }
  }

  /**
   * The insurance certificate after a version of 0,00 € was lifted or applies again (045 FR-013,
   * FR-016).
   *
   * @param content the content of the mandate with its totals
   * @param liftedVersions the versions that no longer count
   * @param changes the changed values, for the change log
   */
  record CertificateChange(
      StoredContent content, List<LiftedVersion> liftedVersions, List<FieldChange> changes) {}

  /**
   * Checks that a change of the terminations is allowed, before a file is processed for it; {@link
   * #changeTerminations} checks again.
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param guard the exception for archived mandates
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  void requireTerminationsChangeable(String id, long version, TerminationGuard guard) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(current, version, now, guard.allowsArchived(current, now));
  }

  /**
   * Changes the terminations of an own mandate (001 FR-063 to FR-069, 030): same checks, version
   * and change log as every change. Terminations, letters, counted use and change log entry are
   * stored in one transaction or not at all; marks of the retention run stay, and so does the
   * content unless a version of 0,00 € is lifted or applies again (045 FR-013).
   *
   * @param id the public ID
   * @param version the version the change is based on
   * @param guard the exception for archived mandates
   * @param step computes the change; may throw {@link ValidationFailedException} or {@link
   *     StateConflictException}
   * @return the mandate after the change
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  MandateView changeTerminations(
      String id, long version, TerminationGuard guard, TerminationStep step) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(current, version, now, guard.allowsArchived(current, now));
    TerminationChange change = step.apply(current, now);
    CertificateChange certificate = change.certificate();
    MandateDocument updated =
        current.withTerminations(
            change.status(),
            change.after(),
            certificate == null ? current.liftedVersions() : certificate.liftedVersions(),
            certificate == null
                ? null
                : protection.encrypt(certificate.content(), current.dataKey(), current.id()),
            now);
    TransactionRetries.run(
        () -> transactions.executeWithoutResult(tx -> storeTerminations(current, updated, change)));
    return readBack(owner, updated, now);
  }

  /**
   * Stores a change of the terminations; runs inside the transaction.
   *
   * @param current the stored mandate
   * @param updated the mandate after the change
   * @param change the change
   * @throws StateConflictException {@code STALE_VERSION} if changed concurrently
   */
  private void storeTerminations(
      MandateDocument current, MandateDocument updated, TerminationChange change) {
    UsageKind usage = change.usage();
    if (usage != null) {
      limiter.consume(current.ownerId(), usage);
    }
    if (!mandates.storeTerminations(current, updated)) {
      throw new StateConflictException("STALE_VERSION");
    }
    CheckedLetter letter = change.letter();
    if (letter != null) {
      letters.insert(current, letter);
    }
    Set<String> unused = new HashSet<>(TerminationHistory.of(current).letterIds());
    unused.removeAll(change.after().letterIds());
    letters.remove(unused);
    List<FieldChange> changes = new ArrayList<>(change.changes());
    CertificateChange certificate = change.certificate();
    if (certificate != null) {
      changes.addAll(certificate.changes());
    }
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(current.ownerId()),
            SUBJECT_TYPE,
            current.id(),
            change.action(),
            changes,
            current.dataKey(),
            Map.of(),
            updated.updatedAt()));
    publishTermination(current, updated);
  }

  /**
   * Publishes that a termination was recorded, changed or lifted (046 FR-006); not without a closed
   * version and not if only a letter was added.
   *
   * @param before the mandate before the change
   * @param after the mandate after the change
   */
  private void publishTermination(MandateDocument before, MandateDocument after) {
    if (sameEnd(before.termination(), after.termination())) {
      return;
    }
    VersionClosing last = versions.lastClosings(List.of(after)).get(after.id());
    if (last != null) {
      publisher.publishEvent(
          new TerminationChanged(
              after.id(), last.number(), after.termination() != null, after.updatedAt()));
    }
  }

  /**
   * Whether two terminations end the contract alike.
   *
   * @param before the termination before, if any
   * @param after the termination after, if any
   * @return true with the same kind, receipt and end, or without both
   */
  private static boolean sameEnd(@Nullable Termination before, @Nullable Termination after) {
    if (before == null || after == null) {
      return before == null && after == null;
    }
    return before.kind() == after.kind()
        && before.endsOn().equals(after.endsOn())
        && Objects.equals(before.receivedOn(), after.receivedOn());
  }

  /**
   * Revokes the direct debit authorisation of an own archived mandate after confirmation (027
   * FR-024), so a collection for an earlier day leaves it out (027 FR-020). Besides a missing
   * letter (030 FR-014) and a corrected handover (039 FR-009) it is the only change an archived
   * mandate allows; an active one is changed with {@link #update(String, long, MandateInput)}.
   *
   * <p>A previous policyholder still pays the years before the change, every year until its version
   * is closed, and after a termination by the acquirer (042 FR-013, FR-014). Their authorisation
   * can therefore be revoked at any time, also at an active mandate.
   *
   * @param id the public ID
   * @param version the version the revocation is based on
   * @param changeVersion the version of the change that replaced the policyholder who revokes; null
   *     for the current policyholder
   * @return the mandate without this direct debit authorisation and bank account
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code NOT_ARCHIVED}, {@code ARCHIVED} after the deletion of
   *     data without retention duty, {@code STALE_VERSION} or {@code NO_DIRECT_DEBIT}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  public MandateView revokeDirectDebit(String id, long version, @Nullable Integer changeVersion) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    if (changeVersion == null && EffectiveStatus.of(current, now) == MandateStatus.ACTIVE) {
      throw new StateConflictException("NOT_ARCHIVED");
    }
    RetentionMarks marks = current.retention();
    if (marks != null && marks.reduced()) {
      // Rejects as every other change of an archived mandate, with its security event.
      requireChangeable(current, version, now);
    }
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
    StoredContent before = protection.decrypt(current);
    MandateContent content =
        changeVersion == null
            ? before.content().withoutDirectDebit()
            : before.content().withoutDirectDebitBefore(changeVersion);
    if (content.equals(before.content())) {
      throw new StateConflictException("NO_DIRECT_DEBIT");
    }
    StoredContent after = new StoredContent(content, before.totals());
    MandateDocument updated =
        current.withContent(protection.encrypt(after, current.dataKey(), id), now);
    storeInTransaction(
        updated,
        () -> mandates.storeCorrectedContent(updated, version),
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.UPDATED,
            changeVersion == null
                ? MandateChanges.between(before.content().values(), after.content().values())
                : List.of(new FieldChange(PREVIOUS_DIRECT_DEBIT, "true", "false")),
            current.dataKey(),
            Map.of(),
            now));
    return readBack(owner, updated, now);
  }

  /**
   * Counts and stores a change of a mandate with its change log entry, in one transaction.
   *
   * @param updated the mandate after the change
   * @param store stores the mandate; false if it was changed concurrently
   * @param entry the change log entry
   * @throws StateConflictException {@code STALE_VERSION} if changed concurrently
   */
  private void storeInTransaction(
      MandateDocument updated, BooleanSupplier store, ChangeRecord entry) {
    TransactionRetries.run(() ->
        transactions.executeWithoutResult(tx -> {
          limiter.consume(updated.ownerId(), UsageKind.MANDATE_CHANGE);
          if (!store.getAsBoolean()) {
            throw new StateConflictException("STALE_VERSION");
          }
          changeLog.record(entry);
        }));
  }

  /** Computes the correction of the handover from the stored mandate (039). */
  @FunctionalInterface
  interface HandoverStep {

    /**
     * Computes the correction.
     *
     * @param current the stored own mandate of the expected version
     * @return what to store
     */
    HandoverChange apply(MandateDocument current);
  }

  /**
   * A checked correction of the handover.
   *
   * @param versionNumber the version whose handover is corrected
   * @param before the stored date
   * @param correct the correct date
   * @param reason the reason, for the change log only
   * @param content the content with the correct date for a version whose policyholder changed (042
   *     FR-010), or null for version 1, whose date is stored at the mandate
   */
  record HandoverChange(
      int versionNumber,
      LocalDate before,
      LocalDate correct,
      String reason,
      @Nullable StoredContent content) {

    /**
     * The change log fields: both dates and the reason (039 FR-006), for a change of the
     * policyholder with its version.
     *
     * @return the fields
     */
    List<FieldChange> logged() {
      List<FieldChange> fields = new ArrayList<>();
      if (content != null) {
        fields.add(new FieldChange("versionNumber", null, Integer.toString(versionNumber)));
      }
      fields.add(
          new FieldChange(
              content == null ? HandoverDates.FIELD : "policyholderChange." + HandoverDates.FIELD,
              before.toString(),
              correct.toString()));
      fields.add(new FieldChange("documentsHandoverReason", null, reason));
      return fields;
    }

    /**
     * Hides reason and dates.
     *
     * @return the version only
     */
    @Override
    public String toString() {
      return "HandoverChange[version=" + versionNumber + "]";
    }
  }

  /**
   * Corrects the stored handover of an own mandate (039 FR-001, FR-006, FR-009), also of a
   * terminated or archived one. Only the date changes; everything else, status, termination and
   * marks of the retention run stay. Date, counted use and change log entry with both dates and the
   * reason are stored in one transaction or not at all.
   *
   * @param id the public ID
   * @param version the version the correction is based on
   * @param step computes the correction; may throw {@link ValidationFailedException} or {@link
   *     StateConflictException}
   * @return the mandate with the correct date
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code STALE_VERSION}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  MandateView correctHandover(String id, long version, HandoverStep step) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
    HandoverChange change = step.apply(current);
    StoredContent content = change.content();
    MandateDocument updated =
        content == null
            ? current.withHandover(change.correct(), now)
            : current.withContent(protection.encrypt(content, current.dataKey(), id), now);
    storeInTransaction(
        updated,
        () ->
            content == null
                ? mandates.storeCorrectedHandover(updated, version)
                : mandates.storeCorrectedContent(updated, version),
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.HANDOVER_CORRECTED,
            change.logged(),
            current.dataKey(),
            Map.of(),
            now));
    return readBack(owner, updated, now);
  }

  /** Checks a review without a change at the stored mandate (040). */
  @FunctionalInterface
  interface ReviewStep {

    /**
     * Checks whether the review is possible.
     *
     * @param current the stored own mandate of the expected version
     * @param now the time of the review
     * @return the checked note, for the change log only
     */
    String apply(MandateDocument current, Instant now);
  }

  /**
   * Stores that the insured sums of an own active mandate were reviewed today without a change (040
   * FR-007, FR-008). Only the day changes. Day, counted use and change log entry with the note are
   * stored in one transaction or not at all.
   *
   * @param id the public ID
   * @param version the version the review is based on
   * @param step checks the review; may throw {@link ValidationFailedException} or {@link
   *     StateConflictException}
   * @return the mandate with the day of the review
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws ResourceNotAccessibleException if the mandate is not an own one
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   * @throws de.vera.next.shared.UsageLimitExceededException after 20 changes of the day
   */
  MandateView confirmReview(String id, long version, ReviewStep step) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    MandateDocument current = findOwnOrReject(owner, id, now);
    requireChangeable(current, version, now);
    String note = step.apply(current, now);
    LocalDate before = current.sumsReviewedOn();
    LocalDate today = LocalDate.ofInstant(now, BERLIN);
    MandateDocument updated = current.withSumsReviewed(today, now);
    storeInTransaction(
        updated,
        () -> mandates.replaceIfCurrent(updated, version),
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.SUMS_REVIEWED,
            List.of(
                new FieldChange(
                    MandateDocument.SUMS_REVIEWED_ON,
                    before == null ? null : before.toString(),
                    today.toString()),
                new FieldChange("sumsReviewNote", null, note)),
            current.dataKey(),
            Map.of(),
            now));
    return readBack(owner, updated, now);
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
   * the 20th day after the handover (Europe/Berlin) and until the first change of the policyholder
   * is closed (042 FR-009). The receipt lies between the handover and 14 days after it and not in
   * the future. The entry {@code OBJECTED} keeps handover and receipt.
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
    if (handover == null
        || today.isAfter(handover.plusDays(MandateDeadlines.OBJECTION_DAYS))
        || PolicyholderChanges.anyClosed(
            protection.decrypt(current).content(), current.openVersion())) {
      throw deletionRejected(owner, current, now, "OBJECTION_NOT_POSSIBLE");
    }
    List<FieldError> errors = new ArrayList<>();
    LocalDate received = IsoDates.parse("receivedOn", receivedOn, errors);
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
    TransactionRetries.run(() ->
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
          letters.removeAllOf(current.id());
          signedDocuments.removeAllOf(current.id());
          queries.removeAllOf(current.id());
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
          publisher.publishEvent(new MandateRemoved(current.id(), current.mandateNumber(), now));
        }));
  }

  /**
   * Rejects changes of archived mandates, with security event, and of outdated versions.
   *
   * @param current the stored mandate
   * @param version the version the change is based on
   * @param now the current time
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  private void requireChangeable(MandateDocument current, long version, Instant now) {
    requireChangeable(current, version, now, false);
  }

  /**
   * Like {@link #requireChangeable(MandateDocument, long, Instant)}, with the exception for letters
   * of archived mandates (030 FR-014).
   *
   * @param current the stored mandate
   * @param version the version the change is based on
   * @param now the current time
   * @param allowedArchived whether this change is allowed at an archived mandate
   * @throws StateConflictException {@code ARCHIVED} or {@code STALE_VERSION}
   */
  private void requireChangeable(
      MandateDocument current, long version, Instant now, boolean allowedArchived) {
    if (!allowedArchived && EffectiveStatus.of(current, now) != MandateStatus.ACTIVE) {
      throw archivedChangeRejected(current, now);
    }
    if (current.version() != version) {
      throw new StateConflictException("STALE_VERSION");
    }
  }

  /**
   * Records a rejected change of an archived mandate and returns the conflict.
   *
   * @param current the stored own mandate
   * @param now the current time
   * @return the conflict {@code ARCHIVED} to throw
   */
  StateConflictException archivedChangeRejected(MandateDocument current, Instant now) {
    events.record(
        new SecurityEvent(
            now,
            SecurityEventType.ARCHIVED_CHANGE_REJECTED,
            current.ownerId(),
            sourceAddress(),
            CorrelationIds.current(),
            List.of(current.id()),
            null));
    return new StateConflictException("ARCHIVED");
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
   * Counts the change, stores the new state if the version is still current and writes the change
   * log entry; runs inside the transaction.
   *
   * @param owner the trusted person
   * @param current the mandate the change is based on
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
            current.documentsHandedOverOn(),
            current.termination(),
            current.pastTerminations(),
            current.dataKey(),
            current.version() + 1,
            current.creationRequestId(),
            current.createdAt(),
            now,
            protection.encrypt(after, current.dataKey(), current.id()),
            current.openVersion(),
            current.sumsReviewedOn(),
            current.liftedVersions());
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
   * @param stored content and totals
   * @param now creation time
   * @return the stored mandate
   */
  private MandateDocument insert(
      UserId owner, UUID creationRequestId, int number, StoredContent stored, Instant now) {
    limiter.consume(owner, UsageKind.MANDATE_CREATE);
    String id = newId();
    WrappedDataKey key = protection.newDataKey();
    MandateDocument document =
        new MandateDocument(
            id,
            number,
            owner,
            MandateStatus.ACTIVE,
            null,
            null,
            List.of(),
            key,
            0,
            creationRequestId,
            now,
            now,
            protection.encrypt(stored, key, id),
            new OpenVersion(1, now),
            null,
            List.of());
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
  private Creation repeated(UserId owner, MandateDocument existing, MandateContent checked) {
    StoredContent stored = protection.decrypt(existing);
    if (!stored.content().equals(checked)) {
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
   * Result of a creation.
   *
   * @param mandate the mandate
   * @param created true if created now, false for a repeated submission
   */
  public record Creation(MandateView mandate, boolean created) {}
}
