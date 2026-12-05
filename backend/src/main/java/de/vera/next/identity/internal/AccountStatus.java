package de.vera.next.identity.internal;

/**
 * Status of an account (data-model.md: accounts.status; 002 and 003 data-model.md:
 * accounts.status).
 */
public enum AccountStatus {

  /** Provisioned with a start password; the own password is still missing. */
  PENDING_PASSWORD,

  /** Own password set; passkey and recovery codes are still missing. */
  PENDING_MFA,

  /**
   * Provisional record of a running account creation with a code (002 FR-012, research R4); not an
   * account yet, removed by TTL unless completed.
   */
  REGISTERING,

  /** Created with an invitation code; waits for the approval of an administrator (002 FR-014). */
  PENDING_APPROVAL,

  /** Setup completed. */
  ACTIVE,

  /** Rejected by an administrator or after 30 days without approval; final (002 FR-017). */
  REJECTED,

  /**
   * A reset code was created: the old factors stay stored but lead to no session until the reset is
   * completed or revoked (003 FR-011, research R3). A lock is a separate attribute (research R2).
   */
  RESET_PENDING
}
