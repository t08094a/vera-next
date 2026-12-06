package de.vera.next.identity.internal.reset;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.Account;
import de.vera.next.identity.internal.AccountPrincipal;
import de.vera.next.identity.internal.AccountRepository;
import de.vera.next.identity.internal.AccountStatus;
import de.vera.next.identity.internal.AuthFlow;
import de.vera.next.identity.internal.CompromisedPasswordCheck;
import de.vera.next.identity.internal.IdentityProblems;
import de.vera.next.identity.internal.LoginService;
import de.vera.next.identity.internal.LoginThrottle;
import de.vera.next.identity.internal.PasswordCheckUnavailableException;
import de.vera.next.identity.internal.PasswordHashing;
import de.vera.next.identity.internal.PasswordPolicy;
import de.vera.next.identity.internal.RecoveryCodes;
import de.vera.next.identity.internal.ResetCompletion;
import de.vera.next.identity.internal.ResetSession;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationAttemptLimit;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.identity.internal.invitation.InvitationThrottle;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reset of the own access with user name and reset code (003 US2, FR-012, FR-013, research R5, R6).
 *
 * <p>Redeeming runs like the code entry of the account creation: first the brake of the instance,
 * then the waiting time of the browser, then the check; wrong entries count for both. The check
 * always computes the keyed hash and always looks for the account, so the time of the answer does
 * not tell whether the user name exists. The new password, passkey and recovery codes stay
 * provisional until the completion replaces the old factors in one transaction.
 */
@Service
public class ResetService implements ResetCompletion {

  /** Time for the whole reset after redeeming (FR-013). */
  static final Duration DEADLINE = Duration.ofMinutes(60);

  /** Inactivity that ends a running reset (002 FR-012, data-model.md: accounts.reset). */
  public static final Duration INACTIVITY = Duration.ofMinutes(15);

  /** Retention of events without account (FR-017). */
  static final Duration UNASSIGNED_RETENTION = Duration.ofDays(31);

  /** Longest raw user name (data-model.md: Validierungsregeln). */
  static final int MAX_USERNAME = 64;

  /** Longest raw code (data-model.md: Validierungsregeln). */
  static final int MAX_CODE = 32;

  /** Normalized code hashed for an entry of the wrong shape, so every entry costs the same. */
  private static final String SHAPE_PLACEHOLDER = "AAAAAAAAAAAA";

