package de.vera.next.identity;

/**
 * Ending of sessions by the operator (FR-055; contracts/modules.md), used only by the maintenance
 * tool, never over HTTP.
 *
 * <p>The next request of an ended session leads to the login page. The known devices of the ended
 * sessions are forgotten (FR-062). No mandate content is read.
 */
public interface SessionTermination {

  /**
   * Ends every session of one account.
   *
   * @param username the user name of the account
   * @return the number of ended sessions
   */
  int terminateFor(String username);

  /**
   * Ends every session of every account and forgets all known devices.
   *
   * @return the number of ended sessions
   */
  int terminateAll();
}
