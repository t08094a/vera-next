package de.vera.next.identity.internal.administration;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * One row of the overview of accounts (003 contracts/openapi.yaml: ManagedAccount, research R11).
 *
 * <p>Holds no factors, no logins and nothing about mandates (FR-003, contracts/modules.md); the
 * note of a lock is meant for administrators only.
 *
 * @param id the account ID
 * @param username the user name
 * @param roles the roles, sorted
 * @param status {@code ACTIVE} or {@code RESET_PENDING}
 * @param locked whether the account is locked
 * @param lockedAt time of the lock, or null
 * @param lockedBy user name of the locking administrator, {@code Betreiber}, or null
 * @param lockNote note of the lock, or null
 * @param resetCodeExpiresAt end of the current reset code, also when expired, or null
 * @param contactName name of the trusted person, read only, or null while not stored (023 FR-005)
 * @param contactPhone phone of the trusted person, read only, or null while not stored (023 FR-005)
 */
public record ManagedAccountView(
    String id,
    String username,
    List<String> roles,
    String status,
    boolean locked,
    @Nullable String lockedAt,
    @Nullable String lockedBy,
    @Nullable String lockNote,
    @Nullable String resetCodeExpiresAt,
    @Nullable String contactName,
    @Nullable String contactPhone) {

  /**
   * Copies the roles.
   *
   * @param id the account ID
   * @param username the user name
   * @param roles the roles
   * @param status the status
   * @param locked whether locked
   * @param lockedAt time of the lock
   * @param lockedBy actor of the lock
   * @param lockNote note of the lock
   * @param resetCodeExpiresAt end of the reset code
   * @param contactName name of the trusted person
   * @param contactPhone phone of the trusted person
   */
  public ManagedAccountView {
    roles = List.copyOf(roles);
  }
}