  /** Attempts of a transaction that conflicts with a concurrent one. */
  private static final int MAX_ATTEMPTS = 5;

  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final InvitationThrottle throttle;
  private final InvitationAttemptLimit attemptLimit;
  private final AccountRepository accounts;
  private final PasswordPolicy policy;
  private final CompromisedPasswordCheck compromised;
  private final PasswordHashing hashing;
  private final RecoveryCodes recoveryCodes;
  private final LoginService logins;
  private final AuthFlow flow;
  private final SecurityEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param invitations the codes
   * @param codes normalization and hashing of codes
   * @param throttle waiting time per browser of the code entry
   * @param attemptLimit brake of the instance for code entries
   * @param accounts the accounts
   * @param policy the password rules
   * @param compromised the check against known leaks
   * @param hashing password hashing
   * @param recoveryCodes recovery codes
   * @param logins the login
   * @param flow the AuthState
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // the parts of the reset
  ResetService(
      InvitationRepository invitations,
      InvitationCodes codes,
      InvitationThrottle throttle,
      InvitationAttemptLimit attemptLimit,
      AccountRepository accounts,
      PasswordPolicy policy,
      CompromisedPasswordCheck compromised,
      PasswordHashing hashing,
      RecoveryCodes recoveryCodes,
      LoginService logins,
      AuthFlow flow,
      SecurityEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.invitations = invitations;
    this.codes = codes;
    this.throttle = throttle;
    this.attemptLimit = attemptLimit;
    this.accounts = accounts;
    this.policy = policy;
    this.compromised = compromised;
    this.hashing = hashing;
    this.recoveryCodes = recoveryCodes;
    this.logins = logins;
    this.flow = flow;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Checks user name and reset code and starts the reset (US2-2, FR-012).
   *
   * @param username the entered user name
   * @param rawCode the entered code
   * @param request the request
   * @param response the response
   * @return the AuthState, {@code 400 RESET_REJECTED} or {@code 429 TOO_MANY_ATTEMPTS}
   */
  public ResponseEntity<Map<String, Object>> redeem(
      String username, String rawCode, HttpServletRequest request, HttpServletResponse response) {
    String path = throttle.path(request, response);
    if (attemptLimit.braking()) {
      attemptLimit.refusedByBrake();
      return tooManyAttempts(attemptLimit.untilWindowEnd());
    }
    LoginThrottle.Start start = throttle.tryStart(path);
    if (!start.started()) {
      attemptLimit.refusedByWait();
      events.attempt(
          SecurityEventType.RESET_CODE_THROTTLED, null, List.of(), Map.of(), expiry(), request);
      Duration rest = throttle.waitRemaining(path);
      return tooManyAttempts(rest.isZero() ? Duration.ofSeconds(1) : rest);
    }
    try {
      Optional<Redeemed> redeemed = check(username, rawCode);
      if (redeemed.isEmpty()) {
        throttle.recordFailure(path);
        attemptLimit.wrongCode();
        events.attempt(
            SecurityEventType.RESET_CODE_REJECTED, null, List.of(), Map.of(), expiry(), request);
        return IdentityProblems.answer(HttpStatus.BAD_REQUEST, "RESET_REJECTED");
      }
      // Another running reset of the account ends, so only one browser continues it.
      accounts.clearReset(redeemed.get().account().id());
      ResetSession.start(
          LoginService.rotateSession(request),
          redeemed.get().code().id(),
          redeemed.get().account().id().value(),
          clock.instant().plus(DEADLINE));
      return ResponseEntity.ok(flow.state(request));
    } finally {
      throttle.finish(start);
    }
  }

  /**
   * Sets the new password of a running reset; the old one stays until the completion (research R6).
   *
   * @param newPassword the new password
   * @param request the request
   * @param response the response
   * @return the AuthState, 422 with the reason, 503 or {@code 410 RESET_EXPIRED}
   */
  public ResponseEntity<Map<String, Object>> setPassword(
      String newPassword, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    Account account = runningAccount(request, now);
    Instant deadline = ResetSession.deadline(request);
    if (account == null || deadline == null) {
      LoginService.endSession(request);
      return expiredAnswer();
    }
    Optional<String> rejected = policy.check(newPassword, account.username());
    try {
      if (rejected.isEmpty() && compromised.isCompromised(newPassword)) {
        rejected = Optional.of("COMPROMISED");
      }
    } catch (PasswordCheckUnavailableException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_CHECK_UNAVAILABLE");
    }
    if (rejected.isPresent()) {
      events.attempt(
          SecurityEventType.INPUT_REJECTED, account.id(), List.of(), Map.of(), null, request);
      return IdentityProblems.answer(HttpStatus.UNPROCESSABLE_CONTENT, rejected.get());
    }
    String hash;
    try {
      hash = hashing.hash(newPassword);
    } catch (PasswordHashing.HashingBusyException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "TRY_AGAIN_LATER");
    }
    Instant until = now.plus(INACTIVITY);
    if (!accounts.beginResetPassword(
        account.id(), hash, until.isBefore(deadline) ? until : deadline)) {
      LoginService.endSession(request);
      return expiredAnswer();
    }
    Account updated = accounts.findById(account.id());
    if (updated == null) {
      LoginService.endSession(request);
      return expiredAnswer();
    }
    logins.beginReset(updated, request, response);
    return ResponseEntity.ok(flow.state(request));
  }

