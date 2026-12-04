package de.vera.next.identity.internal;

import de.vera.next.identity.AccountRole;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 * Account details for Spring Security's passkey login, which adds the role to the passkey factor.
 * The password is never checked here; the password step has its own endpoint.
 */
@Component
class AccountUserDetails implements UserDetailsService {

  /** Placeholder; the password is never checked through this service. */
  private static final String NO_PASSWORD = "{noop}not-used-for-passkey-login";

  private final AccountRepository accounts;

  /**
   * Creates the service.
   *
   * @param accounts the accounts
   */
  AccountUserDetails(AccountRepository accounts) {
    this.accounts = accounts;
  }

  /**
   * Loads an account for the passkey login.
   *
   * @param username the user name of the passkey
   * @return the details; disabled unless the account is active
   * @throws UsernameNotFoundException if there is no such account
   */
  @Override
  public UserDetails loadUserByUsername(String username) {
    Account account = accounts.findByUsername(username);
    if (account == null) {
      throw new UsernameNotFoundException("No account");
    }
    return User.withUsername(username)
        .password(NO_PASSWORD)
        .authorities(
            account.effectiveRoles().stream()
                .map(AccountRole::authority)
                .toList()
                .toArray(String[]::new))
        .disabled(
            account.status() != AccountStatus.ACTIVE
                && account.status() != AccountStatus.PENDING_APPROVAL)
        .build();
  }
}
