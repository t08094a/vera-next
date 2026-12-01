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
  KEY_MAINTENANCE_PERFORMED
}
