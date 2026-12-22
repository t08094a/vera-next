package de.vera.next.identity;

import de.vera.next.shared.UserId;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Directory of accounts for an export, for the module {@code export} (005 contracts/modules.md),
 * and of user names for the insurance certificate, for {@code VersionDocuments} in {@code mandate}
 * (021 FR-009). Never hands out factors, states or other account data.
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
}
