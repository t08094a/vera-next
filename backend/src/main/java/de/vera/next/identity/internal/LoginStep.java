package de.vera.next.identity.internal;

/** Login step of a session (contracts/openapi.yaml: AuthState.step, contracts/ui.md). */
public enum LoginStep {

  /** Not logged in. */
  ANONYMOUS,

  /** Start password accepted; the own password is missing. */
  PASSWORD_CHANGE,

  /** Own password set; passkey and recovery codes are missing. */
  PASSKEY_ENROLLMENT,

  /** Password accepted; passkey or recovery code is missing. */
  SECOND_FACTOR,

  /** Both factors; mandate functions are available. */
  AUTHENTICATED
}
