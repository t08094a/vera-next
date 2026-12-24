package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Component;

/**
 * The login as seen by the HTTP endpoints: builds the answers of contracts/openapi.yaml from the
 * login, the initial setup and the recovery codes.
 */
@Component
public class AuthFlow {

  private static final Logger LOG = LoggerFactory.getLogger(AuthFlow.class);

  private final LoginSteps steps;
  private final AccountRepository accounts;
  private final LoginService logins;
  private final InitialSetupService setup;
  private final RecoveryCodes recoveryCodes;
  private final SecurityEvents events;
  private final ObjectProvider<RegistrationCompletion> registrations;
  private final ObjectProvider<ResetCompletion> resets;
  private final Clock clock;

  /**
   * Creates the flow.
   *
   * @param steps the login steps
   * @param accounts the accounts
   * @param logins the login
   * @param setup the initial setup
   * @param recoveryCodes recovery codes
   * @param events security events
   * @param registrations completion of an account creation, resolved on use (002)
   * @param resets steps of a running reset, resolved on use (003)
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // the parts of the login flow
  AuthFlow(
      LoginSteps steps,
      AccountRepository accounts,
      LoginService logins,
      InitialSetupService setup,
      RecoveryCodes recoveryCodes,
      SecurityEvents events,
      ObjectProvider<RegistrationCompletion> registrations,
      ObjectProvider<ResetCompletion> resets,
      Clock clock) {
    this.registrations = registrations;
    this.resets = resets;
    this.clock = clock;
    this.steps = steps;
    this.accounts = accounts;
    this.logins = logins;
    this.setup = setup;
    this.recoveryCodes = recoveryCodes;
    this.events = events;
  }

  /**
   * Returns the AuthState and makes sure the CSRF cookie is set.
   *
   * @param request the request
   * @return the AuthState
   */
  public Map<String, Object> state(HttpServletRequest request) {
    if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
      token.getToken();
    }
    Authentication authentication = current();
    LoginStep step = steps.step(authentication, request);
    boolean loggedIn = SecurityConfiguration.LOGGED_IN.contains(step);
    Map<String, Object> state = new LinkedHashMap<>();
    state.put("step", step.name());
    AccountPrincipal principal = LoginSteps.principal(authentication);
    Account account =
        step == LoginStep.ANONYMOUS || principal == null ? null : accounts.findById(principal.id());
    if (account == null && step == LoginStep.RESET_PASSWORD) {
      UUID resetAccount = ResetSession.accountId(request);
      account = resetAccount == null ? null : accounts.findById(UserId.of(resetAccount));
    }
    if (account != null) {
      state.put("username", account.username());
    } else if (step == LoginStep.REGISTRATION_PASSWORD) {
      state.put("username", RegistrationSession.username(request));
    }
    state.put(
        "roles",
        loggedIn && account != null
            ? account.roles().stream().map(Enum::name).sorted().toList()
            : List.of());
    if (step == LoginStep.REGISTRATION_PASSWORD || step == LoginStep.REGISTRATION_PASSKEY) {
      Instant deadline = RegistrationSession.deadline(request);
      state.put("registrationExpiresAt", deadline == null ? null : deadline.toString());
    }
    if (step == LoginStep.RESET_PASSWORD || step == LoginStep.RESET_PASSKEY) {
      Instant deadline = ResetSession.deadline(request);
      state.put("resetExpiresAt", deadline == null ? null : deadline.toString());
    }
    if (step == LoginStep.AUTHENTICATED && account != null) {
      putUnlockNotice(state, account);
    }
    Integer failed = LoginSession.previousFailed(request);
    if (loggedIn && failed != null) {
      Map<String, Object> previous = new LinkedHashMap<>();
      Instant at = LoginSession.previousAt(request);
      previous.put("at", at == null ? null : at.toString());
      previous.put("failedAttemptsSince", failed);
      state.put("previousLogin", previous);
    }
    if (loggedIn) {
      Instant until = Reauthentication.validUntil(request, clock.instant());
      state.put("reauthenticatedUntil", until == null ? null : until.toString());
    }
    if (step == LoginStep.AUTHENTICATED) {
      Instant startedAt = LoginSession.startedAt(request);
      state.put(
          "sessionEndsAt",
          startedAt == null ? null : startedAt.plus(SessionPolicyFilter.MAX_DURATION).toString());
      state.put("previousSessionExpired", LoginSession.previousExpired(request));
    }
    return state;
  }

  /**
   * Adds the notice of an unlock, until the account holder acknowledges it (003 FR-009).
   *
   * @param state the AuthState
   * @param account the logged-in account
   */
  private static void putUnlockNotice(Map<String, Object> state, Account account) {
    LockPeriod lastLock = account.lastLock();
    if (!account.unlockNoticePending() || lastLock == null) {
      return;
    }
    Map<String, Object> notice = new LinkedHashMap<>();
    notice.put("kind", "UNLOCKED");
    notice.put("lockedAt", lastLock.lockedAt().toString());
    notice.put("unlockedAt", lastLock.unlockedAt().toString());
    state.put("notice", notice);
  }

  /**
   * First factor.
   *
   * @param username the user name
   * @param password the password
   * @param request the request
   * @param response the response
   * @return the AuthState, or the neutral 401
   */
  public ResponseEntity<Map<String, Object>> login(
      String username, String password, HttpServletRequest request, HttpServletResponse response) {
    try {
      if (!logins.checkPassword(username, password, request, response)) {
        return IdentityProblems.answer(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
      }
    } catch (PasswordHashing.HashingBusyException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "TRY_AGAIN_LATER");
    }
    return ResponseEntity.ok(state(request));
  }

  /**
   * Replaces the start password.
   *
   * @param newPassword the own password
   * @param request the request
   * @return the AuthState, 422 with the reason, or 503 if the check is not possible; a rejected
   *     password is recorded as {@code INPUT_REJECTED} without its value (FR-037, Constitution I)
   */
  public ResponseEntity<Map<String, Object>> setInitialPassword(
      String newPassword, HttpServletRequest request) {
    Account account = currentAccount();
    if (account == null) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "FORBIDDEN");
    }
    Optional<String> rejected;
    try {
      rejected = setup.setOwnPassword(account, newPassword, request);
    } catch (PasswordCheckUnavailableException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_CHECK_UNAVAILABLE");
    }
    if (rejected.isPresent()) {
      if (!InitialSetupService.STEP_ALREADY_COMPLETED.equals(rejected.get())) {
        events.attempt(SecurityEventType.INPUT_REJECTED, account.id(), null, request);
      }
      return IdentityProblems.answer(HttpStatus.UNPROCESSABLE_CONTENT, rejected.get());
    }
    return ResponseEntity.ok(state(request));
  }

  /**
   * Creates the recovery codes of the initial setup.
   *
   * @return the codes, or 403 without passkey
   */
  public ResponseEntity<Map<String, Object>> issueRecoveryCodes() {
    Account account = currentAccount();
    Optional<List<String>> codes;
    if (account == null) {
      codes = Optional.empty();
    } else if (resetRunning(account)) {
      // The old codes stay until the reset is completed (003 research R3).
      codes = resets.getObject().issueRecoveryCodes(account);
    } else if (account.status() == AccountStatus.RESET_PENDING) {
      codes = Optional.empty();
    } else {
      codes = setup.issueRecoveryCodes(account);
    }
    if (codes.isEmpty()) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "PASSKEY_MISSING");
    }
    return ResponseEntity.ok(Map.of("recoveryCodes", codes.get()));
  }

  /**
   * Completes the initial setup.
   *
   * @param request the request
   * @param response the response
   * @return the AuthState, or 403 if passkey or codes are missing
   */
  public ResponseEntity<Map<String, Object>> completeSetup(
      HttpServletRequest request, HttpServletResponse response) {
    Account account = currentAccount();
    Authentication passwordStep = current();
    if (account != null && resetRunning(account)) {
      return resets.getObject().complete(account, request, response);
    }
    if (account != null
        && passwordStep != null
        && account.status() == AccountStatus.REGISTERING
        && account.hasRecoveryCodes()) {
      return registrations.getObject().complete(account, passwordStep, request, response);
    }
    if (account == null
        || passwordStep == null
        || !setup.complete(account, passwordStep, request, response)) {
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, "SETUP_INCOMPLETE");
    }
    return ResponseEntity.ok(state(request));
  }

  /**
   * Recovery code instead of the passkey (FR-001, FR-003).
   *
   * @param code the entered code
   * @param request the request
   * @param response the response
   * @return the AuthState, or 401
   */
  public ResponseEntity<Map<String, Object>> useRecoveryCode(
      String code, HttpServletRequest request, HttpServletResponse response) {
    Account account = currentAccount();
    Authentication passwordStep = current();
    if (account == null || passwordStep == null) {
      return IdentityProblems.answer(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
    }
    LoginThrottle.Start start = logins.startSecondFactor(account, request);
    if (!start.started()) {
      return IdentityProblems.answer(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
    }
    try {
      return useRecoveryCode(account, passwordStep, code, request, response);
    } finally {
      logins.finishSecondFactor(start);
    }
  }

  /**
   * Checks a recovery code of a started attempt and completes the login with it.
   *
   * @param account the account of the password step
   * @param passwordStep the authentication of the password step
   * @param code the entered code
   * @param request the request
   * @param response the response
   * @return the AuthState, or 401
   */
  private ResponseEntity<Map<String, Object>> useRecoveryCode(
      Account account,
      Authentication passwordStep,
      String code,
      HttpServletRequest request,
      HttpServletResponse response) {
    RecoveryCodes.Stored stored = accounts.recoveryCodes(account.id());
    byte[] hash = stored == null ? null : recoveryCodes.match(stored, code);
    if (stored == null || hash == null || !accounts.consumeRecoveryCode(account.id(), hash)) {
      logins.secondFactorFailed(account, SecurityFactor.RECOVERY_CODE, request);
      return IdentityProblems.answer(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
    }
    try {
      events.require(
          SecurityEventType.RECOVERY_CODE_USED,
          account.id(),
          SecurityFactor.RECOVERY_CODE,
          request);
    } catch (SecurityEventNotRecordedException notRecorded) {
      // The use is not recorded and the login is refused, so the code stays valid (FR-037).
      restoreRecoveryCode(account, stored, hash, notRecorded);
      throw notRecorded;
    }
    // The use is recorded from here on: if the login fails now, the code stays used, so the log
    // never shows a use of a code that is still valid. Both record their event first.
    // A locked account learns the reason only now; the code stays used (003 research R8).
    String refusal = LoginService.refusal(account);
    if (refusal != null) {
      logins.refuse(account, SecurityFactor.RECOVERY_CODE, request);
      return IdentityProblems.answer(HttpStatus.FORBIDDEN, refusal);
    }
    if (LoginSteps.factors(passwordStep).contains(Authorities.PASSKEY_FACTOR)) {
      logins.reauthenticated(
          account, passwordStep, SecurityFactor.RECOVERY_CODE, request, response);
    } else {
      logins.complete(account, passwordStep, SecurityFactor.RECOVERY_CODE, request, response);
    }
    return ResponseEntity.ok(state(request));
  }

  /**
   * Puts a consumed recovery code back after its use could not be recorded. A failure here does not
   * replace the original one, so the answer still says that the event was not recorded.
   *
   * @param account the account
   * @param stored the codes the code was taken from
   * @param hash hash of the code
   * @param notRecorded the original failure
   */
  private void restoreRecoveryCode(
      Account account,
      RecoveryCodes.Stored stored,
      byte[] hash,
      SecurityEventNotRecordedException notRecorded) {
    try {
      accounts.restoreRecoveryCode(account.id(), stored.salt(), hash);
    } catch (RuntimeException restoreFailed) {
      notRecorded.addSuppressed(restoreFailed);
    }
  }

  /**
   * Password step of a renewed login inside the running session (FR-051); the second factor follows
   * over {@code /login/webauthn} or {@code /api/auth/recovery-code}.
   *
   * @param password the entered password
   * @param request the request
   * @return the AuthState, or 401 with the neutral message
   */
  public ResponseEntity<Map<String, Object>> reauthenticate(
      String password, HttpServletRequest request) {
    Account account = currentAccount();
    if (account == null || !logins.reauthenticatePassword(account, password, request)) {
      return IdentityProblems.answer(HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
    }
    return ResponseEntity.ok(state(request));
  }

  /**
   * Ends the session; the device stays known (FR-062).
   *
   * @param request the request
   * @param response the response
   */
  public void logout(HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication = current();
    AccountPrincipal principal = LoginSteps.principal(authentication);
    // Only a complete login counts as logged out; a session that ended during the login steps
    // must not hide that the previous complete session expired (025 FR-005, code review).
    boolean complete = steps.step(authentication, request) == LoginStep.AUTHENTICATED;
    if (principal != null) {
      events.attempt(SecurityEventType.LOGOUT, principal.id(), null, request);
    }
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
    response.setHeader("Clear-Site-Data", "\"cache\", \"storage\"");
    if (principal != null && complete) {
      recordLogout(principal.id());
    }
  }

  /**
   * Remembers the logout for the return to a draft after the next login (025 research R5). Runs
   * after the session has ended, so a failure never keeps a session alive; it is only logged, and
   * the next login then counts the session as ended without logout.
   *
   * @param id the account
   */
  private void recordLogout(UserId id) {
    try {
      accounts.recordLogout(id, clock.instant());
    } catch (DataAccessException e) {
      LOG.warn("logout_not_recorded cause={}", e.getClass().getSimpleName());
    }
  }

  /**
   * Returns the current authentication.
   *
   * @return the authentication, possibly absent
   */
  private static @Nullable Authentication current() {
    return SecurityContextHolder.getContext().getAuthentication();
  }

  /**
   * Tells whether the session runs the reset of the account (003 research R6).
   *
   * @param account the account of the session
   * @return true for an account waiting for its reset in a session with the factor of the reset
   */
  private boolean resetRunning(Account account) {
    return account.status() == AccountStatus.RESET_PENDING
        && LoginSteps.factors(current()).contains(Authorities.RESET_CODE_FACTOR);
  }

  /**
   * Returns the account of the current login.
   *
   * @return the account, or null
   */
  private @Nullable Account currentAccount() {
    AccountPrincipal principal = LoginSteps.principal(current());
    return principal == null ? null : accounts.findById(principal.id());
  }
}
