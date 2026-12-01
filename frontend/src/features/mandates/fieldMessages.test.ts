/**
 * Tests of the German field messages (contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { fieldMessage } from './fieldMessages';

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
