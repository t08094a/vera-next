package de.vera.next.trustedperson.internal;

import com.mongodb.MongoException;
import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.RecentReauthentication;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UsageKind;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.shared.UserId;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import de.vera.next.trustedperson.TrustedPersonDetailsCompleted;
import de.vera.next.trustedperson.internal.TrustedPersonDetails.BankAccount;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore.Stored;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The own details of a trusted person (023 FR-001 to FR-011): read, change and history, always of
 * the logged in account, never of another one.
 *
 * <p>A change is checked, compared with the stored details and written in one transaction together
 * with its entry in the change log; a change of the bank account needs a renewed login and writes a
 * security event without IBAN and account holder (FR-006). Every storage counts towards the usage
 * limit of 60 per hour before it is processed (FR-010). Details that cannot be decrypted are never
 * shown and are recorded (FR-011).
 */
@Service
public class TrustedPersonDetailsService {

  /** Subject type of the change log entries. */
  static final String SUBJECT_TYPE = "TRUSTED_PERSON";

  /** Conflict code of stale versions (FR-010). */
  static final String STALE_VERSION = "STALE_VERSION";

  /** Conflict code of details that cannot be decrypted (FR-011). */
  static final String DETAILS_UNREADABLE = "DETAILS_UNREADABLE";

  /** Entries of the history per page (contracts/api.md). */
  static final int PAGE_SIZE = 100;

  /** Reason of a refusal without renewed login, as in the other modules. */
  private static final String REAUTHENTICATION_REQUIRED = "REAUTHENTICATION_REQUIRED";

  /** Attempts of a transaction that MongoDB labelled as transient. */
  private static final int MAX_ATTEMPTS = 3;

  /** Visible characters at the end of a shortened IBAN (FR-009). */
  private static final int IBAN_TAIL = 4;

  /** Length of the country code of an IBAN. */
  private static final int COUNTRY = 2;

