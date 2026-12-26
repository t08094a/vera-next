/**
 * Tests of the conversion between form and API (contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { EMPTY_VALUES, fromInput, toInput, type MandateFormValues } from './mandateFormValues';

/** A filled form. */
const VALUES: MandateFormValues = {
  ...EMPTY_VALUES,
  firstName: 'Erika',
  lastName: 'Mustermann',
  email: 'erika@example.org',
  street: 'Musterweg',
  houseNumber: '1',
  postalCode: '80331',
  city: 'München',
  accountHolder: 'Erika Mustermann',
  iban: 'DE89 3704 0044 0532 0130 00',
  validFrom: '2026-01-01',
  documentsHandedOverOn: '2026-11-20',
  vatDeductible: 'false',
  sums: {
    harvestValue: '1.234.567,8',
    deadStock: '0',
    deadStockCommercial: '0',
    deadStockSingleItems: '0',
    livestock: '0',
    householdContents: '0',
    precautionaryCover: '0',
    fireBrigadeCosts: '0',
    clearanceAndSalvageCosts: '12,34',
  },
};

describe('mandateFormValues', () => {
  it('wandelt in das Format der API und zurück', () => {
    const conversion = toInput(VALUES);

    expect(conversion.ok).toBe(true);
    if (!conversion.ok) {
      return;
    }
    expect(conversion.input.insuredSums.harvestValue).toBe('1234567.80');
    expect(conversion.input.policyholder.contact).toEqual({
      phone: null,
      mobile: null,
      email: 'erika@example.org',
    });
    expect(conversion.input.policyholder).toMatchObject({
      company: null,
      firstName: 'Erika',
      lastName: 'Mustermann',
    });
    expect(conversion.input.vatDeductible).toBe(false);

    const back = fromInput(conversion.input);
    expect(back).toMatchObject({ company: '', firstName: 'Erika', lastName: 'Mustermann' });
    expect(back.sums.harvestValue).toBe('1.234.567,80');
    expect(back.iban).toBe('DE89 3704 0044 0532 0130 00');
    expect(back.vatDeductible).toBe('false');
    expect(back.documentsHandedOverOn).toBe('2026-11-20');
  });

  it('meldet fehlende und ungültige Beträge mit Feld', () => {
    const conversion = toInput({
      ...VALUES,
      sums: { ...VALUES.sums, deadStock: '', livestock: '12a' },
    });

    expect(conversion).toEqual({
      ok: false,
      errors: [
        { field: 'insuredSums.deadStock', code: 'AMOUNT_REQUIRED' },
        { field: 'insuredSums.livestock', code: 'AMOUNT_INVALID' },
      ],
    });
  });

  it('übernimmt fehlende Angaben als leere Felder', () => {
    const conversion = toInput({ ...VALUES, directDebit: false, vatDeductible: '', email: '' });
    expect(conversion.ok).toBe(true);
    if (!conversion.ok) {
      return;
    }

    const back = fromInput({ ...conversion.input, memberSince: null, publicNote: null });

    expect(back.directDebit).toBe(false);
    expect(back.iban).toBe('');
    expect(back.vatDeductible).toBe('');
    expect(back.email).toBe('');
    expect(back.publicNote).toBe('');
  });

  it('leeres Formular: Summen 1 bis 4 mit 0,00, Einzelwerte leer (017 FR-005)', () => {
    expect(EMPTY_VALUES.sums.harvestValue).toBe('0,00');
    expect(EMPTY_VALUES.sums.deadStock).toBe('0,00');
    expect(EMPTY_VALUES.sums.deadStockCommercial).toBe('0,00');
    expect(EMPTY_VALUES.sums.deadStockSingleItems).toBe('0,00');
    expect(EMPTY_VALUES.sums.livestock).toBe('0,00');
    expect(EMPTY_VALUES.sums.householdContents).toBe('0,00');
    expect(EMPTY_VALUES.sums.precautionaryCover).toBe('');
    expect(EMPTY_VALUES.sums.fireBrigadeCosts).toBe('');
    expect(EMPTY_VALUES.sums.clearanceAndSalvageCosts).toBe('');

    const conversion = toInput({
      ...EMPTY_VALUES,
      sums: {
        ...EMPTY_VALUES.sums,
        precautionaryCover: '0',
        fireBrigadeCosts: '0',
        clearanceAndSalvageCosts: '0',
      },
    });
    expect(conversion.ok).toBe(true);
    if (conversion.ok) {
      expect(conversion.input.insuredSums.householdContents).toBe('0.00');
    }
  });

  it('übernimmt die Summen 1 bis 4 eines Mandats unverändert in die Eingabe', () => {
    const conversion = toInput(VALUES);
    expect(conversion.ok).toBe(true);
    if (!conversion.ok) {
      return;
    }
    const back = toInput(fromInput(conversion.input));
    expect(back.ok && back.input.insuredSums.harvestValue).toBe('1234567.80');
  });
});
