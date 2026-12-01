package de.vera.next.identity.internal;

/** Status of an account (data-model.md: accounts.status). */
public enum AccountStatus {

  /** Provisioned with a start password; the own password is still missing. */
  PENDING_PASSWORD,

  /** Own password set; passkey and recovery codes are still missing. */
  PENDING_MFA,

  /** Setup completed. */
  ACTIVE,

  /** Locked outside this feature; no login, all sessions end (FR-038). */
  DISABLED
}
