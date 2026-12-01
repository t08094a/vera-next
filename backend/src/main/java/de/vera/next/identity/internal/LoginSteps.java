package de.vera.next.identity.internal;

import de.vera.next.shared.Authorities;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Derives the login step from the authentication and the current account (contracts/ui.md).
 *
 * <p>Without the password factor nothing counts, so a passkey alone stays {@link
 * LoginStep#ANONYMOUS} (FR-001). The account is read on every call, so a locked account or an
 * expired setup takes effect with the next request (FR-005, FR-038).
 */
@Component
public class LoginSteps {

  /** Prefix of role authorities. */
  private static final String ROLE_PREFIX = "ROLE_";

  private final AccountRepository accounts;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param accounts the accounts
   * @param clock time source
   */
  LoginSteps(AccountRepository accounts, Clock clock) {
    this.accounts = accounts;
    this.clock = clock;
  }

  /**
   * Determines the login step of a session without looking at a running account creation.
   *
   * @param authentication the current authentication, possibly absent
   * @return the step
   */
  public LoginStep step(@Nullable Authentication authentication) {
    return step(authentication, null);
  }

  /**
   * Determines the login step of a session from its factors and the stored account status, read at
   * every request (002 research R7).
   *
   * @param authentication the current authentication, possibly absent
   * @param request the request, to recognize a running account creation; may be null
   * @return the step
   */
  public LoginStep step(
      @Nullable Authentication authentication, @Nullable HttpServletRequest request) {
    Instant now = clock.instant();
    AccountPrincipal principal = principal(authentication);
    if (principal == null) {
      return request != null && RegistrationSession.active(request, now)
          ? LoginStep.REGISTRATION_PASSWORD
          : LoginStep.ANONYMOUS;
    }
    Set<String> factors = factors(authentication);
    if (!factors.contains(Authorities.PASSWORD_FACTOR)) {
      return LoginStep.ANONYMOUS;
    }
    Account account = accounts.findById(principal.id());
    if (account == null || !account.sessionValid(now)) {
      return LoginStep.ANONYMOUS;
    }
    boolean passkey = factors.contains(Authorities.PASSKEY_FACTOR);
    return switch (account.status()) {
      case PENDING_PASSWORD -> LoginStep.PASSWORD_CHANGE;
      case PENDING_MFA -> LoginStep.PASSKEY_ENROLLMENT;
      case REGISTERING -> LoginStep.REGISTRATION_PASSKEY;
      case PENDING_APPROVAL -> passkey ? LoginStep.AWAITING_APPROVAL : LoginStep.SECOND_FACTOR;
      case ACTIVE -> passkey ? LoginStep.AUTHENTICATED : LoginStep.SECOND_FACTOR;
      case DISABLED, REJECTED -> LoginStep.ANONYMOUS;
    };
  }

  /**
   * Returns the principal of a real login.
   *
   * @param authentication the authentication
   * @return the principal, or null for anonymous or foreign authentications
   */
  static @Nullable AccountPrincipal principal(@Nullable Authentication authentication) {
    if (authentication == null
        || !authentication.isAuthenticated()
        || authentication instanceof AnonymousAuthenticationToken
        || !(authentication.getPrincipal() instanceof AccountPrincipal principal)) {
      return null;
    }
    return principal;
  }

  /**
   * Returns the authorities of a session that are not roles: the login factors with their time.
   *
   * @param authentication the authentication, possibly absent
   * @return the authorities without role authorities
   */
  static List<GrantedAuthority> factorAuthorities(@Nullable Authentication authentication) {
    if (authentication == null) {
      return List.of();
    }
    List<GrantedAuthority> factors = new ArrayList<>();
    for (GrantedAuthority authority : authentication.getAuthorities()) {
      String name = authority.getAuthority();
      if (name != null && !name.startsWith(ROLE_PREFIX)) {
        factors.add(authority);
      }
    }
    return factors;
  }

  /**
   * Returns the names of all granted authorities.
   *
   * @param authentication the authentication
   * @return role and factor names
   */
  static Set<String> factors(@Nullable Authentication authentication) {
    if (authentication == null) {
      return Set.of();
    }
    return authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .collect(Collectors.toSet());
  }
}
