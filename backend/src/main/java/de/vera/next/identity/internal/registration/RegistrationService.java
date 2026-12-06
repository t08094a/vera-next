package de.vera.next.identity.internal.registration;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.AccountRole;
import de.vera.next.identity.internal.Account;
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
import de.vera.next.identity.internal.RegistrationCompletion;
import de.vera.next.identity.internal.RegistrationSession;
import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.identity.internal.SecurityEvents;
import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationAttemptLimit;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.identity.internal.invitation.InvitationThrottle;
import de.vera.next.identity.internal.webauthn.PasskeyStore;
import de.vera.next.shared.TransactionRetries;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Account creation with an invitation or setup code (002 US2, US5; FR-008 to FR-013, FR-022,
 * FR-026, FR-027; research R4 to R6).
 *
 * <p>Security assumptions: the filter chain allows each step only in its login step (research R7);
 * inputs are validated at the controller. The value of a code is never stored or recorded; failed
 * entries get one neutral answer for every reason (FR-009). The code is used only in the
 * transaction that turns the provisional record into an account, so an aborted creation leaves it
 * valid and a code creates at most one account (FR-012). Unassigned events of the code entry are
 * removed after one month (FR-024).
 */
@Service
public class RegistrationService implements RegistrationCompletion {

  /** Time from redeeming a code to the end of the account creation (FR-012). */
  static final Duration DEADLINE = Duration.ofMinutes(60);

  /** Inactivity that ends a running account creation (FR-012). */
  static final Duration INACTIVITY = Duration.ofMinutes(15);

  /** Retention of unassigned events of the code entry: one month (FR-024). */
  static final Duration UNASSIGNED_RETENTION = Duration.ofDays(31);

  /** Attempts of a completion that conflicts with a concurrent change of administrators. */
  private static final int MAX_ATTEMPTS = 5;

  /** Bytes of the WebAuthn user handle, as in the provisioning of 001. */
  private static final int HANDLE_BYTES = 16;

  private final InvitationRepository invitations;
  private final InvitationCodes codes;
  private final InvitationThrottle throttle;
  private final InvitationAttemptLimit attemptLimit;
  private final AccountRepository accounts;
  private final UsernameGenerator usernames;
  private final PasswordPolicy policy;
  private final CompromisedPasswordCheck compromised;
  private final PasswordHashing hashing;
  private final LoginService logins;
  private final RoleChanges roles;
  private final AuthFlow flow;
  private final SecurityEvents events;
  private final PasskeyStore passkeys;
  private final TransactionTemplate transactions;
  private final Clock clock;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the service.
   *
   * @param invitations storage of the codes
   * @param codes hash of codes
   * @param throttle waiting times per browser
   * @param attemptLimit limit per hour of the instance
   * @param accounts the accounts
   * @param usernames user names of the system
   * @param policy password rules
   * @param compromised check of compromised passwords
   * @param hashing password hashing
   * @param logins sessions of the login
   * @param roles guard of the administrators
   * @param flow the login flow, for the AuthState
   * @param events security events
   * @param passkeys the passkeys, checked before the completion
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   */
  @SuppressWarnings("TooManyParameters") // each dependency is one part of the account creation
  RegistrationService(
      InvitationRepository invitations,
      InvitationCodes codes,
      InvitationThrottle throttle,
      InvitationAttemptLimit attemptLimit,
      AccountRepository accounts,
      UsernameGenerator usernames,
      PasswordPolicy policy,
      CompromisedPasswordCheck compromised,
      PasswordHashing hashing,
      LoginService logins,
      RoleChanges roles,
      AuthFlow flow,
      SecurityEvents events,
      PasskeyStore passkeys,
      PlatformTransactionManager transactionManager,
      Clock clock) {
    this.invitations = invitations;
    this.codes = codes;
    this.throttle = throttle;
    this.attemptLimit = attemptLimit;
    this.accounts = accounts;
    this.usernames = usernames;
    this.policy = policy;
    this.compromised = compromised;
    this.hashing = hashing;
    this.logins = logins;
    this.roles = roles;
    this.flow = flow;
    this.events = events;
    this.passkeys = passkeys;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
  }

