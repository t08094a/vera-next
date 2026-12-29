package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.organisation.ClearanceCostLimit;
import de.vera.next.organisation.Letterhead;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import de.vera.next.trustedperson.TrustedPersonContact;
import java.math.BigDecimal;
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
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates and replaces mandates taken over from the old system VERA (024 FR-007, FR-010, FR-013,
 * research R7, R8), with the same rules as an entered mandate: the trusted person is the owner, the
 * content is encrypted, version 1 is open and every step stands in the change log.
 *
 * <p>The limit of ten creations a day does not apply; the import has its own limit per request.
 */
@Service
public class MandateImports {

  private static final String SUBJECT_TYPE = "MANDATE";
  private static final int ID_BYTES = 16;
  private static final int MAX_ATTEMPTS = 5;

  private final TrustedPersons trustedPersons;
  private final MandateRepository mandates;
  private final MandateNumberAllocator numbers;
  private final ContentProtection protection;
  private final ChangeLog changeLog;
  private final TransactionTemplate transactions;
  private final ClearanceCostLimit clearanceLimit;
  private final Letterhead letterhead;
  private final TrustedPersonContact details;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param trustedPersons the logged in trusted person
   * @param mandates the stored mandates
   * @param numbers the counter of mandate numbers
   * @param protection encryption of the content
   * @param changeLog the change log
   * @param transactions database transactions
   * @param clearanceLimit the limit of sum 7 (017)
   * @param letterhead the letterhead, which must be complete (021 FR-021)
   * @param details name and phone of the trusted person (023 FR-007)
   * @param clock the clock
   */
  @SuppressWarnings("TooManyParameters") // the collaborators of a creation
  MandateImports(
      TrustedPersons trustedPersons,
      MandateRepository mandates,
      MandateNumberAllocator numbers,
      ContentProtection protection,
      ChangeLog changeLog,
      TransactionTemplate transactions,
      ClearanceCostLimit clearanceLimit,
      Letterhead letterhead,
      TrustedPersonContact details,
      Clock clock) {
    this.trustedPersons = trustedPersons;
    this.mandates = mandates;
    this.numbers = numbers;
    this.protection = protection;
    this.changeLog = changeLog;
    this.transactions = transactions;
    this.clearanceLimit = clearanceLimit;
    this.letterhead = letterhead;
    this.details = details;
    this.clock = clock;
  }

  /**
   * The logged in trusted person, after the same locks as for creating a mandate (024 FR-014).
   *
   * @return the trusted person
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws StateConflictException {@code SETTINGS_INCOMPLETE} without complete letterhead, {@code
   *     TRUSTED_PERSON_INCOMPLETE} without name and phone of the trusted person
   */
  public UserId requireCreationAllowed() {
    UserId owner = trustedPersons.current();
    if (letterhead.current().incomplete()) {
      throw new StateConflictException("SETTINGS_INCOMPLETE");
    }
    if (!details.complete(owner)) {
      throw new StateConflictException(VersionDocuments.TRUSTED_PERSON_INCOMPLETE);
    }
    return owner;
  }

  /**
   * Checks the limit of sum 7 like the creation of a mandate (017) and the size of the content.
   *
   * @param content the mapped content
   * @throws de.vera.next.shared.ValidationFailedException if sum 7 is too high or the mandate too
   *     large to store
   */
  public void check(MandateContent content) {
    ClearanceCap.require(content.insuredSums(), clearanceLimit.clearanceMaxPercent());
    protection.requireStorable(
        new StoredContent(content, TotalSums.forCreation(content.insuredSums())));
  }

  /** Whom a mandate number belongs to (024 FR-010). */
  public enum NumberUse {
    /** Nobody has the number. */
    FREE,
    /** An own mandate without closed version: it may be replaced. */
    OWN_OPEN,
    /** An own mandate with a closed version, or one that is no longer active: only skipping. */
    OWN_CLOSED,
    /** A mandate of another trusted person; nothing about it is told. */
    TAKEN
  }

  /**
   * How a mandate number is used.
   *
   * @param owner the trusted person
   * @param mandateNumber the number
   * @return its use
   */
  public NumberUse use(UserId owner, int mandateNumber) {
    return mandates
        .findByNumber(mandateNumber)
        .map(found -> use(owner, found))
        .orElse(NumberUse.FREE);
  }

  /**
   * The own mandate with a number, if it may be replaced.
   *
   * @param owner the trusted person
   * @param mandateNumber the number
   * @return the public ID of the mandate
   */
  public Optional<String> replaceable(UserId owner, int mandateNumber) {
    return mandates
        .findByNumber(mandateNumber)
        .filter(found -> use(owner, found) == NumberUse.OWN_OPEN)
        .map(MandateDocument::id);
  }

