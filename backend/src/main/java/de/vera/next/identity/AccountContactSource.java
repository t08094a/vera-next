package de.vera.next.identity;

import de.vera.next.shared.UserId;
import java.util.Map;
import java.util.Set;

/**
 * Name and phone of trusted persons for the overview of accounts (023 FR-005, research R6), so that
 * administrators can reach the person, for example for a lock or a reset code.
 *
 * <p>The module {@code trustedperson} implements this port; it hands out nothing else of the
 * details. Without an implementation (only in module tests of {@code identity}) there are none.
 */
public interface AccountContactSource {

  /**
   * Returns name and phone of the given accounts.
   *
   * @param accounts the accounts
   * @return name and phone per account that has both stored and readable
   */
  Map<UserId, Contact> contacts(Set<UserId> accounts);

  /**
   * Name and phone of a trusted person.
   *
   * @param name the name
   * @param phone the phone number
   */
  record Contact(String name, String phone) {

    @Override
    public String toString() {
      return "Contact[redacted]";
    }
  }
}
