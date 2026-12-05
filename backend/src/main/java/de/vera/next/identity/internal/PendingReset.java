package de.vera.next.identity.internal;

import java.time.Instant;

/**
 * A running reset of the own access after the new password was set (003 data-model.md:
 * accounts.reset, research R6).
 *
 * <p>The new password replaces the old one only when the reset is completed (Klärung 1). {@link
 * #toString()} leaves out the hash.
 *
 * @param pendingPasswordHash Argon2id hash of the new password ({@code
 *     accounts.reset.pendingPasswordHash})
 * @param expiresAt end of the reset; afterwards it counts as absent ({@code
 *     accounts.reset.expiresAt})
 * @param hasRecoveryCodes whether the new recovery codes are issued ({@code
 *     accounts.reset.recoveryCodes}); they replace the old ones only when the reset is completed
 */
public record PendingReset(
    String pendingPasswordHash, Instant expiresAt, boolean hasRecoveryCodes) {

  /**
   * Creates a reset without new recovery codes.
   *
   * @param pendingPasswordHash hash of the new password
   * @param expiresAt end of the reset
   */
  public PendingReset(String pendingPasswordHash, Instant expiresAt) {
    this(pendingPasswordHash, expiresAt, false);
  }

  /**
   * Returns the reset without the password hash.
   *
   * @return a description for logs
   */
  @Override
  public String toString() {
    return "PendingReset[expiresAt=" + expiresAt + "]";
  }
}