  /**
   * How a found mandate with the number relates to the trusted person.
   *
   * @param owner the trusted person
   * @param found the mandate with the number
   * @return its use
   */
  private NumberUse use(UserId owner, MandateDocument found) {
    if (!found.ownerId().equals(owner)) {
      return NumberUse.TAKEN;
    }
    Instant now = clock.instant();
    OpenVersion open = found.openVersion();
    boolean active =
        found.status() == MandateStatus.ACTIVE
            && found.retention() == null
            && EffectiveStatus.of(found, now) == MandateStatus.ACTIVE;
    return active && open != null && open.number() == 1 ? NumberUse.OWN_OPEN : NumberUse.OWN_CLOSED;
  }

  /**
   * Creates a mandate from a file of the old system with open version 1 (024 FR-007, FR-013).
   *
   * @param owner the trusted person
   * @param mandateNumber the number of the file, or {@code null} for a new number
   * @param content the checked content
   * @param totalSumPrevious the total sum of the last print, 0 without print
   * @return the public ID of the new mandate
   * @throws StateConflictException {@code NUMBER_TAKEN} if the number was taken meanwhile
   */
  public String create(
      UserId owner,
      @Nullable Integer mandateNumber,
      MandateContent content,
      BigDecimal totalSumPrevious) {
    check(content);
    StoredContent stored =
        new StoredContent(content, new TotalSums(content.insuredSums().total(), totalSumPrevious));
    Instant now = clock.instant();
    String id = newId();
    for (int attempt = 1; ; attempt++) {
      int taken = mandateNumber == null ? numbers.next() : mandateNumber;
      try {
        // A write conflict with a concurrent transaction on the same number is repeated; whether
        // the number is taken is certain only after that transaction has ended.
        TransactionRetries.run(() ->
            transactions.executeWithoutResult(status -> insert(owner, id, taken, stored, now)));
        break;
      } catch (DataIntegrityViolationException duplicate) {
        if (TransactionRetries.transientError(duplicate)) {
          throw duplicate;
        }
        // A number of the file belongs to whoever stored it first; a new number is drawn again.
        if (mandateNumber != null) {
          throw new StateConflictException("NUMBER_TAKEN");
        }
        if (attempt == MAX_ATTEMPTS) {
          throw duplicate;
        }
      }
    }
    if (mandateNumber != null) {
      numbers.reserveThrough(mandateNumber);
    }
    return id;
  }

  /**
   * Replaces master data and positions of an own mandate whose version 1 is still open (024
   * FR-010); logged as a change. From then on it is a mandate of the old system, so version 1
   * closes without handover (033 FR-013).
   *
   * @param owner the trusted person
   * @param mandateId the public ID
   * @param content the checked content
   * @param totalSumPrevious the total sum of the last print
   * @throws StateConflictException {@code NOT_REPLACEABLE} if the mandate was closed, archived or
   *     changed by another request meanwhile
   */
  public void replace(
      UserId owner, String mandateId, MandateContent content, BigDecimal totalSumPrevious) {
    check(content);
    MandateDocument current =
        mandates
            .findOwn(owner, mandateId)
            .filter(found -> use(owner, found) == NumberUse.OWN_OPEN)
            .orElseThrow(() -> new StateConflictException("NOT_REPLACEABLE"));
    OpenVersion open = Objects.requireNonNull(current.openVersion());
    StoredContent before = protection.decrypt(current);
    StoredContent after =
        new StoredContent(content, new TotalSums(content.insuredSums().total(), totalSumPrevious));
    List<FieldChange> changes =
        MandateChanges.between(
            MandateChanges.values(before, current.documentsHandedOverOn()),
            MandateChanges.values(after, current.documentsHandedOverOn()));
    if (changes.isEmpty()) {
      return;
    }
    Instant now = clock.instant();
    TransactionRetries.run(() ->
        transactions.executeWithoutResult(status -> {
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
                  OpenVersion.takenOver(open.startedAt()),
                  current.sumsReviewedOn(),
                  current.liftedVersions());
          if (!mandates.replaceIfCurrent(updated, current.version())) {
            throw new StateConflictException("NOT_REPLACEABLE");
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
        }));
  }

  /**
   * Stores the new mandate and its change log entry {@code IMPORTED} with all values; runs inside
   * the transaction.
   *
   * @param owner the trusted person
   * @param id the public ID
   * @param number the mandate number
   * @param stored content and totals
   * @param now the time
   */
  private void insert(UserId owner, String id, int number, StoredContent stored, Instant now) {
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
            UUID.randomUUID(),
            now,
            now,
            protection.encrypt(stored, key, id),
            OpenVersion.takenOver(now),
            null,
            List.of());
    mandates.insert(document);
    List<FieldChange> values = new ArrayList<>();
    values.add(new FieldChange("mandateNumber", null, Integer.toString(number)));
    values.add(new FieldChange("ownerId", null, owner.toString()));
    values.add(new FieldChange("status", null, MandateStatus.ACTIVE.name()));
    MandateChanges.values(stored, null)
        .forEach((field, value) -> values.add(new FieldChange(field, null, value)));
    changeLog.record(
        new ChangeRecord(
            ChangeActor.user(owner),
            SUBJECT_TYPE,
            id,
            ChangeAction.IMPORTED,
            values,
            key,
            Map.of(),
            now));
  }

  /**
   * Creates a new mandate ID.
   *
   * @return 128 random bits in Base64url without padding
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
