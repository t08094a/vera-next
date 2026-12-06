package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Creates and revokes reset codes, for administrators and the operator (003 FR-010, FR-011, FR-014,
 * FR-016, research R3, R4, R7).
 *
 * <p>Each change runs in one transaction that first increases the counter documents {@code admins}
 * and {@code open_resets}, so concurrent resets, locks and role changes conflict instead of leaving
 * no capable administrator or more than 20 open reset codes. Inside it the actor is checked again,
 * then the target; the event is written in the same transaction, so without it nothing changes.
 * After a created code the sessions of the account end and its known devices are forgotten.
 */
@Component
public class AccountResets {

  /** Validity of a reset code (Klärung 2). */
  public static final Duration VALIDITY = Duration.ofHours(24);

  /** Largest number of open reset codes of the instance (FR-010). */
  public static final int MAX_OPEN = 20;

  /** Attempts of a transaction that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  private final TransactionTemplate transactions;
  private final AccountRepository accounts;
  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final RoleChanges roles;
  private final SecurityEvents events;
  private final SessionDirectory sessions;
  private final KnownDevices devices;
  private final Clock clock;

  /** Outcome of {@link #create}; nothing is changed unless {@link #CREATED}. */
  public enum CreateOutcome {
    /** The code was created and the account waits for its reset. */
    CREATED,
    /** No such account, or not approved. */
    NOT_FOUND,
    /** The acting administrator is no longer capable. */
    ACTOR_NOT_ACTIVE,
    /** No capable administrator would remain. */
    LAST_ADMINISTRATOR,
    /** 20 reset codes are open. */
    TOO_MANY_OPEN
  }

  /** Outcome of {@link #revoke}; nothing is changed unless {@link #REVOKED}. */
  public enum RevokeOutcome {
    /** The code was revoked and the account uses its old factors again. */
    REVOKED,
    /** No such account, or not approved. */
    NOT_FOUND,
    /** The account does not wait for a reset. */
    NOT_RESET_PENDING,
    /** The acting administrator is no longer capable. */
    ACTOR_NOT_ACTIVE
  }

  /**
   * Result of {@link #create}.
   *
   * @param outcome the outcome
   * @param code the value of the new code, only for {@link CreateOutcome#CREATED}; never logged
   * @param expiresAt end of its validity, only for {@link CreateOutcome#CREATED}
   */
  public record Created(CreateOutcome outcome, @Nullable String code, @Nullable Instant expiresAt) {

    /**
     * Returns the result without the value of the code.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "Created[outcome=" + outcome + ", expiresAt=" + expiresAt + "]";
    }
  }

  /**
   * Creates the component.
   *
   * @param transactionManager transactions of MongoDB
   * @param accounts the accounts
   * @param invitations the codes
   * @param codes generation and hashing of codes
   * @param roles the counter of administrators
   * @param events security events
   * @param sessions the sessions of accounts
   * @param devices the known devices
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // collaborators of one transaction
  AccountResets(
      PlatformTransactionManager transactionManager,
      AccountRepository accounts,
      InvitationRepository invitations,
      InvitationCodes codes,
      RoleChanges roles,
      SecurityEvents events,
      SessionDirectory sessions,
      KnownDevices devices,
      Clock clock) {
    this.transactions = new TransactionTemplate(transactionManager);
    this.accounts = accounts;
    this.invitations = invitations;
    this.codes = codes;
    this.roles = roles;
    this.events = events;
    this.sessions = sessions;
    this.devices = devices;
    this.clock = clock;
  }

  /**
   * Creates a reset code for an account; an open code of the account is replaced (FR-010, FR-011).
   * A locked account may be reset too (edge case "Verdacht betrifft die Faktoren").
   *
   * @param target the account
   * @param actor the acting administrator, or null for the operator, who may also reset the last
   *     capable administrator (FR-014)
   * @param request the request, or null in the maintenance tool
   * @return the result with the value of the code
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the creation cannot be
   *     recorded; then nothing is changed
   */
  public Created create(
      UserId target, @Nullable UserId actor, @Nullable HttpServletRequest request) {
    String value = codes.generate();
    byte[] hash = codes.hash(InvitationCodes.withoutSeparators(value));
    Instant now = clock.instant();
    Invitation code =
        Invitation.openReset(UUID.randomUUID(), target, actor, now, now.plus(VALIDITY));
    CreateOutcome outcome = retrying(() -> createOnce(code, hash, target, actor, request));
    if (outcome != CreateOutcome.CREATED) {
      return new Created(outcome, null, null);
    }
    endSessions(target);
    return new Created(outcome, value, code.expiresAt());
  }

  /**
   * Revokes the open or expired reset code of an account; it uses its old factors again (FR-010).
   *
   * @param target the account
   * @param actor the acting administrator, or null for the operator
   * @param request the request, or null in the maintenance tool
   * @return the outcome
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the revocation cannot be
   *     recorded; then nothing is changed
   */
  public RevokeOutcome revoke(
      UserId target, @Nullable UserId actor, @Nullable HttpServletRequest request) {
    return retrying(() -> revokeOnce(target, actor, request));
  }

