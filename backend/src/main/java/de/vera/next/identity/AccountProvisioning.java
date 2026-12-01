package de.vera.next.identity;

import de.vera.next.shared.UserId;
import java.time.Instant;

/**
 * Creates accounts of trusted persons with a start password (contracts/modules.md).
 *
 * <p>Used only for test data (source set {@code localDev}) and by tests; there is deliberately no
 * HTTP endpoint. Creating, locking and resetting productive accounts is a separate feature.
 */
public interface AccountProvisioning {

  /**
   * Creates an account in status {@code PENDING_PASSWORD}.
   *
   * @param username user name matching {@code [a-z0-9._-]{3,64}}, not derived from a name
   * @param startPassword the start password; the array is cleared afterwards
   * @param setupDeadline end of the initial setup, at most 7 days ahead (FR-005)
   * @return the ID of the new account
   * @throws IllegalArgumentException if the user name, the password or the deadline is invalid, or
   *     the user name is taken
   */
  UserId provision(String username, char[] startPassword, Instant setupDeadline);
}
