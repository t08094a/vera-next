package de.vera.next.audit;

/** Login factor named in a security event (data-model.md: security_events.factor). */
public enum SecurityFactor {

  /** The password (first factor). */
  PASSWORD,

  /** A passkey (second factor). */
  PASSKEY,

  /** A recovery code instead of the passkey. */
  RECOVERY_CODE
}
