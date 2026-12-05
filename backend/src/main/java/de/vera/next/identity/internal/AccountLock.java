package de.vera.next.identity.internal;

import java.time.Instant;

/**
 * The lock of an account (003 data-model.md: accounts.lock, research R2).
 *
 * <p>Independent of the status: an account is locked while the lock exists, and unlocking returns
 * it to its status before. {@link #toString()} leaves out the note, which only administrators see
 * (003 FR-005).
 *
 * @param lockedAt time of the lock ({@code accounts.lock.lockedAt})
 * @param lockedBy account ID of the administrator, {@code OPERATOR} or {@code SYSTEM} ({@code
 *     accounts.lock.lockedBy})
 * @param note reason for administrators only, 1 to 200 characters ({@code accounts.lock.note})
 */
public record AccountLock(Instant lockedAt, String lockedBy, String note) {

  /** Actor of a lock by the operator through the maintenance tool (003 FR-014). */
  public static final String OPERATOR = "OPERATOR";

  /** Actor of a lock taken over from the former status {@code DISABLED} (research R2). */
  public static final String SYSTEM = "SYSTEM";

  /**
   * Returns the lock without its note.
   *
   * @return a description for logs
   */
  @Override
  public String toString() {
    return "AccountLock[lockedAt=" + lockedAt + "]";
  }
}
