package de.vera.next.audit;

/** Kinds of security events (FR-037, FR-045, data-model.md: security_events.type). */
public enum SecurityEventType {

  /** The password was accepted; the second factor is still missing. */
  LOGIN_PASSWORD_ACCEPTED,

  /** Login with both factors completed. */
  LOGIN_SUCCEEDED,

  /** A login step failed. */
  LOGIN_FAILED,

  /** A login attempt was rejected during a waiting time. */
  LOGIN_THROTTLED,

  /**
   * A login attempt was rejected because another attempt on the same path was still being checked.
   */
  LOGIN_CONCURRENT_ATTEMPT,

  /** The initial setup was completed. */
  INITIAL_SETUP_COMPLETED,

  /** The user logged in again with both factors before a change of the access. */
  REAUTHENTICATED,

  /** A recovery code was used. */
  RECOVERY_CODE_USED,

  /** New recovery codes replaced the old ones. */
  RECOVERY_CODES_REGENERATED,

  /** The password was changed. */
  PASSWORD_CHANGED,

  /** A passkey was registered. */
  PASSKEY_ADDED,

  /** A passkey was removed. */
  PASSKEY_REMOVED,

  /** Sessions were ended by the user or the operator. */
  SESSIONS_TERMINATED,

  /** A single session was ended. */
  SESSION_REVOKED,

  /** The user logged out. */
  LOGOUT,

  /** A request was denied because of missing login, step or role. */
  ACCESS_DENIED,

  /** A mandate that does not exist or belongs to somebody else was requested. */
  MANDATE_NOT_ACCESSIBLE,

  /** A change of an archived mandate was rejected. */
  ARCHIVED_CHANGE_REJECTED,

  /** A deletion was rejected because its period had expired. */
  DELETION_REJECTED,

  /** An input was rejected. */
  INPUT_REJECTED,

  /** A usage limit was exceeded. */
  USAGE_LIMIT_EXCEEDED,

  /** The list of mandates was shown (read access). */
  MANDATE_LIST_READ,

  /** A mandate was opened (read access). */
  MANDATE_READ,

  /** The operator re-encrypted data after a compromised key. */
  KEY_MAINTENANCE_PERFORMED,

  /** An administrator created an invitation code (002 FR-021). */
  INVITATION_CREATED,

  /** An administrator revoked an open invitation code. */
  INVITATION_REVOKED,

  /** An invitation or setup code expired unused. */
  INVITATION_EXPIRED,

  /** An entered code was wrong, expired, revoked or used; no account is known. */
  INVITATION_CODE_REJECTED,

  /** A code entry was refused during the waiting time of a browser. */
  INVITATION_THROTTLED,

  /** The limit of wrong codes per hour of the instance was exceeded for the first time. */
  INVITATION_INSTANCE_LIMIT_REACHED,

  /** Summary after the hour of a limit: number of entries refused while it was in force. */
  INVITATION_INSTANCE_LIMIT_ENDED,

  /** 10,000 refused code entries in one hour; to be reported to the managing director (FR-022). */
  INVITATION_ATTACK_REPORTABLE,

  /** The operator created a setup code for the first administrator (002 FR-026). */
  SETUP_CODE_CREATED,

  /** An account was created with an invitation or setup code. */
  ACCOUNT_REGISTERED,

  /** An administrator approved a pending account. */
  ACCOUNT_APPROVED,

  /** A pending account was rejected by an administrator or after 30 days. */
  ACCOUNT_REJECTED,

  /** A role was granted to an account. */
  ROLE_GRANTED,

  /** A role was taken from an account. */
  ROLE_REVOKED,

  /** An administrator or the operator locked an account (003 FR-005); never with the note. */
  ACCOUNT_LOCKED,

  /** An administrator or the operator unlocked an account (003 FR-009). */
  ACCOUNT_UNLOCKED,

  /**
   * An administrator or the operator created a reset code (003 FR-010, FR-011); names a replaced
   * code among the subjects.
   */
  RESET_CODE_CREATED,

  /** An administrator or the operator revoked a reset code (003 FR-010). */
  RESET_CODE_REVOKED,

  /** A reset code expired unused; the account stays waiting for the reset (003 FR-010). */
  RESET_CODE_EXPIRED,

  /**
   * An entered combination of user name and reset code was refused; no account is known, removed
   * after 1 month (003 FR-012, FR-017).
   */
  RESET_CODE_REJECTED,

  /** A reset code entry was refused during the waiting time of a browser (003 FR-012). */
  RESET_CODE_THROTTLED,

  /** A trusted person completed the reset of the own access (003 FR-013). */
  RESET_COMPLETED,

  /** Both factors were correct, but the account is locked; no session (003 FR-007). */
  LOGIN_REFUSED_LOCKED,

  /** Both old factors were correct, but the account waits for a reset; no session (003 FR-011). */
  LOGIN_REFUSED_RESET_PENDING
}
