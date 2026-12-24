package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.audit.SecurityFactor;
import de.vera.next.identity.AccountRole;
import de.vera.next.shared.Authorities;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

/**
 * The two steps of the login (FR-001 to FR-003, FR-037, FR-053, FR-062).
 *
 * <p>First step: user name and password, with waiting times per path and identical answers for
 * unknown accounts. Second step: passkey or recovery code; only then is the login complete, the
 * counter of the path reset, the device remembered and the previous login recorded. Every step gets
 * a new session ID.
 */
@Service
public class LoginService {

  private final AccountRepository accounts;
  private final PasswordHashing hashing;
  private final LoginThrottle throttle;
  private final KnownDevices devices;
  private final SecurityEvents events;
  private final SecurityContextRepository contexts;
  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   * @param hashing password hashing
   * @param throttle waiting times
   * @param devices known devices
   * @param events security events
   * @param contexts storage of the security context
   * @param clock time source
   */
  LoginService(
      AccountRepository accounts,
      PasswordHashing hashing,
      LoginThrottle throttle,
      KnownDevices devices,
      SecurityEvents events,
      SecurityContextRepository contexts,
      Clock clock) {
    this.accounts = accounts;
    this.hashing = hashing;
    this.throttle = throttle;
    this.devices = devices;
    this.events = events;
    this.contexts = contexts;
    this.clock = clock;
  }

  /**
   * Checks user name and password.
   *
   * @param username the entered user name
   * @param password the entered password
   * @param request the request
   * @param response the response
   * @return true if the password step was accepted
   */
  boolean checkPassword(
      String username, String password, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    Account account = accounts.findByUsername(username);
    String key = accountKey(username);
    String path = devices.pathFor(account == null ? null : account.id(), request);
    LoginThrottle.Start start = throttle.tryStart(key, path);
    if (!start.started()) {
      refused(start, account == null ? null : account.id(), SecurityFactor.PASSWORD, request);
      return false;
    }
    try {
      return checkPassword(account, key, path, password, request, response, now);
    } finally {
      throttle.finish(start);
    }
  }

  /**
   * Checks the password of a started attempt and records the result.
   *
   * @param account the account, or null for an unknown user name
   * @param key hash of the entered user name
   * @param path the throttle path
   * @param password the entered password
   * @param request the request
   * @param response the response
   * @param now the current time
   * @return true if the password step was accepted
   */
  @SuppressWarnings("TooManyParameters") // the parts of one login attempt
  private boolean checkPassword(
      @Nullable Account account,
      String key,
      String path,
      String password,
      HttpServletRequest request,
      HttpServletResponse response,
      Instant now) {
    boolean matches =
        account == null
            ? hashing.verifyDummy(password)
            : hashing.matches(password, account.passwordHash());
    if (account == null || !matches || !account.canLogIn(now)) {
      throttle.recordFailure(key, path);
      if (account != null) {
        accounts.countFailure(account.id());
      }
      events.attempt(
          SecurityEventType.LOGIN_FAILED,
          account == null ? null : account.id(),
          SecurityFactor.PASSWORD,
          request);
      return false;
    }
    events.require(
        SecurityEventType.LOGIN_PASSWORD_ACCEPTED, account.id(), SecurityFactor.PASSWORD, request);
    List<GrantedAuthority> authorities = new ArrayList<>();
    for (AccountRole role : account.effectiveRoles()) {
      authorities.add(new SimpleGrantedAuthority(role.authority()));
    }
    authorities.add(factor(Authorities.PASSWORD_FACTOR, now));
    HttpSession session = newSessionId(request);
    LoginSession.passwordAccepted(session, now, key, path);
    LoginSession.client(session, request);
    save(
        UsernamePasswordAuthenticationToken.authenticated(
            AccountPrincipal.of(account), null, authorities),
        request,
        response);
    return true;
  }

