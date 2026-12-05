package de.vera.next.identity.internal;

import de.vera.next.identity.AccountRole;
import de.vera.next.shared.Authorities;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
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

  /** Inactivity that ends a running account creation (002 FR-012, 001 FR-004). */
  static final Duration REGISTRATION_INACTIVITY = Duration.ofMinutes(15);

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
    if (principal != null) {
      Account account = accounts.findById(principal.id());
      if (account == null || !valid(account, authentication, request)) {
        HttpSession session = request.getSession(false);
        if (session != null) {
          session.invalidate();
        }
        SecurityContextHolder.clearContext();
      } else {
        useCurrentRoles(principal, LoginSteps.factorAuthorities(authentication), account);
        extendRunningRegistration(account, request);
        extendRunningReset(account, authentication, request);
      }
    }
    chain.doFilter(request, response);
  }

  /**
   * Replaces the roles of the authentication of this request by the roles the account has now, so
   * approvals and role changes take effect with the next request and a pending account has none
   * (002 FR-014, FR-016, FR-023, research R2). The stored session is not changed.
   *
   * @param principal the logged-in account
   * @param factors the factor authorities of the session
   * @param account the current account
   */
  private static void useCurrentRoles(
      AccountPrincipal principal, List<GrantedAuthority> factors, Account account) {
    List<GrantedAuthority> authorities = new ArrayList<>(factors);
    for (AccountRole role : account.effectiveRoles()) {
      authorities.add(new SimpleGrantedAuthority(role.authority()));
    }
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(principal, null, authorities));
    SecurityContextHolder.setContext(context);
  }

  /**
   * Moves the end of a running account creation: 15 minutes after this request, at most until its
   * deadline of 60 minutes (002 FR-012, research R4).
   *
   * @param account the current account
   * @param request the request
   */
  private void extendRunningRegistration(Account account, HttpServletRequest request) {
    Instant deadline = RegistrationSession.deadline(request);
    if (account.status() != AccountStatus.REGISTERING || deadline == null) {
      return;
    }
    Instant until = clock.instant().plus(REGISTRATION_INACTIVITY);
    accounts.extendRegistration(account.id(), until.isBefore(deadline) ? until : deadline);
  }

  /**
   * Moves the end of a running reset: 15 minutes after this request, at most until its deadline of
   * 60 minutes (003 data-model.md: accounts.reset, FR-013).
   *
   * @param account the current account
   * @param authentication the authentication of the session
   * @param request the request
   */
  private void extendRunningReset(
      Account account, @Nullable Authentication authentication, HttpServletRequest request) {
    Instant deadline = ResetSession.deadline(request);
    if (deadline == null
        || account.reset() == null
        || !LoginSteps.factors(authentication).contains(Authorities.RESET_CODE_FACTOR)) {
      return;
    }
    Instant until = clock.instant().plus(REGISTRATION_INACTIVITY);
    accounts.extendReset(account.id(), until.isBefore(deadline) ? until : deadline);
  }

  /**
   * Tells whether the login of the session may continue.
   *
   * <p>A running reset continues until its deadline (003 FR-013). A locked account or one waiting
   * for a reset keeps only a session that still waits for its second factor, so it can learn the
   * reason after it (003 FR-007, FR-011); a complete session of it ends (003 FR-006).
   *
   * @param account the logged-in account
   * @param authentication the authentication of the session
   * @param request the request
   * @return false if the account cannot keep a session or the login is too old
   */
  private boolean valid(
      Account account, @Nullable Authentication authentication, HttpServletRequest request) {
    Instant now = clock.instant();
    Set<String> factors = LoginSteps.factors(authentication);
    if (factors.contains(Authorities.RESET_CODE_FACTOR)) {
      return account.resetRunning(now);
    }
    boolean secondFactorPending =
        !factors.contains(Authorities.PASSKEY_FACTOR)
            && LoginSteps.awaitsSecondFactorOnly(account, now);
    Instant startedAt = LoginSession.startedAt(request);
    return (account.sessionValid(now) || secondFactorPending)
        && startedAt != null
        && now.isBefore(startedAt.plus(MAX_DURATION));
  }
}
