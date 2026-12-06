package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Locks accounts, for administrators and the operator (003 FR-005, FR-006, FR-008, FR-014, FR-016,
 * research R2, R7, R13).
 *
 * <p>The lock runs in one transaction that first increases the counter document {@code admins}, so
 * concurrent locks and role changes conflict instead of leaving no capable administrator. Inside it
 * the actor is checked again, then the target, then the lock and its event are written; without the
 * event nothing is locked. Afterwards the sessions of the account end and its known devices are
 * forgotten. Factors, roles and mandates stay unchanged.
 */
@Component
public class AccountLocking {

  /** Attempts of a transaction that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  private final MongoTemplate mongo;
  private final TransactionTemplate transactions;
  private final AccountRepository accounts;
  private final RoleChanges roles;
  private final SecurityEvents events;
  private final SessionDirectory sessions;
  private final KnownDevices devices;
  private final Clock clock;

  /** Outcome of a lock; nothing is changed unless {@link #LOCKED}. */
  public enum Outcome {
    /** The account was locked. */
    LOCKED,
    /** No such account, or not approved. */
    NOT_FOUND,
    /** The account was already locked. */
    ALREADY_LOCKED,
    /** The acting administrator is no longer capable, for example locked at the same time. */
    ACTOR_NOT_ACTIVE,
    /** No capable administrator would remain. */
    LAST_ADMINISTRATOR
  }

  /** Outcome of an unlock; nothing is changed unless {@link #UNLOCKED}. */
  public enum UnlockOutcome {
    /** The lock ended; the account is in its state before the lock again. */
    UNLOCKED,
    /** No such account, or not approved. */
    NOT_FOUND,
    /** The account is not locked. */
    NOT_LOCKED,
    /** The acting administrator is no longer capable. */
    ACTOR_NOT_ACTIVE
  }

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param transactionManager transactions of MongoDB
   * @param accounts the accounts
   * @param roles the counter of administrators
   * @param events security events
   * @param sessions the sessions of accounts
   * @param devices the known devices
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // collaborators of one transaction
  AccountLocking(
      MongoTemplate mongo,
      PlatformTransactionManager transactionManager,
      AccountRepository accounts,
      RoleChanges roles,
      SecurityEvents events,
      SessionDirectory sessions,
      KnownDevices devices,
      Clock clock) {
    this.mongo = mongo;
    this.transactions = new TransactionTemplate(transactionManager);
    this.accounts = accounts;
    this.roles = roles;
    this.events = events;
    this.sessions = sessions;
    this.devices = devices;
    this.clock = clock;
  }