  /**
   * One attempt of {@link #create}.
   *
   * @param code the new code
   * @param hash the keyed hash of its value
   * @param target the account
   * @param actor the administrator, or null for the operator
   * @param request the request, or null
   * @return the outcome
   */
  private CreateOutcome createOnce(
      Invitation code,
      byte[] hash,
      UserId target,
      @Nullable UserId actor,
      @Nullable HttpServletRequest request) {
    CreateOutcome outcome =
        transactions.execute(status -> {
          roles.lockAdministrators();
          invitations.lockOpenResets();
          if (!actorCapable(actor)) {
            return CreateOutcome.ACTOR_NOT_ACTIVE;
          }
          Account account = accounts.findById(target);
          if (account == null || !approved(account)) {
            return CreateOutcome.NOT_FOUND;
          }
          if (actor != null
              && account.capableAdministrator()
              && roles.activeAdministrators() <= 1) {
            return CreateOutcome.LAST_ADMINISTRATOR;
          }
          Instant now = code.createdAt();
          Optional<Invitation> replaced = invitations.replaceOpenReset(target, now);
          if (invitations.countOpenResets(now) >= MAX_OPEN) {
            status.setRollbackOnly();
            return CreateOutcome.TOO_MANY_OPEN;
          }
          invitations.insertReset(code, hash);
          accounts.startReset(target);
          List<String> subjects = new ArrayList<>();
          subjects.add(target.value().toString());
          subjects.add(code.id().toString());
          replaced.ifPresent(old -> subjects.add(old.id().toString()));
          events.requireInTransaction(
              SecurityEventType.RESET_CODE_CREATED,
              actor,
              subjects,
              operatorDetails(actor),
              null,
              request);
          return CreateOutcome.CREATED;
        });
    return outcome == null ? CreateOutcome.NOT_FOUND : outcome;
  }

  /**
   * One attempt of {@link #revoke}.
   *
   * @param target the account
   * @param actor the administrator, or null for the operator
   * @param request the request, or null
   * @return the outcome
   */
  private RevokeOutcome revokeOnce(
      UserId target, @Nullable UserId actor, @Nullable HttpServletRequest request) {
    RevokeOutcome outcome =
        transactions.execute(status -> {
          roles.lockAdministrators();
          invitations.lockOpenResets();
          if (!actorCapable(actor)) {
            return RevokeOutcome.ACTOR_NOT_ACTIVE;
          }
          Account account = accounts.findById(target);
          if (account == null || !approved(account)) {
            return RevokeOutcome.NOT_FOUND;
          }
          if (account.status() != AccountStatus.RESET_PENDING) {
            return RevokeOutcome.NOT_RESET_PENDING;
          }
          Instant now = clock.instant();
          Optional<Invitation> code = invitations.revokeCurrentReset(target, actor, now);
          accounts.revokeReset(target);
          List<String> subjects = new ArrayList<>();
          subjects.add(target.value().toString());
          code.ifPresent(found -> subjects.add(found.id().toString()));
          events.requireInTransaction(
              SecurityEventType.RESET_CODE_REVOKED,
              actor,
              subjects,
              operatorDetails(actor),
              null,
              request);
          return RevokeOutcome.REVOKED;
        });
    return outcome == null ? RevokeOutcome.NOT_FOUND : outcome;
  }

  /**
   * Ends the sessions of an account and forgets its known devices.
   *
   * @param target the account
   */
  private void endSessions(UserId target) {
    Account account = accounts.findById(target);
    if (account != null) {
      sessions.endOthers(account.username(), null);
    }
    devices.forgetAllOf(target);
  }

  /**
   * Checks the acting administrator inside the transaction.
   *
   * @param actor the administrator, or null for the operator
   * @return true for the operator or a capable administrator
   */
  private boolean actorCapable(@Nullable UserId actor) {
    if (actor == null) {
      return true;
    }
    Account acting = accounts.findById(actor);
    return acting != null && acting.capableAdministrator();
  }

  /**
   * Tells whether an account is approved: {@code ACTIVE} or {@code RESET_PENDING}.
   *
   * @param account the account
   * @return true if approved
   */
  private static boolean approved(Account account) {
    return account.status() == AccountStatus.ACTIVE
        || account.status() == AccountStatus.RESET_PENDING;
  }

  /**
   * Details of an event: the operator is named as actor.
   *
   * @param actor the administrator, or null for the operator
   * @return the details
   */
  private static Map<String, String> operatorDetails(@Nullable UserId actor) {
    return actor == null ? Map.of(SecurityEvent.DETAIL_ACTOR, AccountLock.OPERATOR) : Map.of();
  }

  /**
   * Runs an attempt and repeats it after a write conflict with a concurrent transaction.
   *
   * @param attempt the attempt
   * @param <T> the outcome
   * @return the outcome
   */
  private static <T> T retrying(Supplier<T> attempt) {
    for (int tried = 1; ; tried++) {
      try {
        return attempt.get();
      } catch (DataAccessException conflict) {
        if (tried >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(tried);
      }
    }
  }
}
