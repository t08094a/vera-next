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
 * @param lock the lock, independent of the status (003 data-model.md: accounts.lock)
 * @param reset a running reset after the new password (003 data-model.md: accounts.reset)
 * @param lastLock the last ended lock (003 data-model.md: accounts.lastLock)
 * @param unlockNoticePending whether the next complete login shows the notice of an unlock (003
 *     data-model.md: accounts.unlockNoticePending)
 * @param lastResetAt completion of the last reset (003 data-model.md: accounts.lastResetAt)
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
    @Nullable Instant registrationExpiresAt,
    @Nullable AccountLock lock,
    @Nullable PendingReset reset,
    @Nullable LockPeriod lastLock,
    boolean unlockNoticePending,
    @Nullable Instant lastResetAt) {

  /**
   * Statuses in which the password step is possible at all. A locked account and one waiting for a
   * reset pass it like an active one, so the first answer reveals nothing (003 research R8).
   */
  private static final Set<AccountStatus> LOGIN_STATUSES =
      Set.of(
          AccountStatus.PENDING_PASSWORD,
          AccountStatus.PENDING_MFA,
          AccountStatus.PENDING_APPROVAL,
          AccountStatus.ACTIVE,
          AccountStatus.RESET_PENDING);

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
   * @param lock the lock
   * @param reset a running reset
   * @param lastLock the last ended lock
   * @param unlockNoticePending whether a notice of an unlock is pending
   * @param lastResetAt completion of the last reset
   */
  public Account {
    webAuthnUserHandle = webAuthnUserHandle.clone();
    roles = Set.copyOf(roles);
  }

  /**
   * Creates an account without lock, reset and history (accounts before feature 003, tests).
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
  @SuppressWarnings("TooManyParameters") // the stored fields of an account
  public Account(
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
    this(
        id,
        username,
        status,
        passwordHash,
        setupDeadline,
        webAuthnUserHandle,
        hasRecoveryCodes,
        lastLoginAt,
        failedSinceLastLogin,
        roles,
        registrationExpiresAt,
        null,
        null,
        null,
        false,
        null);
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
   * Tells whether the account is locked (003 FR-006).
   *
   * @return true while the lock exists
   */
  public boolean locked() {
    return lock != null;
  }

  /**
   * Tells whether the password step is possible at all. True also for a locked account and one
   * waiting for a reset: they learn the reason only after both factors (003 FR-007, FR-011).
   *
   * @param now the current time
   * @return false for rejected and provisional accounts and expired setups
   */
  public boolean canLogIn(Instant now) {
    return LOGIN_STATUSES.contains(status) && !setupExpired(now);
  }

  /**
   * Tells whether a session with access may continue: after a login, or during the account creation
   * until its deadline (002 FR-012). Never for a locked account or one waiting for a reset (003
   * FR-006, FR-011); a running reset is checked by {@link #resetRunning(Instant)}.
   *
   * @param now the current time
   * @return true if the session may continue
   */
  public boolean sessionValid(Instant now) {
    if (status == AccountStatus.REGISTERING) {
      return registrationExpiresAt != null && now.isBefore(registrationExpiresAt);
    }
    return status != AccountStatus.RESET_PENDING && !locked() && canLogIn(now);
  }

  /**
   * Tells whether a reset of the own access runs after its new password: the account waits for the
   * reset, is not locked and the reset has not expired (003 FR-013, research R6).
   *
   * @param now the current time
   * @return true while the reset may continue
   */
  public boolean resetRunning(Instant now) {
    return status == AccountStatus.RESET_PENDING
        && !locked()
        && reset != null
        && now.isBefore(reset.expiresAt());
  }

  /**
   * Returns the roles that take effect: none before the approval (002 FR-014), while locked or
   * while waiting for a reset (003 FR-006, FR-011).
   *
   * @return the roles of an active, unlocked account, otherwise an empty set
   */
  public Set<AccountRole> effectiveRoles() {
    return status == AccountStatus.ACTIVE && !locked() ? roles : Set.of();
  }

  /**
   * Tells whether the account is a capable administrator: approved, not locked and not waiting for
   * a reset (003 FR-008).
   *
   * @return true if it can act as administrator
   */
  public boolean capableAdministrator() {
    return effectiveRoles().contains(AccountRole.ADMINISTRATOR);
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
        && java.util.Objects.equals(registrationExpiresAt, account.registrationExpiresAt)
        && java.util.Objects.equals(lock, account.lock)
        && java.util.Objects.equals(reset, account.reset)
        && java.util.Objects.equals(lastLock, account.lastLock)
        && unlockNoticePending == account.unlockNoticePending
        && java.util.Objects.equals(lastResetAt, account.lastResetAt);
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
