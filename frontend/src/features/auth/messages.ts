/**
 * German texts for the answers of the login (contracts/ui.md). The server sends codes only.
 */

/** Neutral message for every failed login step (FR-002), also during a waiting time. */
export const LOGIN_FAILED =
  'Die Anmeldung war nicht möglich. Bitte die Angaben prüfen oder es später erneut versuchen.';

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