  /**
   * Checks an entered code and starts the account creation (US2-1 to US2-3).
   *
   * @param rawCode the entered code, at most 32 characters
   * @param request the request
   * @param response the response
   * @return the AuthState, {@code 400 INVITATION_REJECTED} or {@code 429 TOO_MANY_ATTEMPTS}
   */
  public ResponseEntity<Map<String, Object>> redeem(
      String rawCode, HttpServletRequest request, HttpServletResponse response) {
    String path = throttle.path(request, response);
    if (attemptLimit.braking()) {
      attemptLimit.refusedByBrake();
      return tooManyAttempts(attemptLimit.untilWindowEnd());
    }
    LoginThrottle.Start start = throttle.tryStart(path);
    if (!start.started()) {
      attemptLimit.refusedByWait();
      events.attempt(
          SecurityEventType.INVITATION_THROTTLED, null, List.of(), Map.of(), expiry(), request);
      Duration rest = throttle.waitRemaining(path);
      return tooManyAttempts(rest.isZero() ? Duration.ofSeconds(1) : rest);
    }
    try {
      Optional<Invitation> invitation = validCode(rawCode);
      if (invitation.isEmpty()) {
        throttle.recordFailure(path);
        attemptLimit.wrongCode();
        events.attempt(
            SecurityEventType.INVITATION_CODE_REJECTED,
            null,
            List.of(),
            Map.of(),
            expiry(),
            request);
        return IdentityProblems.answer(HttpStatus.BAD_REQUEST, "INVITATION_REJECTED");
      }
      // The counter of the browser is reset only when the account creation is complete, so a
      // valid code does not clear the failures before it (code review 2026-12-04, finding 5).
      RegistrationSession.start(
          LoginService.rotateSession(request),
          invitation.get().id(),
          usernames.next(),
          clock.instant().plus(DEADLINE));
      return ResponseEntity.ok(flow.state(request));
    } finally {
      throttle.finish(start);
    }
  }

