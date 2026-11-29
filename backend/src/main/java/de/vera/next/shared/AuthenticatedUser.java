package de.vera.next.shared;

/**
 * Principal of a logged-in user as seen by the business modules. {@code identity} provides it;
 * {@code mandate} uses it to filter by the responsible trusted person without knowing {@code
 * identity} (contracts/modules.md).
 */
public interface AuthenticatedUser {

  /**
   * Returns the ID of the logged-in account.
   *
   * @return the user ID
   */
  UserId id();
}