  /**
   * Aborts the reset: provisional data is removed at once, the account stays waiting for its reset
   * and the code stays valid (edge case).
   *
   * @param request the request
   */
  public void abort(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof AccountPrincipal user) {
      accounts.clearReset(user.id());
    }
    LoginService.endSession(request);
  }

  /**
   * Issues the new recovery codes of a running reset, after its new passkey.
   *
   * @param account the account waiting for its reset
   * @return the codes, or empty without a new passkey or running reset
   */
  @Override
  public Optional<List<String>> issueRecoveryCodes(Account account) {
    if (!account.resetRunning(clock.instant()) || !accounts.hasPendingPasskey(account)) {
      return Optional.empty();
    }
    RecoveryCodes.Issued issued = recoveryCodes.issue();
    if (!accounts.setResetRecoveryCodes(
        account.id(), issued.stored().salt(), issued.stored().hashes())) {
      return Optional.empty();
    }
    return Optional.of(issued.codes());
  }

  /**
   * Completes the reset when the new recovery codes are acknowledged: in one transaction the code
   * is used, the factors are replaced and the account becomes active again; then the person is
   * logged in (FR-013, research R3).
   *
   * @param account the account waiting for its reset
   * @param request the request
   * @param response the response
   * @return the AuthState, or {@code 410 RESET_EXPIRED}
   */
  @Override
  public ResponseEntity<Map<String, Object>> complete(
      Account account, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    UUID codeId = ResetSession.codeId(request);
    Optional<Invitation> code = codeId == null ? Optional.empty() : invitations.findById(codeId);
    if (code.isEmpty()
        || !belongsTo(code.get(), account)
        || !account.resetRunning(now)
        || account.reset() == null
        || !account.reset().hasRecoveryCodes()
        || !accounts.hasPendingPasskey(account)) {
      return expired(account, request);
    }
    if (!completeWithRetry(account, code.get().id(), now, request)) {
      return expired(account, request);
    }
    Account completed = accounts.findById(account.id());
    if (completed == null) {
      return expired(account, request);
    }
    ResetSession.clear(request.getSession());
    throttle.recordSuccess(throttle.path(request, response));
    logins.completeReset(completed, request, response);
    return ResponseEntity.ok(flow.state(request));
  }

  /**
   * Runs the completion transaction and repeats it after a write conflict.
   *
   * @param account the account
   * @param codeId the redeemed code
   * @param now the current time
   * @param request the request
   * @return true if the reset was completed
   */
  private boolean completeWithRetry(
      Account account, UUID codeId, Instant now, HttpServletRequest request) {
    for (int attempt = 1; ; attempt++) {
      try {
        Boolean completed =
            transactions.execute(status -> {
              invitations.lockOpenResets();
              if (!invitations.markUsed(codeId, account.id(), now)
                  || !accounts.completeReset(account.id(), now)) {
                status.setRollbackOnly();
                return false;
              }
              events.requireInTransaction(
                  SecurityEventType.RESET_COMPLETED,
                  account.id(),
                  List.of(codeId.toString()),
                  Map.of(),
                  null,
                  request);
              return true;
            });
        return Boolean.TRUE.equals(completed);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * Checks an entry. The keyed hash is always computed and the account always looked for.
   *
   * @param username the entered user name
   * @param rawCode the entered code
   * @return the code and its account, or empty for every invalid combination
   */
  private Optional<Redeemed> check(String username, String rawCode) {
    Instant now = clock.instant();
    boolean shaped = username.length() <= MAX_USERNAME && rawCode.length() <= MAX_CODE;
    Optional<String> normalized = shaped ? codes.normalize(rawCode) : Optional.empty();
    byte[] hash = codes.hash(normalized.orElse(SHAPE_PLACEHOLDER));
    Account account = accounts.findByUsername(shaped ? username : "");
    if (normalized.isEmpty() || account == null) {
      return Optional.empty();
    }
    return invitations
        .findValidReset(hash, now)
        .filter(code -> belongsTo(code, account))
        .filter(code -> account.status() == AccountStatus.RESET_PENDING && !account.locked())
        .map(code -> new Redeemed(code, account));
  }

  /**
   * Returns the account of the reset of the session if code and account still allow it: the code
   * open and not expired, the account waiting for its reset and not locked (FR-013).
   *
   * @param request the request
   * @param now the current time
   * @return the account, or null
   */
  private @Nullable Account runningAccount(HttpServletRequest request, Instant now) {
    UUID codeId = ResetSession.codeId(request);
    UUID accountId = ResetSession.accountId(request);
    if (!ResetSession.active(request, now) || codeId == null || accountId == null) {
      return null;
    }
    Account account = accounts.findById(UserId.of(accountId));
    Optional<Invitation> code = invitations.findById(codeId);
    if (account == null
        || code.isEmpty()
        || !code.get().validAt(now)
        || !belongsTo(code.get(), account)
        || account.status() != AccountStatus.RESET_PENDING
        || account.locked()) {
      return null;
    }
    return account;
  }

  /**
   * Tells whether a code is the reset code of an account.
   *
   * @param code the code
   * @param account the account
   * @return true if it resets this account
   */
  private static boolean belongsTo(Invitation code, Account account) {
    return code.kind() == InvitationKind.RESET && account.id().equals(code.accountId());
  }

  /**
   * Ends a reset that can no longer be completed: provisional data removed, session ended.
   *
   * @param account the account
   * @param request the request
   * @return {@code 410 RESET_EXPIRED}
   */
  private ResponseEntity<Map<String, Object>> expired(Account account, HttpServletRequest request) {
    accounts.clearReset(account.id());
    LoginService.endSession(request);
    return expiredAnswer();
  }

  /**
   * The answer of an ended reset.
   *
   * @return {@code 410 RESET_EXPIRED}
   */
  private static ResponseEntity<Map<String, Object>> expiredAnswer() {
    return IdentityProblems.answer(HttpStatus.GONE, "RESET_EXPIRED");
  }

  /**
   * Returns the expiry of an unassigned event of the code entry.
   *
   * @return one month from now
   */
  private Instant expiry() {
    return clock.instant().plus(UNASSIGNED_RETENTION);
  }

  /**
   * Builds the answer during a waiting time or the brake.
   *
   * @param wait the remaining wait
   * @return {@code 429 TOO_MANY_ATTEMPTS} with {@code Retry-After}
   */
  private static ResponseEntity<Map<String, Object>> tooManyAttempts(Duration wait) {
    ResponseEntity<Map<String, Object>> answer =
        IdentityProblems.answer(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_ATTEMPTS");
    return ResponseEntity.status(answer.getStatusCode())
        .headers(answer.getHeaders())
        .header(HttpHeaders.RETRY_AFTER, Long.toString(Math.max(1, wait.toSeconds())))
        .body(answer.getBody());
  }

  /**
   * A valid entry.
   *
   * @param code the reset code
   * @param account its account
   */
  private record Redeemed(Invitation code, Account account) {}
}
