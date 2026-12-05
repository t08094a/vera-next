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

  /** Account creation: code redeemed, the own password is missing (002 research R7). */
  REGISTRATION_PASSWORD,

  /** Account creation: password set, passkey and recovery codes are missing. */
  REGISTRATION_PASSKEY,

  /**
   * Reset of the own access: user name and reset code accepted, the new password is missing (003
   * FR-013, research R6).
   */
  RESET_PASSWORD,

  /** Reset: new password set, passkey and recovery codes are missing (003 research R6). */
  RESET_PASSKEY,

  /** Both factors, but the account waits for the approval of an administrator (002 FR-014). */
  AWAITING_APPROVAL,

  /** Both factors and an approved account; the roles decide about mandates and administration. */
  AUTHENTICATED
}