  /**
   * Locks an account.
   *
   * @param target the account to lock
   * @param note the validated note for administrators
   * @param actor the acting administrator, or null for the operator
   * @param confirmLastAdministrator whether the operator confirmed locking the last capable
   *     administrator (FR-014); ignored for administrators
   * @param request the request, or null in the maintenance tool
   * @return the outcome
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the lock cannot be recorded;
   *     then nothing is locked
   */
  public Outcome lock(
      UserId target,
      String note,
      @Nullable UserId actor,
      boolean confirmLastAdministrator,
      @Nullable HttpServletRequest request) {
    Outcome outcome = null;
    for (int attempt = 1; outcome == null; attempt++) {
      try {
        outcome = lockOnce(target, note, actor, confirmLastAdministrator, request);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
    if (outcome == Outcome.LOCKED) {
      Account locked = accounts.findById(target);
      if (locked != null) {
        sessions.endOthers(locked.username(), null);
      }
      devices.forgetAllOf(target);
    }
    return outcome;
  }

  /**
   * Ends the lock of an account: note and actor are deleted, the lock period is kept as the last
   * one and the notice for the next complete login is set; the status before the lock stays (003
   * FR-009, FR-017, research R9). Known devices are not restored.
   *
   * @param target the account to unlock
   * @param actor the acting administrator, or null for the operator
   * @param request the request, or null in the maintenance tool
   * @return the outcome
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the unlock cannot be recorded;
   *     then nothing is changed
   */
  public UnlockOutcome unlock(
      UserId target, @Nullable UserId actor, @Nullable HttpServletRequest request) {
    for (int attempt = 1; ; attempt++) {
      try {
        return unlockOnce(target, actor, request);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * One attempt of {@link #unlock}.
   *
   * @param target the account
   * @param actor the administrator, or null for the operator
   * @param request the request, or null
   * @return the outcome
   */
  private UnlockOutcome unlockOnce(
      UserId target, @Nullable UserId actor, @Nullable HttpServletRequest request) {
    UnlockOutcome outcome =
        transactions.execute(status -> {
          roles.lockAdministrators();
          if (actor != null) {
            Account acting = accounts.findById(actor);
            if (acting == null || !acting.capableAdministrator()) {
              return UnlockOutcome.ACTOR_NOT_ACTIVE;
            }
          }
          Account account = accounts.findById(target);
          if (account == null
              || (account.status() != AccountStatus.ACTIVE
                  && account.status() != AccountStatus.RESET_PENDING)) {
            return UnlockOutcome.NOT_FOUND;
          }
          AccountLock lock = account.lock();
          if (lock == null) {
            return UnlockOutcome.NOT_LOCKED;
          }
          Instant now = clock.instant();
          boolean changed =
              mongo
                      .updateFirst(
                          Query.query(where("_id").is(target.value()).and("lock").exists(true)),
                          new Update()
                              .unset("lock")
                              .set(
                                  "lastLock",
                                  new Document("lockedAt", Date.from(lock.lockedAt()))
                                      .append("unlockedAt", Date.from(now)))
                              .set("unlockNoticePending", true),
                          AccountRepository.COLLECTION)
                      .getModifiedCount()
                  == 1;
          if (!changed) {
            return UnlockOutcome.NOT_LOCKED;
          }
          events.requireInTransaction(
              SecurityEventType.ACCOUNT_UNLOCKED,
              actor,
              List.of(target.value().toString()),
              actor == null ? Map.of(SecurityEvent.DETAIL_ACTOR, AccountLock.OPERATOR) : Map.of(),
              null,
              request);
          return UnlockOutcome.UNLOCKED;
        });
    return outcome == null ? UnlockOutcome.NOT_FOUND : outcome;
  }

  /**
   * One attempt of {@link #lock}.
   *
   * @param target the account to lock
   * @param note the note
   * @param actor the administrator, or null for the operator
   * @param confirmLastAdministrator confirmation of the operator
   * @param request the request, or null
   * @return the outcome
   */
  private Outcome lockOnce(
      UserId target,
      String note,
      @Nullable UserId actor,
      boolean confirmLastAdministrator,
      @Nullable HttpServletRequest request) {
    Outcome outcome =
        transactions.execute(status -> {
          roles.lockAdministrators();
          if (actor != null) {
            Account acting = accounts.findById(actor);
            if (acting == null || !acting.capableAdministrator()) {
              return Outcome.ACTOR_NOT_ACTIVE;
            }
          }
          Account account = accounts.findById(target);
          if (account == null
              || (account.status() != AccountStatus.ACTIVE
                  && account.status() != AccountStatus.RESET_PENDING)) {
            return Outcome.NOT_FOUND;
          }
          if (account.locked()) {
            return Outcome.ALREADY_LOCKED;
          }
          boolean confirmed = actor == null && confirmLastAdministrator;
          if (account.capableAdministrator() && roles.activeAdministrators() <= 1 && !confirmed) {
            return Outcome.LAST_ADMINISTRATOR;
          }
          Instant now = clock.instant();
          String lockedBy = actor == null ? AccountLock.OPERATOR : actor.value().toString();
          boolean changed =
              mongo
                      .updateFirst(
                          Query.query(where("_id").is(target.value()).and("lock").exists(false)),
                          new Update()
                              .set(
                                  "lock",
                                  new Document("lockedAt", Date.from(now))
                                      .append("lockedBy", lockedBy)
                                      .append("note", note)),
                          AccountRepository.COLLECTION)
                      .getModifiedCount()
                  == 1;
          if (!changed) {
            return Outcome.ALREADY_LOCKED;
          }
          // A running reset ends with its provisional data (003 FR-013).
          accounts.clearReset(target);
          // Without the event no lock (FR-016); the note is never part of it.
          events.requireInTransaction(
              SecurityEventType.ACCOUNT_LOCKED,
              actor,
              List.of(target.value().toString()),
              actor == null ? Map.of(SecurityEvent.DETAIL_ACTOR, AccountLock.OPERATOR) : Map.of(),
              null,
              request);
          return Outcome.LOCKED;
        });
    return outcome == null ? Outcome.NOT_FOUND : outcome;
  }
}