  /**
   * Completes the login after the second factor (or after the initial setup).
   *
   * <p>The success event is recorded first; if that fails, nothing else changes and the caller
   * refuses the login (FR-037).
   *
   * @param account the account
   * @param passwordStep the authentication of the password step
   * @param factor how the second factor was given
   * @param request the request
   * @param response the response
   */
  public void complete(
      Account account,
      Authentication passwordStep,
      SecurityFactor factor,
      HttpServletRequest request,
      HttpServletResponse response) {
    Instant now = clock.instant();
    events.require(SecurityEventType.LOGIN_SUCCEEDED, account.id(), factor, request);
    List<GrantedAuthority> authorities = new ArrayList<>();
    for (GrantedAuthority authority : passwordStep.getAuthorities()) {
      if (!Authorities.PASSKEY_FACTOR.equals(authority.getAuthority())) {
        authorities.add(authority);
      }
    }
    authorities.add(factor(Authorities.PASSKEY_FACTOR, now));
    String key = LoginSession.accountKey(request);
    String path = LoginSession.throttlePath(request);
    Instant startedAt = LoginSession.startedAt(request);
    HttpSession session = newSessionId(request);
    LoginSession.passwordAccepted(
        session,
        startedAt == null ? now : startedAt,
        key == null ? accountKey(account.username()) : key,
        path);
    Instant previousAt = account.lastLoginAt();
    Instant lastLogout = accounts.lastLogoutAt(account.id());
    LoginSession.previousLogin(
        session,
        previousAt,
        account.failedSinceLastLogin(),
        previousAt != null && (lastLogout == null || lastLogout.isBefore(previousAt)));
    save(
        UsernamePasswordAuthenticationToken.authenticated(
            AccountPrincipal.of(account), null, authorities),
        request,
        response);
    accounts.recordLogin(account.id(), now);
    throttle.recordSuccess(key == null ? accountKey(account.username()) : key, path);
    LoginSession.client(session, request);
    LoginSession.device(session, devices.remember(account.id(), request, response));
  }

  /**
   * Tells whether a login with both factors right must be refused because of the state of the
   * account: locked, or waiting for a reset (003 FR-007, FR-011, research R8).
   *
   * @param account the account, read after the second factor
   * @return the problem code for the answer 403, or null if the login may complete
   */
  public static @Nullable String refusal(Account account) {
    if (account.locked()) {
      return "ACCOUNT_LOCKED";
    }
    return account.status() == AccountStatus.RESET_PENDING ? "RESET_PENDING" : null;
  }

  /**
   * Refuses a login with both factors right: records the refusal and ends the session, so no
   * session with access exists (003 FR-007, research R8). The session also ends if the refusal
   * cannot be recorded.
   *
   * @param account the account
   * @param factor how the second factor was given
   * @param request the request
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the refusal cannot be recorded
   */
  public void refuse(Account account, SecurityFactor factor, HttpServletRequest request) {
    try {
      events.require(
          account.locked()
              ? SecurityEventType.LOGIN_REFUSED_LOCKED
              : SecurityEventType.LOGIN_REFUSED_RESET_PENDING,
          account.id(),
          factor,
          request);
    } finally {
      endSession(request);
    }
  }

  /**
   * Checks the password of a renewed login inside a running session, with the waiting times of the
   * login (FR-003, FR-051).
   *
   * @param account the logged in account
   * @param password the entered password
   * @param request the request
   * @return true if accepted; the second factor may follow
   */
  boolean reauthenticatePassword(Account account, String password, HttpServletRequest request) {
    Instant now = clock.instant();
    if (!confirmPassword(account, password, request)) {
      return false;
    }
    Reauthentication.passwordGiven(request.getSession(), now);
    return true;
  }

  /**
   * Checks the password of the logged in account, for a renewed login or a change of the access,
   * with the waiting times and failure counting of the login (FR-003).
   *
   * @param account the logged in account
   * @param password the entered password
   * @param request the request
   * @return true if it matches and no waiting time applies
   */
  boolean confirmPassword(Account account, String password, HttpServletRequest request) {
    String accountKey = throttleKey(account, request);
    String path = LoginSession.throttlePath(request);
    LoginThrottle.Start start = throttle.tryStart(accountKey, path);
    if (!start.started()) {
      refused(start, account.id(), SecurityFactor.PASSWORD, request);
      return false;
    }
    try {
      if (!hashing.matches(password, account.passwordHash())) {
        throttle.recordFailure(accountKey, path);
        accounts.countFailure(account.id());
        events.attempt(
            SecurityEventType.LOGIN_FAILED, account.id(), SecurityFactor.PASSWORD, request);
        return false;
      }
      return true;
    } finally {
      throttle.finish(start);
    }
  }

