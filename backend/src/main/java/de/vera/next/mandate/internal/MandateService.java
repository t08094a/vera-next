package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.validation.MandateInputValidator;
import de.vera.next.mandate.internal.validation.ValidatedMandate;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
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
   * or the unique index; MongoDB then aborts one transaction, which is repeated.
   */
  private static final int MAX_ATTEMPTS = 3;

  /** Format of a mandate ID: 128 bits in Base64url without padding. */
  private static final Pattern MANDATE_ID = Pattern.compile("[A-Za-z0-9_-]{22}");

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
   * @throws StateConflictException {@code ALREADY_CREATED} or {@code MANDATE_NUMBERS_EXHAUSTED}
   * @throws de.vera.next.shared.UsageLimitExceededException after 10 creations of the day
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the read is not recorded
   */
  public Creation create(UUID creationRequestId, MandateInput input) {
    UserId owner = trustedPersons.current();
    Instant now = clock.instant();
    ValidatedMandate checked = validator.validate(input, now);
    Optional<MandateDocument> existing = mandates.findByCreationRequest(owner, creationRequestId);
    if (existing.isPresent()) {
      return repeated(owner, existing.get(), checked);
    }
    StoredContent stored =
        new StoredContent(
            checked.content(), TotalSums.forCreation(checked.content().insuredSums()));
    MandateDocument created = null;
    for (int attempt = 1; created == null; attempt++) {
      limiter.requireAvailable(owner, UsageKind.MANDATE_CREATE);
      int number = numbers.next();
      try {
        created =
            transactions.execute(
                status -> insert(owner, creationRequestId, number, checked, stored, now));
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        Optional<MandateDocument> other = mandates.findByCreationRequest(owner, creationRequestId);
        if (other.isPresent()) {
          return repeated(owner, other.get(), checked);
        }
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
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
    boolean wellFormed = MANDATE_ID.matcher(id).matches();
    Optional<MandateDocument> found = wellFormed ? mandates.findOwn(owner, id) : Optional.empty();
    Instant now = clock.instant();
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
    MandateView view = MandateDeadlines.view(found.get(), protection.decrypt(found.get()), now);
    recordRead(owner, id);
    return view;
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
            protection.encrypt(stored, key, id));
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
   * @throws StateConflictException {@code ALREADY_CREATED} if the content differs or the mandate
   *     was deleted
   */
  private Creation repeated(UserId owner, MandateDocument existing, ValidatedMandate checked) {
    if (existing.status() == MandateStatus.DELETED) {
      throw new StateConflictException("ALREADY_CREATED");
    }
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
    stored.content().values().forEach((field, value) -> changes.add(created(field, value)));
    if (document.documentsHandedOverOn() != null) {
      changes.add(created("documentsHandedOverOn", document.documentsHandedOverOn().toString()));
    }
    changes.add(created("totalSumNew", MandateContent.plain(stored.totals().totalSumNew())));
    changes.add(
        created("totalSumPrevious", MandateContent.plain(stored.totals().totalSumPrevious())));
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
