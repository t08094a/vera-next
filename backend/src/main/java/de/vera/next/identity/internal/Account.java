package de.vera.next.identity.internal;

import de.vera.next.shared.UserId;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * An account of a trusted person as stored in {@code accounts} (data-model.md: accounts).
 *
 * <p>{@code id} is also {@code mandates.ownerId}. {@link #toString()} leaves out the password hash.
 *
 * @param id the account ID ({@code accounts._id})
 * @param username unique user name ({@code accounts.username})
 * @param status the status ({@code accounts.status})
 * @param passwordHash Argon2id hash ({@code accounts.passwordHash})
 * @param setupDeadline end of the initial setup ({@code accounts.setupDeadline})
 * @param webAuthnUserHandle random handle without personal reference ({@code
 *     accounts.webAuthnUserHandle})
 * @param hasRecoveryCodes whether recovery codes are stored ({@code accounts.recoveryCodes})
 * @param lastLoginAt time of the last complete login ({@code accounts.lastLoginAt})
 * @param failedSinceLastLogin failed attempts since then ({@code accounts.failedSinceLastLogin})
 */
// The handle is copied in and out, so the array cannot be changed from outside.
@SuppressWarnings("ArrayRecordComponent")
public record Account(
    UserId id,
    String username,
    AccountStatus status,
    String passwordHash,
    @Nullable Instant setupDeadline,
    byte[] webAuthnUserHandle,
    boolean hasRecoveryCodes,
    @Nullable Instant lastLoginAt,
    int failedSinceLastLogin) {

  /** Role of every account of this feature ({@code accounts.role}). */
  public static final String ROLE = "TRUSTED_PERSON";

  /**
   * Copies the handle.
   *
   * @param id the account ID
   * @param username the user name
   * @param status the status
   * @param passwordHash the password hash
   * @param setupDeadline end of the initial setup
   * @param webAuthnUserHandle the WebAuthn user handle
   * @param hasRecoveryCodes whether recovery codes are stored
   * @param lastLoginAt time of the last complete login
   * @param failedSinceLastLogin failed attempts since then
   */
  public Account {
    webAuthnUserHandle = webAuthnUserHandle.clone();
  }

  /**
   * Returns a copy of the handle.
   *
   * @return the WebAuthn user handle
   */
  @Override
  public byte[] webAuthnUserHandle() {
    return webAuthnUserHandle.clone();
  }

  /**
   * Tells whether the initial setup has expired.
   *
   * @param now the current time
   * @return true if the account is still in setup and the deadline has passed (FR-005)
   */
  public boolean setupExpired(Instant now) {
    return (status == AccountStatus.PENDING_PASSWORD || status == AccountStatus.PENDING_MFA)
        && (setupDeadline == null || !now.isBefore(setupDeadline));
  }

  /**
   * Tells whether a login is possible at all.
   *
   * @param now the current time
   * @return false for disabled accounts and expired setups
   */
  public boolean canLogIn(Instant now) {
    return status != AccountStatus.DISABLED && !setupExpired(now);
  }

  /**
   * Returns the account without the password hash.
   *
   * @return a description for logs
   */
  @Override
  public String toString() {
    return "Account[id=" + id + ", status=" + status + "]";
  }

  /**
   * Compares all fields, the handle by content.
   *
   * @param other the other object
   * @return true if equal
   */
  @Override
  public boolean equals(@Nullable Object other) {
    return other instanceof Account account
        && id.equals(account.id)
        && username.equals(account.username)
        && status == account.status
        && passwordHash.equals(account.passwordHash)
        && java.util.Objects.equals(setupDeadline, account.setupDeadline)
        && java.util.Arrays.equals(webAuthnUserHandle, account.webAuthnUserHandle)
        && hasRecoveryCodes == account.hasRecoveryCodes
        && java.util.Objects.equals(lastLoginAt, account.lastLoginAt)
        && failedSinceLastLogin == account.failedSinceLastLogin;
  }

  /**
   * Hashes the ID, which identifies the account.
   *
   * @return the hash code
   */
  @Override
  public int hashCode() {
    return id.hashCode();
  }
}
