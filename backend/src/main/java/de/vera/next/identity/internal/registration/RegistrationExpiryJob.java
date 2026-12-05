package de.vera.next.identity.internal.registration;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationAttemptLimit;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.shared.UserId;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Time-driven steps of the account creation (002 FR-005, FR-017, FR-018, FR-021, FR-022; research
 * R8): at start and every hour, like the archiving of 001.
 *
 * <p>Marks expired codes, rejects accounts after 30 days without approval, purges rejected accounts
 * after one month and summarizes ended hours with a brake of the code entry. Every step is a
 * conditional change, so runs on several instances at the same time change nothing twice. The
 * validity of codes is also checked on use, so a late run does not extend them.
 */
@Component
@ConditionalOnProperty(name = "vera.registration-expiry.enabled", matchIfMissing = true)
public class RegistrationExpiryJob {

  private static final Logger LOG = LoggerFactory.getLogger(RegistrationExpiryJob.class);

  private final InvitationRepository invitations;
  private final ApprovalService approvals;
  private final AccountRepository accounts;
  private final InvitationAttemptLimit attemptLimit;
  private final SecurityEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the job.
   *
   * @param invitations the codes
   * @param approvals the decisions about accounts
   * @param accounts the accounts
   * @param attemptLimit the limit of the code entry
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // the parts of the expiry
  RegistrationExpiryJob(
      InvitationRepository invitations,
      ApprovalService approvals,
      AccountRepository accounts,
      InvitationAttemptLimit attemptLimit,
      SecurityEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.transactions = new TransactionTemplate(transactionManager);
    this.invitations = invitations;
    this.approvals = approvals;
    this.accounts = accounts;
    this.attemptLimit = attemptLimit;
    this.events = events;
    this.clock = clock;
  }

  /** Runs once the application is ready, so missed hours are caught up at once. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    run();
  }

  /** Runs every hour, a few minutes after the full hour. */
  @Scheduled(cron = "0 7 * * * *", zone = "Europe/Berlin")
  void hourly() {
    run();
  }

  /**
   * Runs all steps. Each step runs on its own, so a failing step does not stop the others, and no
   * failure leaves the job, which also runs at start (second code review of 2026-12-04, finding 5).
   */
  public void run() {
    Instant now = clock.instant();
    int expired = step("codesExpired", () -> expireCodes(now));
    int resetCodes = step("resetCodesExpired", () -> expireResetCodes(now));
    int resets = step("resetsEnded", () -> accounts.clearExpiredResets(now));
    int rejected = step("accountsRejected", approvals::rejectOverdue);
    int purged = step("accountsPurged", () -> (int) accounts.purgeRejected(now));
    int summaries = step("summaries", attemptLimit::summarizeEndedWindows);
    LOG.info(
        "registration_expiry codesExpired={} resetCodesExpired={} resetsEnded={}"
            + " accountsRejected={} accountsPurged={} summaries={}",
        expired,
        resetCodes,
        resets,
        rejected,
        purged,
        summaries);
  }

  /**
   * Marks overdue codes as expired and records each.
   *
   * @param now the current time
   * @return the number of expired codes
   */
  private int expireCodes(Instant now) {
    List<UUID> expired = invitations.expireDue(now);
    for (UUID id : expired) {
      events.attempt(
          SecurityEventType.INVITATION_EXPIRED,
          null,
          List.of(id.toString()),
          Map.of(SecurityEvent.DETAIL_ACTOR, "SYSTEM"),
          null,
          null);
    }
    return expired.size();
  }

  /**
   * Marks overdue reset codes as expired, each in one transaction with its event, so a code whose
   * event cannot be recorded stays open until the next run; the account stays waiting for its reset
   * (003 research R4, FR-016).
   *
   * @param now the current time
   * @return the number of expired reset codes
   */
  private int expireResetCodes(Instant now) {
    int expired = 0;
    while (true) {
      Boolean done =
          transactions.execute(status -> {
            invitations.lockOpenResets();
            Optional<Invitation> code = invitations.expireOneReset(now);
            if (code.isEmpty()) {
              return false;
            }
            UserId account = code.get().accountId();
            events.requireInTransaction(
                SecurityEventType.RESET_CODE_EXPIRED,
                null,
                account == null
                    ? List.of(code.get().id().toString())
                    : List.of(account.value().toString(), code.get().id().toString()),
                Map.of(SecurityEvent.DETAIL_ACTOR, "SYSTEM"),
                null,
                null);
            return true;
          });
      if (!Boolean.TRUE.equals(done)) {
        return expired;
      }
      expired++;
    }
  }

  /**
   * Runs one step and logs its failure.
   *
   * @param name the name of the step in the log
   * @param step the step; returns the number of handled records
   * @return the number, or -1 if the step failed
   */
  private static int step(String name, IntSupplier step) {
    try {
      return step.getAsInt();
    } catch (RuntimeException failure) {
      LOG.error(
          "registration_expiry_step_failed step={} cause={}",
          name,
          failure.getClass().getSimpleName());
      return -1;
    }
  }
}