  /**
   * Completes a renewed login with the second factor: records it, keeps the authentication of the
   * session and gives the session a new ID (FR-051).
   *
   * @param account the account
   * @param authentication the authentication of the session
   * @param factor how the second factor was given
   * @param request the request
   * @param response the response
   */
  void reauthenticated(
      Account account,
      Authentication authentication,
      SecurityFactor factor,
      HttpServletRequest request,
      HttpServletResponse response) {
    Instant now = clock.instant();
    events.require(SecurityEventType.REAUTHENTICATED, account.id(), factor, request);
    String key = LoginSession.accountKey(request);
    throttle.recordSuccess(
        key == null ? accountKey(account.username()) : key, LoginSession.throttlePath(request));
    HttpSession session = newSessionId(request);
    Reauthentication.completed(session, now);
    save(authentication, request, response);
  }

  /**
   * Starts the session of a running account creation after its password (002 research R4): new
   * session ID, the password factor and no role. The account is the provisional record.
   *
   * @param account the provisional record in status {@code REGISTERING}
   * @param request the request
   * @param response the response
   */
  public void beginRegistration(
      Account account, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    HttpSession session = newSessionId(request);
    LoginSession.passwordAccepted(
        session, now, accountKey(account.username()), LoginThrottle.UNKNOWN_DEVICE);
    LoginSession.client(session, request);
    save(
        UsernamePasswordAuthenticationToken.authenticated(
            AccountPrincipal.of(account), null, List.of(factor(Authorities.PASSWORD_FACTOR, now))),
        request,
        response);
  }

  /**
   * Continues a reset after its new password (003 research R6): new session ID and only the factor
   * {@code FACTOR_RESET_CODE}, no role, so no check that needs the password factor is met.
   *
   * @param account the account waiting for its reset
   * @param request the request
   * @param response the response
   */
  public void beginReset(
      Account account, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    HttpSession session = newSessionId(request);
    LoginSession.passwordAccepted(
        session, now, accountKey(account.username()), LoginThrottle.UNKNOWN_DEVICE);
    LoginSession.client(session, request);
    save(
        UsernamePasswordAuthenticationToken.authenticated(
            AccountPrincipal.of(account),
            null,
            List.of(factor(Authorities.RESET_CODE_FACTOR, now))),
        request,
        response);
  }

  /**
   * Logs the account in after a completed reset, with its new password and passkey (003 FR-013).
   *
   * @param account the account, active again
   * @param request the request
   * @param response the response
   */
  public void completeReset(
      Account account, HttpServletRequest request, HttpServletResponse response) {
    Instant now = clock.instant();
    List<GrantedAuthority> authorities = new ArrayList<>();
    for (AccountRole role : account.effectiveRoles()) {
      authorities.add(new SimpleGrantedAuthority(role.authority()));
    }
    authorities.add(factor(Authorities.PASSWORD_FACTOR, now));
    complete(
        account,
        UsernamePasswordAuthenticationToken.authenticated(
            AccountPrincipal.of(account), null, authorities),
        SecurityFactor.PASSKEY,
        request,
        response);
  }

  /**
   * Gives the session a new ID before a step of the account creation (session fixation).
   *
   * @param request the request
   * @return the session with its new ID
   */
  public static HttpSession rotateSession(HttpServletRequest request) {
    return newSessionId(request);
  }

