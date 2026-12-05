package de.vera.next.identity;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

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

  /** Outcome of {@link #unlock}; nothing is changed unless {@link #UNLOCKED}. */
  enum UnlockResult {
    /** The lock ended; the account is in its state before the lock. */
    UNLOCKED,
    /** No approved account with this user name. */
    NOT_FOUND,
    /** The account is not locked. */
    NOT_LOCKED
  }

  /**
   * Ends the lock of an account as the operator (003 FR-009, FR-014).
   *
   * @param username the user name
   * @return the outcome
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the unlock cannot be recorded;
   *     then nothing is changed
   */
  UnlockResult unlock(String username);

  /**
   * Result of {@link #createResetCode}.
   *
   * @param created whether the code was created; otherwise no approved account has this user name
   *     or 20 reset codes are open
   * @param code the value of the code, only if created; never logged
   * @param expiresAt end of its validity, only if created
   */
  record ResetCodeResult(boolean created, @Nullable String code, @Nullable Instant expiresAt) {

    /**
     * Returns the result without the value of the code.
     *
     * @return a description for logs
     */
    @Override
    public String toString() {
      return "ResetCodeResult[created=" + created + ", expiresAt=" + expiresAt + "]";
    }
  }

  /**
   * Creates a reset code for an account, also for the only administrator (003 FR-014); an open code
   * of the account is replaced, its sessions end.
   *
   * @param username the user name
   * @return the result with the value of the code
   * @throws IllegalStateException if 20 reset codes are open
   * @throws de.vera.next.audit.SecurityEventNotRecordedException if the creation cannot be
   *     recorded; then nothing is changed
   */
  ResetCodeResult createResetCode(String username);
}
