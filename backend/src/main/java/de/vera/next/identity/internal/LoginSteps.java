package de.vera.next.identity.internal;

import de.vera.next.shared.Authorities;
import java.time.Clock;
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
   * Returns the step of an authentication.
   *
   * @param authentication the current authentication, possibly absent
   * @return the step
   */
  public LoginStep step(@Nullable Authentication authentication) {
    AccountPrincipal principal = principal(authentication);
    if (principal == null) {
      return LoginStep.ANONYMOUS;
    }
    Set<String> factors = factors(authentication);
    if (!factors.contains(Authorities.PASSWORD_FACTOR)) {
      return LoginStep.ANONYMOUS;
    }
    Account account = accounts.findById(principal.id());
    if (account == null || !account.canLogIn(clock.instant())) {
      return LoginStep.ANONYMOUS;
    }
    return switch (account.status()) {
      case PENDING_PASSWORD -> LoginStep.PASSWORD_CHANGE;
      case PENDING_MFA -> LoginStep.PASSKEY_ENROLLMENT;
      case ACTIVE ->
          factors.contains(Authorities.PASSKEY_FACTOR)
              ? LoginStep.AUTHENTICATED
              : LoginStep.SECOND_FACTOR;
      case DISABLED -> LoginStep.ANONYMOUS;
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
