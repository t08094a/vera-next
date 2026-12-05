package de.vera.next.identity;

/**
 * Administration of accounts by the operator, for the maintenance tool (003 FR-014, research R12,
 * contracts/modules.md). The actor of every event is {@code OPERATOR}; the daily limits of
 * administrators do not apply.
 */
public interface AccountAdministration {

  /** Outcome of {@link #lock}; nothing is changed unless {@link #LOCKED}. */
  enum LockResult {
    /** The account was locked; its sessions ended and its known devices were forgotten. */
    LOCKED,
    /** No approved account with this user name. */
    NOT_FOUND,
    /** The account was already locked. */
    ALREADY_LOCKED,
    /** The last capable administrator; only with confirmation. */
    LAST_ADMINISTRATOR
  }

  /**
   * Locks an account.
   *
   * @param username the user name
   * @param note the note for administrators: 1 to 200 characters of letters, digits, space and
   *     {@code .,-/()}
   * @param confirmLastAdministrator whether the last capable administrator may be locked
   * @return the outcome
   * @throws IllegalArgumentException if the note is invalid
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the lock cannot be recorded;
   *     then nothing is locked
   */
  LockResult lock(String username, String note, boolean confirmLastAdministrator);
}