  /**
   * Sets the own password and creates the provisional record (FR-011, research R4).
   *
   * @param newPassword the new password
   * @param request the request
   * @param response the response
   * @return the AuthState, 422 with the reason, 503 or {@code 410 REGISTRATION_EXPIRED}
   */
  public ResponseEntity<Map<String, Object>> setPassword(
      String newPassword, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    UUID invitationId = RegistrationSession.invitationId(request);
    String username = RegistrationSession.username(request);
    Instant deadline = RegistrationSession.deadline(request);
    Optional<Invitation> invitation =
        invitationId == null ? Optional.empty() : invitations.findById(invitationId);
    if (username == null
        || deadline == null
        || invitation.isEmpty()
        || !invitation.get().validAt(now)) {
      LoginService.endSession(request);
      return IdentityProblems.answer(HttpStatus.GONE, "REGISTRATION_EXPIRED");
    }
    Optional<String> rejected = policy.check(newPassword, username);
    try {
      if (rejected.isEmpty() && compromised.isCompromised(newPassword)) {
        rejected = Optional.of("COMPROMISED");
      }
    } catch (PasswordCheckUnavailableException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "PASSWORD_CHECK_UNAVAILABLE");
    }
    if (rejected.isPresent()) {
      events.attempt(
          SecurityEventType.INPUT_REJECTED, null, List.of(), Map.of(), expiry(), request);
      return IdentityProblems.answer(HttpStatus.UNPROCESSABLE_CONTENT, rejected.get());
    }
    String hash;
    try {
      hash = hashing.hash(newPassword);
    } catch (PasswordHashing.HashingBusyException e) {
      return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "TRY_AGAIN_LATER");
    }
    Account provisional =
        insertProvisional(username, hash, now, deadline, invitation.get().id(), request);
    logins.beginRegistration(provisional, request, response);
    return ResponseEntity.ok(flow.state(request));
  }

  /**
   * Inserts the provisional record. If the user name was taken meanwhile (another account creation
   * drew the same name), a new name is drawn (second code review of 2026-12-04, finding 7).
   *
   * @param drawn the user name drawn when the code was redeemed
   * @param hash the hash of the password
   * @param now the current time
   * @param deadline end of the account creation
   * @param invitationId the redeemed code
   * @param request the request
   * @return the stored record
   */
  private Account insertProvisional(
      String drawn,
      String hash,
      Instant now,
      Instant deadline,
      UUID invitationId,
      HttpServletRequest request) {
    String username = drawn;
    for (int attempt = 1; ; attempt++) {
      Account provisional = provisional(username, hash, now, deadline);
      try {
        accounts.insert(provisional);
        return provisional;
      } catch (DuplicateKeyException taken) {
        if (attempt >= MAX_ATTEMPTS) {
          throw taken;
        }
        username = usernames.next();
        RegistrationSession.start(request.getSession(), invitationId, username, deadline);
      }
    }
  }

  /**
   * Builds the provisional record of an account creation.
   *
   * @param username the user name
   * @param hash the hash of the password
   * @param now the current time
   * @param deadline end of the account creation
   * @return the record
   */
  private Account provisional(String username, String hash, Instant now, Instant deadline) {
    byte[] handle = new byte[HANDLE_BYTES];
    random.nextBytes(handle);
    Instant until = now.plus(INACTIVITY);
    return new Account(
        UserId.random(),
        username,
        AccountStatus.REGISTERING,
        hash,
        null,
        handle,
        false,
        null,
        0,
        Set.of(AccountRole.TRUSTED_PERSON),
        until.isBefore(deadline) ? until : deadline);
  }

  /**
   * Completes the account creation when the recovery codes are acknowledged: in one transaction the
   * code is used and the provisional record becomes a pending account, or for a setup code the
   * first administrator (FR-012, FR-013, FR-027).
   *
   * @param account the provisional record
   * @param passwordStep the authentication of the session
   * @param request the request
   * @param response the response
   * @return the AuthState, or {@code 410 REGISTRATION_EXPIRED}
   */
  @Override
  public ResponseEntity<Map<String, Object>> complete(
      Account account,
      Authentication passwordStep,
      HttpServletRequest request,
      HttpServletResponse response) {
    Instant now = clock.instant();
    UUID invitationId = RegistrationSession.invitationId(request);
    Optional<Invitation> invitation =
        invitationId == null ? Optional.empty() : invitations.findById(invitationId);
    if (invitationId == null || invitation.isEmpty() || !invitation.get().validAt(now)) {
      return notCompleted(account, request);
    }
    if (!passkeys.hasPasskey(account.webAuthnUserHandle())) {
      // Like the initial setup of 001: no account without a passkey (review of PR #3).
      return expired(account, request);
    }
    InvitationKind kind = invitation.get().kind();
    boolean completed = completeWithRetry(account, invitationId, kind, now, request);
    if (!completed) {
      return notCompleted(account, request);
    }
    Account created = accounts.findById(account.id());
    if (created == null) {
      return expired(account, request);
    }
    RegistrationSession.clear(request.getSession());
    throttle.recordSuccess(throttle.path(request, response));
    logins.complete(created, passwordStep, SecurityFactor.PASSKEY, request, response);
    return ResponseEntity.ok(flow.state(request));
  }

  /**
   * Runs the completion transaction and retries it after a write conflict with a concurrent change
   * of administrators (code review 2026-12-04, finding 4).
   *
   * @param account the provisional record
   * @param invitationId the code
   * @param kind invitation or setup code
   * @param now the current time
   * @param request the request
   * @return true if the account was created
   */
  private boolean completeWithRetry(
      Account account,
      UUID invitationId,
      InvitationKind kind,
      Instant now,
      HttpServletRequest request) {
    for (int attempt = 1; ; attempt++) {
      try {
        return completeOnce(account, invitationId, kind, now, request);
      } catch (DataAccessException conflict) {
        if (attempt >= MAX_ATTEMPTS || !RoleChanges.retryable(conflict)) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * One completion transaction: code used, account created and both recorded, or nothing. Events
   * are written only for a completion that took effect; a failure to record rolls it back (FR-021).
   *
   * @param account the provisional record
   * @param invitationId the code
   * @param kind invitation or setup code
   * @param now the current time
   * @param request the request
   * @return true if the account was created
   */
  private boolean completeOnce(
      Account account,
      UUID invitationId,
      InvitationKind kind,
      Instant now,
      HttpServletRequest request) {
    boolean setup = kind == InvitationKind.SETUP;
    Boolean completed =
        transactions.execute(status -> {
          if (setup) {
            roles.lockAdministrators();
            if (roles.activeAdministrators() > 0) {
              status.setRollbackOnly();
              return false;
            }
          }
          if (!invitations.markUsed(invitationId, account.id(), now)
              || !accounts.completeRegistration(
                  account.id(),
                  invitationId,
                  setup ? AccountStatus.ACTIVE : AccountStatus.PENDING_APPROVAL,
                  setup ? Set.of(AccountRole.ADMINISTRATOR) : Set.of(AccountRole.TRUSTED_PERSON),
                  now)) {
            status.setRollbackOnly();
            return false;
          }
          if (setup) {
            invitations.revokeOpenSetupCodes(now);
          }
          events.requireInTransaction(
              SecurityEventType.ACCOUNT_REGISTERED,
              account.id(),
              List.of(invitationId.toString()),
              Map.of(SecurityEvent.DETAIL_KIND, kind.name()),
              null,
              request);
          if (setup) {
            events.requireInTransaction(
                SecurityEventType.ROLE_GRANTED,
                account.id(),
                List.of(account.id().value().toString()),
                Map.of(
                    SecurityEvent.DETAIL_ACTOR,
                    "SYSTEM",
                    SecurityEvent.DETAIL_ROLE,
                    AccountRole.ADMINISTRATOR.name()),
                null,
                request);
          }
          return true;
        });
    return Boolean.TRUE.equals(completed);
  }

  /**
   * Aborts the account creation: provisional data is removed at once, the code stays valid (US2-5).
   *
   * @param account the provisional record, or null before the password
   * @param request the request
   */
  public void abort(@Nullable Account account, HttpServletRequest request) {
    if (account != null) {
      accounts.abandonRegistration(account.id(), clock.instant());
    }
    LoginService.endSession(request);
  }

  /**
   * Answers a completion that did not take effect: if the account was completed meanwhile by a
   * concurrent request of the same session, the session stays; otherwise the creation has expired.
   *
   * @param account the provisional record
   * @param request the request
   * @return {@code 409 REGISTRATION_COMPLETED} or {@code 410 REGISTRATION_EXPIRED}
   */
  private ResponseEntity<Map<String, Object>> notCompleted(
      Account account, HttpServletRequest request) {
    Account current = accounts.findById(account.id());
    if (current != null && current.status() != AccountStatus.REGISTERING) {
      // A concurrent acknowledgement of the same session completed the account; this one must not
      // end the session it shares (review of PR #3).
      return IdentityProblems.answer(HttpStatus.CONFLICT, "REGISTRATION_COMPLETED");
    }
    return expired(account, request);
  }

  /**
   * Abandons the provisional record and ends the session.
   *
   * @param account the provisional record
   * @param request the request
   * @return {@code 410 REGISTRATION_EXPIRED}
   */
  private ResponseEntity<Map<String, Object>> expired(Account account, HttpServletRequest request) {
    accounts.abandonRegistration(account.id(), clock.instant());
    LoginService.endSession(request);
    return IdentityProblems.answer(HttpStatus.GONE, "REGISTRATION_EXPIRED");
  }

  /**
   * Finds the valid code for an entry; a setup code is valid only while no administrator exists.
   *
   * @param rawCode the entered code
   * @return the code, or empty
   */
  private Optional<Invitation> validCode(String rawCode) {
    Instant now = clock.instant();
    return codes
        .normalize(rawCode)
        .flatMap(normalized -> invitations.findValid(codes.hash(normalized), now))
        .filter(found ->
            found.kind() == InvitationKind.INVITATION || roles.activeAdministrators() == 0);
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
}
