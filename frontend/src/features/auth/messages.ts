/**
 * German texts for the answers of the login (contracts/ui.md). The server sends codes only.
 */

/**
 * Neutral message for every failed login step (FR-002), also during a waiting time; with the
 * hint to the administrator of 003 FR-020.
 */
export const LOGIN_FAILED =
  'Die Anmeldung war nicht möglich. Bitte die Angaben prüfen oder es später erneut versuchen. ' +
  'Wenn die Anmeldung wiederholt scheitert, wenden Sie sich an Ihren Administrator.';

/** Message after both factors of a locked account (003 FR-007, contracts/ui.md: Anmeldung). */
export const ACCOUNT_LOCKED =
  'Ihr Konto ist gesperrt. Bitte wenden Sie sich an Ihren Administrator.';

/** Message after both old factors of an account waiting for its reset (003 FR-011). */
export const RESET_PENDING =
  'Ihr Zugang wird zurückgesetzt. Bitte richten Sie ihn mit dem Rücksetzcode Ihres Administrators neu ein.';

/** Messages for the refusals after both factors (003 research R8). */
const LOGIN_REFUSALS: Readonly<Record<string, string>> = {
  ACCOUNT_LOCKED,
  RESET_PENDING,
};

/**
 * Returns the message of a refusal after both factors.
 *
 * @param code the code of the server
 * @returns the German message, or `undefined` if the code is no such refusal
 */
export function loginRefusal(code: string): string | undefined {
  return LOGIN_REFUSALS[code];
}

/** Messages for the rejection codes of `setInitialPassword`. */
const PASSWORD_REJECTIONS: Readonly<Record<string, string>> = {
  TOO_SHORT: 'Das Passwort muss mindestens 15 Zeichen lang sein.',
  TOO_LONG: 'Das Passwort darf höchstens 128 Zeichen lang sein.',
  CONTAINS_USERNAME: 'Das Passwort darf die Benutzerkennung nicht enthalten.',
  CONTAINS_CONTEXT_WORD:
    'Das Passwort darf keine Begriffe wie den Namen des Vereins oder der Anwendung enthalten.',
  SAME_AS_START_PASSWORD: 'Das neue Passwort muss sich vom Startpasswort unterscheiden.',
  COMPROMISED: 'Dieses Passwort ist aus Datenlecks bekannt. Bitte ein anderes wählen.',
  PASSWORD_CHECK_UNAVAILABLE:
    'Das Passwort kann gerade nicht geprüft werden. Bitte später erneut versuchen.',
};

/**
 * Returns the message of a password rejection.
 *
 * @param code the code of the server
 * @returns the German message
 */
export function passwordRejection(code: string): string {
  return PASSWORD_REJECTIONS[code] ?? 'Das Passwort wurde nicht angenommen.';
}

/** Hint if the browser cannot use passkeys. */
export const NO_PASSKEY_SUPPORT =
  'Dieser Browser unterstützt keine Passkeys. Bitte einen aktuellen Browser verwenden oder einen Ersatzcode eingeben.';

/** Hint after a cancelled or rejected passkey ceremony. */
export const PASSKEY_FAILED =
  'Der Passkey wurde nicht bestätigt. Bitte erneut versuchen oder einen Ersatzcode verwenden.';
