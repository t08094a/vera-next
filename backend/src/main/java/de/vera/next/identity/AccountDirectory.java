package de.vera.next.identity;

import de.vera.next.shared.UserId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Directory of accounts for an export, for the module {@code export} (005 contracts/modules.md),
 * and of user names for the insurance certificate, for {@code VersionDocuments} in {@code mandate}
 * (021 FR-009). For the transfer of mandates in {@code mandate} it also tells who can take them
 * over and whose account is locked (049 research R6, R7). Never hands out factors, states or other
 * account data.
 */
public interface AccountDirectory {

  /**
   * Returns the accounts with the role trusted person, also locked ones, ordered by user name.
   *
   * @return ID and user name of each
   */
  List<DirectoryAccount> trustedPersons();

  /**
   * Returns the user names of accounts.
   *
   * @param ids the accounts
   * @return user name per known account
   */
  Map<UserId, String> usernames(Set<UserId> ids);

  /**
   * Returns the accounts that can take over mandates: approved ones with the role trusted person,
   * neither locked nor waiting for a reset (049 FR-002).
   *
   * @return the IDs, in no particular order
   */
  Set<UserId> availableTrustedPersons();

  /**
   * Returns the accounts locked by an administrator or the operator, whatever their roles, because
   * a role may be taken before the mandates are handed over (049 FR-013). Waiting after failed
   * logins is no lock.
   *
   * @return the IDs, in no particular order
   */
  Set<UserId> lockedAccounts();

  /**
   * Tells whether an account is locked, like {@link #lockedAccounts()}.
   *
   * @param id the account
   * @return whether it exists and is locked
   */
  boolean locked(UserId id);
}
