/**
 * Messages of failed requests of the administration (002 contracts/ui.md: Verwaltung).
 */
import { ApiProblem } from '../../shared/api/client';

/** Messages per problem code. */
const PROBLEMS: Readonly<Record<string, string>> = {
  REAUTHENTICATION_REQUIRED:
    'Bitte melden Sie sich zuerst erneut an. Die erneute Anmeldung gilt 5 Minuten.',
  TOO_MANY_OPEN_INVITATIONS:
    'Es gibt bereits 20 offene Codes. Bitte zuerst nicht benötigte Codes widerrufen.',
  USAGE_LIMIT_EXCEEDED: 'Heute wurden bereits 10 Codes erzeugt. Morgen ist es wieder möglich.',
  ORGANISATION_MISSING:
    'Zuerst die Organisation anlegen: Einladungscodes sind erst danach möglich (Verwaltung, Organisation).',
  ORGANISATION_EXISTS: 'Die Organisation ist bereits angelegt. Die Seite wurde neu geladen.',
  STALE_VERSION: 'Die Angaben wurden inzwischen geändert. Die Seite wurde neu geladen.',
  NOT_OPEN: 'Der Code ist nicht mehr offen. Die Liste wurde neu geladen.',
  NOT_PENDING: 'Über dieses Konto wurde bereits entschieden. Die Liste wurde neu geladen.',
  NOT_ACTIVE: 'Das Konto ist nicht freigeschaltet. Die Liste wurde neu geladen.',
  LAST_ADMINISTRATOR:
    'Es muss immer ein handlungsfähiger Administrator bleiben. Der letzte behält Rolle und Zugang.',
  ALREADY_LOCKED:
    'Der Zustand des Kontos hat sich inzwischen geändert. Die Liste wurde neu geladen.',
  ACTOR_NOT_ACTIVE:
    'Ihr eigenes Konto ist inzwischen nicht mehr handlungsfähig, zum Beispiel gesperrt.',
  OWN_ACCOUNT: 'Die Rollen des eigenen Kontos können hier nicht geändert werden.',
  NOT_LOCKED: 'Der Zustand des Kontos hat sich inzwischen geändert. Die Liste wurde neu geladen.',
  NOT_RESET_PENDING:
    'Der Zustand des Kontos hat sich inzwischen geändert. Die Liste wurde neu geladen.',
  TOO_MANY_OPEN_RESET_CODES:
    'Es gibt bereits 20 offene Rücksetzcodes. Bitte zuerst offene Rücksetzcodes widerrufen oder ablaufen lassen.',
  VALIDATION_FAILED:
    'Der Vermerk darf höchstens 60 Zeichen haben: Buchstaben, Ziffern, Leerzeichen und . , - / ( ).',
  NOT_FOUND: 'Nicht gefunden. Die Liste wurde neu geladen.',
  SECURITY_EVENT_NOT_RECORDED: 'Die Änderung konnte nicht protokolliert werden und unterbleibt.',
};

/**
 * Describes a failed request.
 *
 * @param error the error
 * @param overrides messages of the action that replace the general ones
 * @returns the German message
 */
export function adminProblemText(
  error: unknown,
  overrides: Readonly<Record<string, string>> = {},
): string {
  if (error instanceof ApiProblem) {
    const message = overrides[error.code] ?? PROBLEMS[error.code];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion war nicht möglich. Bitte erneut versuchen.';
}

/**
 * Tells whether a failure means that the renewed login has expired.
 *
 * @param error the error
 * @returns true for `REAUTHENTICATION_REQUIRED`
 */
export function needsRenewal(error: unknown): boolean {
  return error instanceof ApiProblem && error.code === 'REAUTHENTICATION_REQUIRED';
}