  private final TrustedPersonDetailsStore store;
  private final CurrentTrustedPerson current;
  private final ChangeLog changeLog;
  private final ChangeLogExport changeLogExport;
  private final SecurityEventLog events;
  private final RecentReauthentication reauthentication;
  private final UsageLimiter limiter;
  private final ApplicationEventPublisher publisher;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param store the stored details
   * @param current the logged in trusted person
   * @param changeLog the change log
   * @param changeLogExport reading of the change log
   * @param events the security events
   * @param reauthentication whether both factors were confirmed again recently
   * @param limiter the usage limit
   * @param publisher publishes the completion
   * @param transactionManager the MongoDB transaction manager
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // one collaborator per concern of a change
  TrustedPersonDetailsService(
      TrustedPersonDetailsStore store,
      CurrentTrustedPerson current,
      ChangeLog changeLog,
      ChangeLogExport changeLogExport,
      SecurityEventLog events,
      RecentReauthentication reauthentication,
      UsageLimiter limiter,
      ApplicationEventPublisher publisher,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.store = store;
    this.current = current;
    this.changeLog = changeLog;
    this.changeLogExport = changeLogExport;
    this.events = events;
    this.reauthentication = reauthentication;
    this.limiter = limiter;
    this.publisher = publisher;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Returns the own details.
   *
   * @return the details with version; empty with version 0 if none are stored
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws StateConflictException {@code DETAILS_UNREADABLE} if they cannot be decrypted
   */
  public DetailsView details() {
    UserId account = current.account();
    Optional<Stored> stored = store.find(account);
    if (stored.isEmpty()) {
      return DetailsView.empty();
    }
    return DetailsView.of(readable(account, stored.get()), stored.get());
  }

  /**
   * Changes the own details.
   *
   * @param input the unchecked details with the version read before
   * @param request the request, for the renewed login
   * @return the stored details
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws de.vera.next.shared.UsageLimitExceededException after 60 storages in the hour
   * @throws ValidationFailedException with the field errors
   * @throws StateConflictException {@code STALE_VERSION} or {@code DETAILS_UNREADABLE}
   * @throws ReauthenticationRequiredException if the bank account changes without renewed login
   */
  public DetailsView change(DetailsInput input, HttpServletRequest request) {
    UserId account = current.account();
    Long version = input.version();
    if (version == null || version < 0) {
      throw new ValidationFailedException(List.of(new FieldError("version", "REQUIRED")));
    }
    limiter.consume(account, UsageKind.TRUSTED_PERSON_DETAILS_SAVE);
    TrustedPersonDetails details = TrustedPersonDetailsValidation.validate(input);
    Optional<Stored> stored = store.find(account);
    if (stored.map(Stored::version).orElse(0L) != version.longValue()) {
      throw new StateConflictException(STALE_VERSION);
    }
    TrustedPersonDetails before = stored.map(found -> readable(account, found)).orElse(null);
    String bankAction = bankAction(before, details);
    if (bankAction != null && !reauthentication.bothFactorsWithin5Minutes(request)) {
      events.record(
          event(
              SecurityEventType.ACCESS_DENIED,
              account,
              Map.of(SecurityEvent.DETAIL_REASON, REAUTHENTICATION_REQUIRED)));
      throw new ReauthenticationRequiredException();
    }
    List<FieldChange> changes = changes(before, details);
    if (changes.isEmpty()) {
      return DetailsView.of(details, stored.orElseThrow());
    }
    Instant now = clock.instant();
    WrappedDataKey key = stored.map(Stored::dataKey).orElseGet(store::newDataKey);
    inTransaction(() -> {
      if (stored.isEmpty()) {
        insert(account, details, key, now);
      } else if (!store.update(stored.get(), details, now)) {
        throw new StateConflictException(STALE_VERSION);
      }
      changeLog.record(
          new ChangeRecord(
              ChangeActor.user(account),
              SUBJECT_TYPE,
              TrustedPersonDetailsStore.id(account),
              stored.isEmpty() ? ChangeAction.CREATED : ChangeAction.UPDATED,
              changes,
              key,
              Map.of(),
              now));
      if (bankAction != null) {
        events.recordInTransaction(
            event(
                SecurityEventType.TRUSTED_PERSON_BANK_ACCOUNT_CHANGED,
                account,
                Map.of(SecurityEvent.DETAIL_ACTION, bankAction)));
      }
    });
    if (stored.isEmpty() || !stored.get().complete()) {
      publisher.publishEvent(new TrustedPersonDetailsCompleted(account));
    }
    Stored written =
        store.find(account).orElseThrow(() -> new IllegalStateException("details missing"));
    return DetailsView.of(details, written);
  }

  /**
   * Returns one page of the history of the own details, newest first (FR-009, FR-011).
   *
   * @param before only entries strictly before this time, or {@code null} for the newest
   * @return the page
   * @throws org.springframework.security.access.AccessDeniedException if not a trusted person
   * @throws StateConflictException {@code DETAILS_UNREADABLE} if the values cannot be decrypted
   */
  public HistoryPage history(@Nullable Instant before) {
    UserId account = current.account();
    Optional<Stored> stored = store.find(account);
    if (stored.isEmpty()) {
      return new HistoryPage(List.of(), false);
    }
    List<ChangeLogEntryValues> entries =
        guarded(
            account,
            key ->
                changeLogExport.newest(
                    TrustedPersonDetailsStore.id(account), key, before, PAGE_SIZE + 1),
            stored.get().dataKey());
    return new HistoryPage(entries.stream().limit(PAGE_SIZE).toList(), entries.size() > PAGE_SIZE);
  }

  /**
   * Inserts the first details; a concurrent first storage is a stale version.
   *
   * @param account the account
   * @param details the details
   * @param key the new data key
   * @param now the time
   */
  private void insert(
      UserId account, TrustedPersonDetails details, WrappedDataKey key, Instant now) {
    try {
      store.insert(account, details, key, now);
    } catch (DuplicateKeyException concurrent) {
      throw new StateConflictException(STALE_VERSION);
    }
  }

  /**
   * Decrypts stored details; a failure is recorded and answered without contents (FR-011).
   *
   * @param account the account
   * @param stored the stored document
   * @return the details
   */
  private TrustedPersonDetails readable(UserId account, Stored stored) {
    return guarded(account, key -> store.decrypt(stored), stored.dataKey());
  }

  /**
   * Runs a decryption; a failure is recorded as security event and answered with {@code
   * DETAILS_UNREADABLE}.
   *
   * @param <T> the result
   * @param account the account
   * @param step the decryption
   * @param key the data key
   * @return the result
   */
  private <T> T guarded(UserId account, Function<WrappedDataKey, T> step, WrappedDataKey key) {
    try {
      return step.apply(key);
    } catch (RuntimeException unreadable) {
      UnreadableDetails.record(events, clock, account);
      throw new StateConflictException(DETAILS_UNREADABLE);
    }
  }

  /**
   * The action of a change of the bank account, if any.
   *
   * @param before the stored details, or {@code null}
   * @param after the new details
   * @return {@code ADDED}, {@code CHANGED}, {@code REMOVED} or {@code null}
   */
  static @Nullable String bankAction(
      @Nullable TrustedPersonDetails before, TrustedPersonDetails after) {
    BankAccount old = before == null ? null : before.bankAccount();
    BankAccount now = after.bankAccount();
    if (Objects.equals(old, now)) {
      return null;
    }
    if (old == null) {
      return "ADDED";
    }
    return now == null ? "REMOVED" : "CHANGED";
  }

  /**
   * The changed fields with old and new values; the IBAN shortened (FR-009).
   *
   * @param before the stored details, or {@code null}
   * @param after the new details
   * @return the changes; empty if nothing changed
   */
  static List<FieldChange> changes(
      @Nullable TrustedPersonDetails before, TrustedPersonDetails after) {
    List<FieldChange> changes = new ArrayList<>();
    add(changes, "name", before == null ? null : before.name(), after.name());
    add(changes, "phone", before == null ? null : before.phone(), after.phone());
    add(changes, "mobile", before == null ? null : before.mobile(), after.mobile());
    add(changes, "email", before == null ? null : before.email(), after.email());
    add(changes, "address", address(before), address(after));
    BankAccount oldBank = before == null ? null : before.bankAccount();
    BankAccount newBank = after.bankAccount();
    add(
        changes,
        "bankAccount.accountHolder",
        oldBank == null ? null : oldBank.accountHolder(),
        newBank == null ? null : newBank.accountHolder());
    if (!Objects.equals(
        oldBank == null ? null : oldBank.iban(), newBank == null ? null : newBank.iban())) {
      changes.add(
          new FieldChange(
              "bankAccount.iban",
              oldBank == null ? null : shortened(oldBank.iban()),
              newBank == null ? null : shortened(newBank.iban())));
    }
    return changes;
  }

  /**
   * Adds a change if the values differ.
   *
   * @param changes the changes
   * @param field the field
   * @param before the old value
   * @param after the new value
   */
  private static void add(
      List<FieldChange> changes, String field, @Nullable String before, @Nullable String after) {
    if (!Objects.equals(before, after)) {
      changes.add(new FieldChange(field, before, after));
    }
  }

  /**
   * The address in one line, for the change log.
   *
   * @param details the details, or {@code null}
   * @return the address, or {@code null}
   */
  private static @Nullable String address(@Nullable TrustedPersonDetails details) {
    return details == null || details.address() == null ? null : details.address().oneLine();
  }

  /**
   * An IBAN shortened to country code and the last four characters (FR-009).
   *
   * @param iban the IBAN
   * @return for example {@code DE…2051}
   */
  static String shortened(String iban) {
    return iban.substring(0, COUNTRY) + "…" + iban.substring(iban.length() - IBAN_TAIL);
  }

  /**
   * Builds a security event of the trusted person.
   *
   * @param type the type
   * @param account the account
   * @param details the details of the event
   * @return the event
   */
  private SecurityEvent event(SecurityEventType type, UserId account, Map<String, String> details) {
    return new SecurityEvent(
        clock.instant(),
        type,
        account,
        UnreadableDetails.sourceAddress(),
        CorrelationIds.current(),
        List.of(),
        null,
        details,
        null);
  }

  /**
   * Runs a step in a transaction and repeats it if MongoDB labels the failure as transient.
   *
   * @param step the step
   */
  private void inTransaction(Runnable step) {
    for (int attempt = 1; ; attempt++) {
      try {
        transactions.executeWithoutResult(status -> step.run());
        return;
      } catch (DataAccessException | TransactionException failure) {
        if (attempt >= MAX_ATTEMPTS || !retryable(failure)) {
          throw failure;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Tells whether MongoDB labelled a failure as transient.
   *
   * @param failure the failure
   * @return {@code true} if the transaction may be repeated
   */
  private static boolean retryable(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The own details as answered (contracts/api.md: TrustedPersonDetails).
   *
   * @param details the details, or {@code null} if none are stored
   * @param complete whether name and phone are stored
   * @param version the version
   * @param updatedAt the time of the last change, or {@code null}
   */
  public record DetailsView(
      @Nullable TrustedPersonDetails details,
      boolean complete,
      long version,
      @Nullable Instant updatedAt) {

    /**
     * The answer without stored details.
     *
     * @return empty details with version 0
     */
    static DetailsView empty() {
      return new DetailsView(null, false, 0, null);
    }

    /**
     * The answer with stored details.
     *
     * @param details the decrypted details
     * @param stored the stored document
     * @return the answer
     */
    static DetailsView of(TrustedPersonDetails details, Stored stored) {
      return new DetailsView(details, stored.complete(), stored.version(), stored.updatedAt());
    }
  }

  /**
   * One page of the history.
   *
   * @param entries the entries, newest first
   * @param more whether older entries exist
   */
  public record HistoryPage(List<ChangeLogEntryValues> entries, boolean more) {}
}
