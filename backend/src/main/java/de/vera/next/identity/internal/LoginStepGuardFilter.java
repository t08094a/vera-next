package de.vera.next.identity.internal;

import de.vera.next.identity.internal.webauthn.PasskeyRemoval;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Applies the login steps to the passkey endpoints of Spring Security, which run before the
 * authorization rules (docs/adr/0004, finding 4; contracts/openapi.yaml).
 *
 * <ul>
 *   <li>Passkey login only after the accepted password (FR-001) and outside a waiting time
 *       (FR-003); the password step is kept for the result handlers.
 *   <li>Passkey registration only during the initial setup; changes of the access with both factors
 *       follow in US6.
 * </ul>
 */
final class LoginStepGuardFilter extends OncePerRequestFilter {

  private static final RequestMatcher LOGIN_OPTIONS =
      PathPatternRequestMatcher.withDefaults()
          .matcher(HttpMethod.POST, "/webauthn/authenticate/options");
  private static final RequestMatcher LOGIN =
      PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/login/webauthn");
  private static final RequestMatcher REGISTRATION_OPTIONS =
      PathPatternRequestMatcher.withDefaults()
          .matcher(HttpMethod.POST, "/webauthn/register/options");

  /** Registration of a passkey. */
  private static final RequestMatcher REGISTRATION =
      PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/webauthn/register");

  /** Removal of a passkey (contracts/openapi.yaml: removePasskey). */
  private static final RequestMatcher REMOVAL =
      PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.DELETE, "/webauthn/register/*");

  private final LoginSteps steps;
  private final AccountRepository accounts;
  private final LoginService logins;
  private final PasskeyRemoval removal;
  private final Clock clock;

  /**
   * Creates the filter.
   *
   * @param steps the login steps
   * @param accounts the accounts
   * @param logins the login, for the waiting times of the second factor
   * @param removal removal of own passkeys
   * @param clock time source
   */
  LoginStepGuardFilter(
      LoginSteps steps,
      AccountRepository accounts,
      LoginService logins,
      PasskeyRemoval removal,
      Clock clock) {
    this.steps = steps;
    this.accounts = accounts;
    this.logins = logins;
    this.removal = removal;
    this.clock = clock;
  }

  /**
   * Lets passkey requests through only in their login step, and answers the removal of a passkey
   * itself, so that no default behaviour of Spring Security applies to it.
   *
   * @param request the request
   * @param response the response
   * @param chain the rest of the chain
   * @throws ServletException if the chain fails
   * @throws IOException if writing fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    LoginStep step = steps.step(authentication, request);
    boolean loggedIn = SecurityConfiguration.LOGGED_IN.contains(step);
    Instant now = clock.instant();
    if (LOGIN_OPTIONS.matches(request) || LOGIN.matches(request)) {
      boolean reauthentication = loggedIn && Reauthentication.pending(request, now);
      if (step != LoginStep.SECOND_FACTOR && !reauthentication) {
        IdentityProblems.write(response, HttpStatus.FORBIDDEN, "WRONG_LOGIN_STEP");
        return;
      }
      AccountPrincipal principal = LoginSteps.principal(authentication);
      Account account = principal == null ? null : accounts.findById(principal.id());
      // Only the waiting time is checked here, not one attempt at a time as for password and
      // recovery code (LoginThrottle#tryStart): a passkey answer is signed by the device and
      // bound to the challenge of this session, so parallel answers cannot guess anything.
      if (LOGIN.matches(request)
          && account != null
          && logins.secondFactorBlocked(account, request)) {
        IdentityProblems.write(response, HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
        return;
      }
      request.setAttribute(PasskeyLoginHandlers.PREVIOUS, authentication);
    }
    if ((REGISTRATION_OPTIONS.matches(request) || REGISTRATION.matches(request))
        && step != LoginStep.PASSKEY_ENROLLMENT
        && step != LoginStep.REGISTRATION_PASSKEY
        && step != LoginStep.RESET_PASSKEY
        && !(loggedIn && Reauthentication.valid(request, now))) {
      IdentityProblems.write(
          response,
          HttpStatus.FORBIDDEN,
          loggedIn ? "REAUTHENTICATION_REQUIRED" : "WRONG_LOGIN_STEP");
      return;
    }
    if (REMOVAL.matches(request)) {
      remove(step, authentication, request, response, now);
      return;
    }
    chain.doFilter(request, response);
  }

  /**
   * Removes an own passkey after a renewed login with both factors (FR-050, FR-051).
   *
   * @param step the login step
   * @param authentication the authentication
   * @param request the request
   * @param response the response
   * @param now the current time
   * @throws IOException if writing fails
   */
  private void remove(
      LoginStep step,
      @Nullable Authentication authentication,
      HttpServletRequest request,
      HttpServletResponse response,
      Instant now)
      throws IOException {
    AccountPrincipal principal = LoginSteps.principal(authentication);
    if (!SecurityConfiguration.LOGGED_IN.contains(step) || principal == null) {
      IdentityProblems.write(response, HttpStatus.FORBIDDEN, "FORBIDDEN");
      return;
    }
    if (!Reauthentication.valid(request, now)) {
      IdentityProblems.write(response, HttpStatus.FORBIDDEN, "REAUTHENTICATION_REQUIRED");
      return;
    }
    String path = request.getRequestURI();
    String credentialId = path.substring(path.lastIndexOf('/') + 1);
    PasskeyRemoval.Result result =
        removal.remove(principal.id(), principal.getId().getBytes(), credentialId, request);
    if (result == PasskeyRemoval.Result.REMOVED) {
      response.setStatus(HttpStatus.NO_CONTENT.value());
    } else if (result == PasskeyRemoval.Result.LAST_PASSKEY) {
      IdentityProblems.write(response, HttpStatus.CONFLICT, "LAST_PASSKEY");
    } else {
      IdentityProblems.write(response, HttpStatus.NOT_FOUND, "NOT_FOUND");
    }
  }
}
