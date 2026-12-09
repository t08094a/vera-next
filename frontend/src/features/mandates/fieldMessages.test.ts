/**
 * Tests of the German field messages (contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { fieldMessage, ibanMessage } from './fieldMessages';

describe('fieldMessage', () => {
  it('kennt feldbezogene Meldungen', () => {
    expect(fieldMessage('bankAccount.iban', 'INVALID_CHECKSUM')).toMatch(/Prüfziffer/);
    expect(fieldMessage('address.postalCode', 'FORMAT')).toMatch(/fünf Ziffern/);
  });

  it('fällt auf allgemeine Meldungen zurück', () => {
    expect(fieldMessage('address.city', 'REQUIRED')).toBe('Bitte ausfüllen.');
    expect(fieldMessage('address.city', 'UNBEKANNT')).toBe('Die Eingabe ist ungültig.');
  });
});

describe('ibanMessage', () => {
  it('nennt Land und Zeichenzahlen bei falscher Länge', () => {
    expect(
      ibanMessage({
        valid: false,
        code: 'INVALID_LENGTH',
        country: 'DE',
        expectedLength: 22,
        actualLength: 21,
      }),
    ).toBe('IBANs aus Deutschland haben 22 Zeichen, eingegeben sind 21.');
  });

  it('nennt das Land bei falschem Aufbau', () => {
    expect(
      ibanMessage({
        valid: false,
        code: 'INVALID_STRUCTURE',
        country: 'AT',
        expectedLength: 20,
        actualLength: 20,
      }),
    ).toBe('Die IBAN ist für Österreich falsch aufgebaut. Bitte die Eingabe prüfen.');
  });

  it('verwendet sonst den Text des Fehlercodes', () => {
    expect(ibanMessage({ valid: false, code: 'COUNTRY_NOT_ALLOWED', actualLength: 29 })).toBe(
      'Für eine Lastschrift sind nur IBANs aus dem SEPA-Raum zulässig.',
    );
    expect(ibanMessage({ valid: false, code: 'INVALID_CHARACTERS', actualLength: 3 })).toMatch(
      /unzulässige Zeichen/,
    );
  });
});