  /**
   * Ends the session and forgets its authentication.
   *
   * @param request the request
   */
  public static void endSession(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.invalidate();
    }
    SecurityContextHolder.clearContext();
  }

  /**
   * Gives the session a new ID and keeps its authentication, after a change of the access.
   *
   * @param request the request
   * @param response the response
   */
  void renewSessionId(HttpServletRequest request, HttpServletResponse response) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    newSessionId(request);
    if (authentication != null) {
      save(authentication, request, response);
    }
  }

  /**
   * Counts a failed second factor on the path of the password step.
   *
   * @param account the account of the password step
   * @param factor the factor that failed
   * @param request the request
   */
  void secondFactorFailed(Account account, SecurityFactor factor, HttpServletRequest request) {
    String key = LoginSession.accountKey(request);
    throttle.recordFailure(
        key == null ? accountKey(account.username()) : key, LoginSession.throttlePath(request));
    accounts.countFailure(account.id());
    events.attempt(SecurityEventType.LOGIN_FAILED, account.id(), factor, request);
  }

  /**
   * Starts the check of a recovery code: outside a waiting time and one at a time per path. Every
   * started check is ended with {@link #finishSecondFactor}.
   *
   * @param account the account of the password step
   * @param request the request
   * @return the started check, or why the code may not be checked
   */
  LoginThrottle.Start startSecondFactor(Account account, HttpServletRequest request) {
    LoginThrottle.Start start =
        throttle.tryStart(throttleKey(account, request), LoginSession.throttlePath(request));
    if (!start.started()) {
      refused(start, account.id(), null, request);
    }
    return start;
  }

  /**
   * Ends a check started with {@link #startSecondFactor}, on the path it was started on.
   *
   * @param start the started check
   */
  void finishSecondFactor(LoginThrottle.Start start) {
    throttle.finish(start);
  }

  /**
   * Records an attempt that was not checked: during a waiting time, or while another attempt on the
   * same path was being checked. Both get the same neutral answer (FR-003).
   *
   * @param start why it was not started
   * @param account the account, if known
   * @param factor the factor of the attempt, if known
   * @param request the request
   */
  private void refused(
      LoginThrottle.Start start,
      @Nullable UserId account,
      @Nullable SecurityFactor factor,
      HttpServletRequest request) {
    events.attempt(
        start.waiting()
            ? SecurityEventType.LOGIN_THROTTLED
            : SecurityEventType.LOGIN_CONCURRENT_ATTEMPT,
        account,
        factor,
        request);
  }

  /**
   * The throttle key of the session: the hash of the user name entered in its password step.
   *
   * @param account the account of the password step
   * @param request the request
   * @return the hash of the user name
   */
  private String throttleKey(Account account, HttpServletRequest request) {
    String key = LoginSession.accountKey(request);
    return key == null ? accountKey(account.username()) : key;
  }

  /**
   * Tells whether the second factor has to wait.
   *
   * @param account the account of the password step
   * @param request the request
   * @return true during a waiting time
   */
  boolean secondFactorBlocked(Account account, HttpServletRequest request) {
    String key = LoginSession.accountKey(request);
    boolean blocked =
        throttle.isBlocked(
            key == null ? accountKey(account.username()) : key, LoginSession.throttlePath(request));
    if (blocked) {
      events.attempt(SecurityEventType.LOGIN_THROTTLED, account.id(), null, request);
    }
    return blocked;
  }

  /**
   * Saves an authentication in the session.
   *
   * @param authentication the authentication
   * @param request the request
   * @param response the response
   */
  void save(
      Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
    SecurityContext context = new SecurityContextImpl(authentication);
    SecurityContextHolder.setContext(context);
    contexts.saveContext(context, request, response);
  }

  /**
   * Returns the hash of a user name, so that unknown names behave like known ones.
   *
   * @param username the entered user name
   * @return hexadecimal SHA-256
   */
  static String accountKey(String username) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(username.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by the Java platform", e);
    }
  }

  /**
   * Creates a factor authority with its time.
   *
   * @param name the factor name
   * @param at the time it was given
   * @return the authority
   */
  private static GrantedAuthority factor(String name, Instant at) {
    return FactorGrantedAuthority.withAuthority(name).issuedAt(at).build();
  }

  /**
   * Gives the session a new ID, creating it if needed (session fixation).
   *
   * @param request the request
   * @return the session
   */
  private static HttpSession newSessionId(HttpServletRequest request) {
    @Nullable HttpSession existing = request.getSession(false);
    if (existing == null) {
      return request.getSession(true);
    }
    request.changeSessionId();
    return request.getSession();
  }
}
