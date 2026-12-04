package de.vera.next.identity;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Set;

/**
 * Creates accounts with a start password and changes roles (contracts/modules.md; 002
 * contracts/modules.md).
 *
 * <p>Used only for test data (source set {@code localDev}), by tests and by the maintenance tool of
 * the operator as emergency path for roles (002 FR-023); there is deliberately no HTTP endpoint.
 * New accounts of trusted persons come from the account creation with an invitation code.
 */
public interface AccountProvisioning {

  /**
   * Creates an account of a trusted person in status {@code PENDING_PASSWORD}.
   *
   * @param username user name matching {@code [a-z0-9._-]{3,64}}, not derived from a name
   * @param startPassword the start password; the array is cleared afterwards
   * @param setupDeadline end of the initial setup, at most 7 days ahead (FR-005)
   * @return the ID of the new account
   * @throws IllegalArgumentException if the user name, the password or the deadline is invalid, or
   *     the user name is taken
   */
  default UserId provision(String username, char[] startPassword, Instant setupDeadline) {
    return provision(username, startPassword, setupDeadline, Set.of(AccountRole.TRUSTED_PERSON));
  }

  /**
   * Creates an account with the given roles in status {@code PENDING_PASSWORD}.
   *
   * @param username user name matching {@code [a-z0-9._-]{3,64}}, not derived from a name
   * @param startPassword the start password; the array is cleared afterwards
   * @param setupDeadline end of the initial setup, at most 7 days ahead (FR-005)
   * @param roles the roles, at least one (002 data-model.md: accounts.roles)
   * @return the ID of the new account
   * @throws IllegalArgumentException if a value is invalid, no role is given or the user name is
   *     taken
   */
  UserId provision(
      String username, char[] startPassword, Instant setupDeadline, Set<AccountRole> roles);

  /**
   * Grants a role to an active account; recorded as {@code ROLE_GRANTED} with actor {@code
   * OPERATOR}.
   *
   * @param username the user name
   * @param role the role
   * @throws IllegalStateException if there is no active account with this name
   */
  void grantRole(String username, AccountRole role);

  /**
   * Takes a role from an active account; recorded as {@code ROLE_REVOKED} with actor {@code
   * OPERATOR}. An administrator without other role keeps the role of a trusted person instead.
   *
   * @param username the user name
   * @param role the role
   * @throws IllegalStateException if there is no active account with this name, it would keep no
   *     role, or no active administrator would remain
   */
  void revokeRole(String username, AccountRole role);
}
