package de.vera.next.identity.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Checks every request of a logged-in session (FR-004, FR-005, FR-038).
 *
 * <p>The session ends with the request if the account was locked or removed, the initial setup has
 * expired, or the login is 8 hours old, however active the session was. The request then continues
 * as anonymous, so protected functions answer 401.
 */
final class SessionPolicyFilter extends OncePerRequestFilter {

  /** Longest duration of a login (FR-004). */
  static final Duration MAX_DURATION = Duration.ofHours(8);

  private final AccountRepository accounts;
  private final Clock clock;

  /**
   * Creates the filter.
   *
   * @param accounts the accounts
   * @param clock time source
   */
  SessionPolicyFilter(AccountRepository accounts, Clock clock) {
    this.accounts = accounts;
    this.clock = clock;
  }

  /**
   * Ends an invalid session and continues.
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
    AccountPrincipal principal = LoginSteps.principal(authentication);
    if (principal != null && !valid(principal, request)) {
      HttpSession session = request.getSession(false);
      if (session != null) {
        session.invalidate();
      }
      SecurityContextHolder.clearContext();
    }
    chain.doFilter(request, response);
  }

  /**
   * Tells whether the login of the session may continue.
   *
   * @param principal the logged-in account
   * @param request the request
   * @return false if the account cannot log in or the login is too old
   */
  private boolean valid(AccountPrincipal principal, HttpServletRequest request) {
    Instant now = clock.instant();
    Account account = accounts.findById(principal.id());
    Instant startedAt = LoginSession.startedAt(request);
    return account != null
        && account.canLogIn(now)
        && startedAt != null
        && now.isBefore(startedAt.plus(MAX_DURATION));
  }
}
