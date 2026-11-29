package de.vera.next.identity.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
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

  private final LoginSteps steps;
  private final AccountRepository accounts;
  private final LoginService logins;

  /**
   * Creates the filter.
   *
   * @param steps the login steps
   * @param accounts the accounts
   * @param logins the login
   */
  LoginStepGuardFilter(LoginSteps steps, AccountRepository accounts, LoginService logins) {
    this.steps = steps;
    this.accounts = accounts;
    this.logins = logins;
  }

  /**
   * Rejects requests in the wrong step or during a waiting time.
   *
   * @param request the request
   * @param response the response
   * @param chain the remaining filters
   * @throws ServletException if a later filter fails
   * @throws IOException if writing fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (LOGIN_OPTIONS.matches(request) || LOGIN.matches(request)) {
      if (steps.step(authentication) != LoginStep.SECOND_FACTOR) {
        IdentityProblems.write(response, HttpStatus.FORBIDDEN, "WRONG_LOGIN_STEP");
        return;
      }
      AccountPrincipal principal = LoginSteps.principal(authentication);
      Account account = principal == null ? null : accounts.findById(principal.id());
      if (LOGIN.matches(request)
          && account != null
          && logins.secondFactorBlocked(account, request)) {
        IdentityProblems.write(response, HttpStatus.UNAUTHORIZED, "LOGIN_FAILED");
        return;
      }
      request.setAttribute(PasskeyLoginHandlers.PREVIOUS, authentication);
    }
    if (REGISTRATION_OPTIONS.matches(request)
        && steps.step(authentication) != LoginStep.PASSKEY_ENROLLMENT) {
      IdentityProblems.write(response, HttpStatus.FORBIDDEN, "WRONG_LOGIN_STEP");
      return;
    }
    chain.doFilter(request, response);
  }
}
