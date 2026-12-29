/**
 * German messages for field errors of the mandate form (contracts/ui.md: Formulare). The server
 * sends field path and code only (research R10).
 */
import type { IbanCheck } from '../../shared/format/iban';

/** Messages that depend on the field. */
const BY_FIELD: Readonly<Record<string, Readonly<Record<string, string>>>> = {
  'policyholder.company': {
    REQUIRED: 'Bitte Firma oder Nachname angeben.',
    TOO_LONG: 'Firma und Name dürfen zusammen höchstens 200 Zeichen haben.',
  },
  'policyholder.lastName': {
    REQUIRED: 'Bitte auch den Nachnamen angeben.',
    COMPANY_OR_LAST_NAME: 'Bitte Firma oder Nachname angeben.',
    TOO_LONG: 'Firma und Name dürfen zusammen höchstens 200 Zeichen haben.',
  },
  'address.postalCode': { FORMAT: 'Bitte genau fünf Ziffern eingeben.' },
  'bankAccount.iban': {
    INVALID_CHARACTERS:
      'Die IBAN enthält unzulässige Zeichen. Erlaubt sind Buchstaben und Ziffern.',
    COUNTRY_NOT_ALLOWED: 'Für eine Lastschrift sind nur IBANs aus dem SEPA-Raum zulässig.',
    INVALID_LENGTH: 'Die IBAN hat nicht die Länge ihres Landes. Bitte die Eingabe prüfen.',
    INVALID_STRUCTURE: 'Die IBAN ist für ihr Land falsch aufgebaut. Bitte die Eingabe prüfen.',
    INVALID_CHECKSUM: 'Die Prüfziffer der IBAN stimmt nicht. Bitte die Eingabe prüfen.',
  },
  'policyholder.contact.phone': { FORMAT: 'Erlaubt sind Ziffern, Leerzeichen und + - / ( ).' },
  'policyholder.contact.mobile': { FORMAT: 'Erlaubt sind Ziffern, Leerzeichen und + - / ( ).' },
  'policyholder.contact.email': { FORMAT: 'Keine gültige E-Mail-Adresse.' },
  validFrom: { DATE_RANGE: 'Bitte ein Datum zwischen 1900 und 2100 eingeben.' },
  memberSince: { DATE_RANGE: 'Das Datum darf nicht in der Zukunft und nicht vor 1900 liegen.' },
  reason: { REQUIRED: 'Bitte den Grund des Wechsels auswählen.' },
  effectiveOn: {
    REQUIRED: 'Bitte den Tag des Übergangs angeben.',
    FORMAT: 'Bitte ein gültiges Datum eintragen.',
    DATE_RANGE:
      'Der Übergang darf nicht in der Zukunft und nicht vor „gültig ab“ des Mandats oder vor dem vorigen Wechsel liegen.',
  },
  knownOn: {
    FORMAT: 'Bitte ein gültiges Datum eintragen.',
    DATE_RANGE: 'Das Datum muss zwischen dem Übergang und heute liegen.',
    NOT_ALLOWED: 'Nur bei einer Hofübergabe möglich.',
  },
  bankAccount: { NOT_ALLOWED: 'Ohne Einzugsermächtigung wird keine Bankverbindung gespeichert.' },
  'insuredSums.clearanceAndSalvageCosts': {
    ABOVE_LIMIT: 'Höher als der erlaubte Höchstbetrag der Aufräumungs- und Rettungskosten.',
  },
};

/** Messages for all fields. */
const GENERAL: Readonly<Record<string, string>> = {
  REQUIRED: 'Bitte ausfüllen.',
  LENGTH: 'Die Eingabe ist zu lang.',
  FORMAT: 'Ungültiges Format.',
  DATE_RANGE: 'Das Datum liegt außerhalb des zulässigen Bereichs.',
  INVALID_CHARACTERS: 'Die Eingabe enthält unzulässige Zeichen.',
  AMOUNT_REQUIRED: 'Bitte einen Betrag eingeben, auch 0.',
  AMOUNT_INVALID: 'Kein gültiger Betrag. Beispiel: 1.234,50',
  AMOUNT_AMBIGUOUS: 'Der Betrag ist mehrdeutig. Bitte im Format 1.234,50 eingeben.',
  RANGE: 'Der Wert liegt außerhalb des zulässigen Bereichs.',
  COMPUTED_FROM_POSITIONS: 'Diese Summe ergibt sich aus den Positionen. Bitte die Seite neu laden.',
};

/**
 * Returns the message of a field error.
 *
 * @param field the field path of the API
 * @param code the error code
 * @returns the German message
 */
export function fieldMessage(field: string, code: string): string {
  return BY_FIELD[field]?.[code] ?? GENERAL[code] ?? 'Die Eingabe ist ungültig.';
}

/**
 * Returns the message of the first error of a field. A missing last name means either that a first
 * name stands alone or that company and last name are both missing; the server sends the same code
 * and marks the company only in the second case (028 contracts/ui.md: Mandatsformular).
 *
 * @param errors all errors of the form
 * @param path the field path
 * @returns the message, or undefined without an error
 */
export function errorOf(
  errors: readonly { readonly field: string; readonly code: string }[],
  path: string,
): string | undefined {
  const error = errors.find((candidate) => candidate.field === path);
  if (error === undefined) {
    return undefined;
  }
  const nothingGiven =
    path === 'policyholder.lastName' &&
    error.code === 'REQUIRED' &&
    errors.some(({ field, code }) => field === 'policyholder.company' && code === 'REQUIRED');
  return fieldMessage(path, nothingGiven ? 'COMPANY_OR_LAST_NAME' : error.code);
}

/** German country names for IBAN messages. */
const COUNTRY_NAMES = new Intl.DisplayNames(['de'], { type: 'region' });

/**
 * Returns the message of a failed IBAN check of the form, with country and lengths where known
 * (007 contracts/ui.md: Meldungstexte). The server answer carries only the code.
 *
 * @param check the failed check
 * @returns the German message
 */
export function ibanMessage(check: Exclude<IbanCheck, { valid: true }>): string {
  const country = check.country === undefined ? undefined : COUNTRY_NAMES.of(check.country);
  if (check.code === 'INVALID_LENGTH' && country !== undefined) {
    return `IBANs aus ${country} haben ${String(check.expectedLength)} Zeichen, eingegeben sind ${String(check.actualLength)}.`;
  }
  if (check.code === 'INVALID_STRUCTURE' && country !== undefined) {
    return `Die IBAN ist für ${country} falsch aufgebaut. Bitte die Eingabe prüfen.`;
  }
  return fieldMessage('bankAccount.iban', check.code);
}
