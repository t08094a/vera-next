/**
 * German messages for field errors of the mandate form (contracts/ui.md: Formulare). The server
 * sends field path and code only (research R10).
 */

/** Messages that depend on the field. */
const BY_FIELD: Readonly<Record<string, Readonly<Record<string, string>>>> = {
  'address.postalCode': { FORMAT: 'Bitte genau fünf Ziffern eingeben.' },
  'bankAccount.iban': {
    FORMAT: 'Keine gültige IBAN. Deutsche IBANs haben 22 Zeichen.',
    INVALID_CHECKSUM: 'Die Prüfziffer der IBAN stimmt nicht. Bitte die Eingabe prüfen.',
  },
  'policyholder.contact.phone': { FORMAT: 'Erlaubt sind Ziffern, Leerzeichen und + - / ( ).' },
  'policyholder.contact.mobile': { FORMAT: 'Erlaubt sind Ziffern, Leerzeichen und + - / ( ).' },
  'policyholder.contact.email': { FORMAT: 'Keine gültige E-Mail-Adresse.' },
  validFrom: { DATE_RANGE: 'Bitte ein Datum zwischen 1900 und 2100 eingeben.' },
  memberSince: { DATE_RANGE: 'Das Datum darf nicht in der Zukunft und nicht vor 1900 liegen.' },
  documentsHandedOverOn: {
    NOT_CHANGEABLE: 'Das Datum kann nicht mehr geändert oder entfernt werden.',
    DATE_RANGE: 'Das Datum darf nicht in der Zukunft und höchstens 20 Tage vor der Anlage liegen.',
  },
  bankAccount: { NOT_ALLOWED: 'Ohne Einzugsermächtigung wird keine Bankverbindung gespeichert.' },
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
