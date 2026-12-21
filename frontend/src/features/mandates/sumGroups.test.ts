/**
 * Tests of the grouping of the insured sums (spec 012 FR-001 to FR-003, FR-005).
 */
import { describe, expect, it } from 'vitest';
import { SUM_FIELDS } from './mandateFormValues';
import {
  deadStockSubtotal,
  isPositionSum,
  isSingleValue,
  POSITION_SUM_FIELDS,
  SINGLE_VALUE_FIELDS,
  sumLabel,
  valueBasis,
} from './sumGroups';

describe('sumGroups', () => {
  it('nummeriert die Summen 1 bis 7 mit 2a bis 2c und kennzeichnet Einzelwerte', () => {
    expect(SUM_FIELDS.map((field) => sumLabel(field))).toEqual([
      '1. Erntewerte',
      '2a) Totes Inventar',
      '2b) Totes Inventar Gewerbebetrieb',
      '2c) Totes Inventar Einzelstücke',
      '3. Lebendes Inventar',
      '4. Häusliches Inventar',
      '5. Vorsorgeversicherung (Einzelwert)',
      '6. Feuerwehrkosten (Einzelwert)',
      '7. Aufräumungs- und Rettungskosten (Einzelwert)',
    ]);
  });

  it('kennt genau drei Einzelwerte', () => {
    expect(SUM_FIELDS.filter((field) => isSingleValue(field))).toEqual([
      'precautionaryCover',
      'fireBrigadeCosts',
      'clearanceAndSalvageCosts',
    ]);
  });

  it('bildet die Zwischensumme von Gruppe 2; leere Werte zählen als 0', () => {
    const sums: Record<string, string | null | undefined> = {
      deadStock: '10000.00',
      deadStockCommercial: '2000.00',
      deadStockSingleItems: '60000.00',
    };
    expect(deadStockSubtotal((field) => sums[field])).toBe('72000.00');
    sums.deadStockCommercial = null;
    expect(deadStockSubtotal((field) => sums[field])).toBe('70000.00');
    sums.deadStockCommercial = undefined;
    expect(deadStockSubtotal((field) => sums[field])).toBeUndefined();
  });

  it('teilt die neun Summen in Positionssummen 1 bis 4 und Einzelwerte 5 bis 7 (017 FR-001, FR-004)', () => {
    expect([...POSITION_SUM_FIELDS, ...SINGLE_VALUE_FIELDS]).toEqual([...SUM_FIELDS]);
    expect(POSITION_SUM_FIELDS.filter((field) => SINGLE_VALUE_FIELDS.includes(field))).toEqual([]);
    expect(POSITION_SUM_FIELDS.every((field) => isPositionSum(field))).toBe(true);
    expect(SINGLE_VALUE_FIELDS.some((field) => isPositionSum(field))).toBe(false);
  });

  it('leitet den Wertansatz aus „optierend“ und der Summe ab (018 FR-001)', () => {
    for (const field of SUM_FIELDS) {
      expect(valueBasis(true, field)).toBe(field === 'householdContents' ? 'brutto' : 'netto');
      expect(valueBasis(false, field)).toBeUndefined();
      expect(valueBasis(null, field)).toBeUndefined();
      expect(valueBasis(undefined, field)).toBeUndefined();
    }
  });
});
