package de.vera.next.identity.internal;

import de.vera.next.identity.AccountRole;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Set;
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
 * @param roles roles of the account, at least one (002 data-model.md: accounts.roles)
 * @param registrationExpiresAt end of a running account creation, only in status {@code
 *     REGISTERING} (002 data-model.md: accounts.registrationExpiresAt)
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
    int failedSinceLastLogin,
    Set<AccountRole> roles,
    @Nullable Instant registrationExpiresAt) {

  /** Statuses in which a login with password is possible at all. */
  private static final Set<AccountStatus> LOGIN_STATUSES =
      Set.of(
          AccountStatus.PENDING_PASSWORD,
          AccountStatus.PENDING_MFA,
          AccountStatus.PENDING_APPROVAL,
          AccountStatus.ACTIVE);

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
   * @param roles roles of the account
   * @param registrationExpiresAt end of a running account creation
   */
  public Account {
    webAuthnUserHandle = webAuthnUserHandle.clone();
    roles = Set.copyOf(roles);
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
   * Tells whether a login with password is possible at all.
   *
   * @param now the current time
   * @return false for disabled, rejected and provisional accounts and expired setups
   */
  public boolean canLogIn(Instant now) {
    return LOGIN_STATUSES.contains(status) && !setupExpired(now);
  }

  /**
   * Tells whether a running session of the account may continue: after a login, or during the
   * account creation until its deadline (002 FR-012).
   *
   * @param now the current time
   * @return true if the session may continue
   */
  public boolean sessionValid(Instant now) {
    if (status == AccountStatus.REGISTERING) {
      return registrationExpiresAt != null && now.isBefore(registrationExpiresAt);
    }
    return canLogIn(now);
  }

  /**
   * Returns the roles that take effect: none before the approval (002 FR-014).
   *
   * @return the roles of an active account, otherwise an empty set
   */
  public Set<AccountRole> effectiveRoles() {
    return status == AccountStatus.ACTIVE ? roles : Set.of();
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
        && failedSinceLastLogin == account.failedSinceLastLogin
        && roles.equals(account.roles)
        && java.util.Objects.equals(registrationExpiresAt, account.registrationExpiresAt);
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
