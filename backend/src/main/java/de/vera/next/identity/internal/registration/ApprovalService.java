package de.vera.next.identity.internal.registration;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.SessionTermination;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.IdentityProblems;
import de.vera.next.identity.internal.Reauthentication;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.CurrentUser;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Decision of administrators about pending accounts (002 US3; FR-015 to FR-020; research R8).
 *
 * <p>Security assumptions: the filter chain lets only approved administrators with both factors
 * call these operations (research R7). Approving creates access and needs a renewed login of at
 * most 5 minutes (FR-016); rejecting does not. Both are conditional changes from {@code
 * PENDING_APPROVAL}, so the first decision wins and a second one is refused (Edge Cases). The
 * answers contain no access data (FR-020).
 */
@Service
public class ApprovalService {

  /** Time after the account creation until the automatic rejection (FR-018). */
  static final Duration DECISION_PERIOD = Duration.ofDays(30);

  /** Time after a rejection until only the blocked user name remains (FR-017). */
  static final Duration PURGE_AFTER = Duration.ofDays(31);

  /** Attempts of a decision that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  /** Logger for failures of the automatic rejection. */
  private static final Logger LOG = LoggerFactory.getLogger(ApprovalService.class);

  private final AccountRepository accounts;
  private final InvitationRepository invitations;
  private final SessionTermination sessions;
  private final SecurityEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param invitations the codes, for the note
   * @param sessions ending of sessions
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  ApprovalService(
      AccountRepository accounts,
      InvitationRepository invitations,
      SessionTermination sessions,
      SecurityEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.accounts = accounts;
    this.invitations = invitations;
    this.sessions = sessions;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Lists the pending accounts (contracts/openapi.yaml: PendingAccount).
   *
   * @return the accounts, oldest first
   */
  public List<Map<String, @Nullable Object>> listPending() {
    return accounts.listPending().stream()
        .map(entry -> {
          Map<String, @Nullable Object> body = new LinkedHashMap<>();
          body.put("id", entry.id().value().toString());
          body.put("username", entry.username());
          body.put("registeredAt", entry.registeredAt().toString());
          body.put("decisionDeadline", entry.registeredAt().plus(DECISION_PERIOD).toString());
          body.put(
              "invitationNote",
              invitations.findByAccount(entry.id()).map(Invitation::note).orElse(null));
          return body;
        })
        .toList();
  }

  /**
   * Approves a pending account after a renewed login.
   *
   * @param id the account
   * @param request the request
   * @return 204, or 403 without renewed login
   * @throws ResourceNotAccessibleException if there is no such account
   * @throws StateConflictException {@code NOT_PENDING} if it was decided already
   */
  public ResponseEntity<Map<String, Object>> approve(UUID id, HttpServletRequest request) {
    Instant now = clock.instant();
    if (!Reauthentication.valid(request, now)) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
    }
    UserId admin = CurrentUser.id();
    Account account = pending(id, admin);
    boolean approved =
        decide(() -> {
          if (!accounts.approve(account.id(), admin, now)) {
            return false;
          }
          // Recorded only for an approval that took effect; a failure rolls it back (FR-021).
          events.requireInTransaction(
              SecurityEventType.ACCOUNT_APPROVED,
              admin,
              List.of(account.id().value().toString()),
              Map.of(),
              null,
              request);
          invitations.clearNote(account.id());
          return true;
        });
    if (!approved) {
      throw new StateConflictException("NOT_PENDING");
    }
    return ResponseEntity.noContent().build();
  }

  /**
   * Rejects a pending account.
   *
   * @param id the account
   * @param request the request
   * @throws ResourceNotAccessibleException if there is no such account
   * @throws StateConflictException {@code NOT_PENDING} if it was decided already
   */
  public void reject(UUID id, HttpServletRequest request) {
    UserId admin = CurrentUser.id();
    Account account = pending(id, admin);
    reject(account, admin, request);
  }

  /**
   * Rejects every account that waited 30 days (FR-018); used by the job.
   *
   * @return the number of rejected accounts
   */
  public int rejectOverdue() {
    int rejected = 0;
    for (AccountRepository.PendingEntry entry :
        accounts.listPendingSince(clock.instant().minus(DECISION_PERIOD))) {
      Account account = accounts.findById(entry.id());
      if (account != null && account.status() == AccountStatus.PENDING_APPROVAL) {
        try {
          reject(account, null, null);
          rejected++;
        } catch (StateConflictException decidedMeanwhile) {
          // Approved or rejected by an administrator meanwhile; the first decision wins.
        } catch (RuntimeException failure) {
          // One failing account does not stop the others; the next run tries again.
          LOG.error(
              "automatic_rejection_failed account={} cause={}",
              account.id().value(),
              failure.getClass().getSimpleName());
        }
      }
    }
    return rejected;
  }

  /**
   * Runs a decision in one transaction and retries it after a write conflict with a concurrent
   * decision; the retry then finds the account decided and reports false (second code review of
   * 2026-12-04, finding 2).
   *
   * @param work the decision; returns whether it took effect
   * @return true if the decision took effect
   */
  private boolean decide(Supplier<Boolean> work) {
    for (int attempt = 1; ; attempt++) {
      try {
        return Boolean.TRUE.equals(transactions.execute(status -> work.get()));
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Records and performs a rejection, then ends the sessions of the account.
   *
   * @param account the pending account
   * @param admin the administrator, or null for the automatic rejection
   * @param request the request, or null in the job
   */
  private void reject(
      Account account, @Nullable UserId admin, @Nullable HttpServletRequest request) {
    Instant now = clock.instant();
    boolean rejected =
        decide(() -> {
          if (!accounts.reject(account.id(), admin, now, now.plus(PURGE_AFTER))) {
            return false;
          }
          // Recorded only for a rejection that took effect; a failure rolls it back (FR-021).
          events.requireInTransaction(
              SecurityEventType.ACCOUNT_REJECTED,
              admin,
              List.of(account.id().value().toString()),
              admin == null ? Map.of(SecurityEvent.DETAIL_ACTOR, "SYSTEM") : Map.of(),
              null,
              request);
          invitations.clearNote(account.id());
          return true;
        });
    if (!rejected) {
      throw new StateConflictException("NOT_PENDING");
    }
    sessions.terminateFor(account.username());
  }

  /**
   * Finds an account that can be decided.
   *
   * @param id the account
   * @param admin the deciding administrator
   * @return the pending account
   * @throws ResourceNotAccessibleException if there is no such account
   * @throws StateConflictException {@code NOT_PENDING} if it is not pending or is the own account
   */
  private Account pending(UUID id, UserId admin) {
    Account account = accounts.findById(UserId.of(id));
    if (account == null || account.status() == AccountStatus.REGISTERING) {
      throw new ResourceNotAccessibleException();
    }
    if (account.status() != AccountStatus.PENDING_APPROVAL || account.id().equals(admin)) {
      throw new StateConflictException("NOT_PENDING");
    }
    return account;
  }
}
