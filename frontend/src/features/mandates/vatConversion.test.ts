/**
 * Tests of the conversion to amounts without VAT (008 FR-005, FR-006, SC-001, research R4, R5).
 */
import { describe, expect, it } from 'vitest';
import { SUM_FIELDS, type SumField } from './mandateFormValues';
import {
  convertHarvests,
  convertSums,
  formatRate,
  netAmount,
  positionNetAmount,
  sumOf,
  timesQuantity,
} from './vatConversion';

describe('netAmount', () => {
  it('takes 19 % out of an amount', () => {
    expect(netAmount('119000.00', '19')).toBe('100000.00');
  });

  it('takes 7 % out of an amount', () => {
    expect(netAmount('10700.00', '7')).toBe('10000.00');
  });

  it('rounds to the nearest cent, half up', () => {
    // 1.00 / 1.19 = 0.840336... -> 0.84
    expect(netAmount('1.00', '19')).toBe('0.84');
    // 0.01 / 1.07 = 0.009345... -> 0.01
    expect(netAmount('0.01', '7')).toBe('0.01');
    // 0.01 / 1.19 = 0.0084 -> 0.01
    expect(netAmount('0.01', '19')).toBe('0.01');
    // 2.38 / 1.19 = 2.00 exactly
    expect(netAmount('2.38', '19')).toBe('2.00');
    // 0.06 / 1.19 = 0.0504... -> 0.05; 0.03 / 1.19 = 0.0252 -> 0.03 (2.52 cents)
    expect(netAmount('0.06', '19')).toBe('0.05');
    expect(netAmount('0.03', '19')).toBe('0.03');
    // 0.08 / 1.07 = 0.0747... -> 0.07; 16.05 / 1.07 = 15.00 exactly
    expect(netAmount('0.08', '7')).toBe('0.07');
    expect(netAmount('16.05', '7')).toBe('15.00');
  });

  it('keeps zero', () => {
    expect(netAmount('0.00', '19')).toBe('0.00');
  });

  it('handles the largest amount without floating point', () => {
    expect(netAmount('999999999.99', '19')).toBe('840336134.45');
    expect(netAmount('999999999.99', '7')).toBe('934579439.24');
  });

  it('refuses text that is not an amount of the API', () => {
    expect(() => netAmount('1,00', '19')).toThrow(RangeError);
    expect(() => netAmount('-1.00', '19')).toThrow(RangeError);
  });
});

describe('rates with one decimal', () => {
  it('takes 5,5 % out of an amount, rounding half up', () => {
    expect(netAmount('105.50', '5.5')).toBe('100.00');
    // 1,05 € / 1,05 = 1,00 €; 0,21 € / 1,05 = 0,20 €; 0,01 € / 1,05 = 0,0095 → 0,01 €
    expect(netAmount('1.05', '5')).toBe('1.00');
    expect(netAmount('0.21', '5')).toBe('0.20');
    expect(netAmount('0.01', '5')).toBe('0.01');
    // exactly half a cent: 0,03 € / 1,2 = 0,025 € → 0,03 € (half up)
    expect(netAmount('0.03', '20')).toBe('0.03');
    expect(netAmount('999999999.99', '0.1')).toBe('999000998.99');
  });

  it('refuses rates that are not in API format', () => {
    expect(() => netAmount('1.00', '19,0')).toThrow(RangeError);
    expect(() => netAmount('1.00', '100')).toThrow(RangeError);
    expect(() => netAmount('1.00', '5.55')).toThrow(RangeError);
  });

  it('shows a rate in German format', () => {
    expect(formatRate('19')).toBe('19 %');
    expect(formatRate('5.5')).toBe('5,5 %');
  });
});

describe('convertSums', () => {
  const SUMS = {
    harvestValue: '10.700,00',
    deadStock: '119.000,00',
    deadStockCommercial: '0',
    deadStockSingleItems: '2.380',
    livestock: '23.800,00',
    householdContents: '50.000,00',
    precautionaryCover: '11.900,00',
    fireBrigadeCosts: '5.950,00',
    clearanceAndSalvageCosts: '',
  };

  it('converts every readable sum except household contents with the chosen rate', () => {
    const rows = convertSums(SUMS, '19');
    const byField = Object.fromEntries(rows.map((row) => [row.field, row]));
    expect(byField.harvestValue).toMatchObject({
      before: '10700.00',
      rate: '19',
      after: '8991.60',
    });
    expect(byField.deadStock).toMatchObject({
      before: '119000.00',
      rate: '19',
      after: '100000.00',
    });
    expect(byField.deadStockCommercial).toMatchObject({ after: '0.00' });
    expect(byField.deadStockSingleItems).toMatchObject({ after: '2000.00' });
    expect(byField.livestock).toMatchObject({ rate: '19', after: '20000.00' });
    expect(byField.householdContents).toMatchObject({
      before: '50000.00',
      rate: null,
      after: '50000.00',
    });
    expect(byField.clearanceAndSalvageCosts).toMatchObject({ before: undefined, after: undefined });
    expect(rows.map((row) => row.field)).toEqual([...SUM_FIELDS]);
  });

  it('uses the reduced rate when chosen, still not for household contents', () => {
    const rows = convertSums(SUMS, '7');
    const byField = Object.fromEntries(rows.map((row) => [row.field, row]));
    expect(byField.harvestValue).toMatchObject({ rate: '7', after: '10000.00' });
    expect(byField.householdContents).toMatchObject({ rate: null, after: '50000.00' });
  });

  it('marks unreadable sums', () => {
    const rows = convertSums({ ...SUMS, deadStock: '12,3,4' }, '19');
    expect(rows.find((row) => row.field === 'deadStock')).toMatchObject({
      before: undefined,
      after: undefined,
    });
  });
});

describe('sumOf', () => {
  it('adds amounts exactly', () => {
    expect(sumOf(['0.10', '0.20', '999999999.99'])).toBe('1000000000.29');
  });

  it('is undefined if one amount is missing', () => {
    expect(sumOf(['1.00', undefined])).toBeUndefined();
  });
});

describe('sums computed from positions (010 FR-030)', () => {
  it('converts each position per piece and multiplies by its quantity', () => {
    const sums = Object.fromEntries(SUM_FIELDS.map((field) => [field, '119,00'])) as Record<
      (typeof SUM_FIELDS)[number],
      string
    >;
    sums.deadStock = '2,00';
    sums.householdContents = '1,00';
    const rows = convertSums(sums, '19', [
      // 1.00 / 1.19 = 0.84 per piece, rounded up to 50.00, × 2 = 100.00
      { insuredSum: 'deadStock', amount: '1.00', quantity: '2' },
      { insuredSum: 'householdContents', amount: '1.00', quantity: '1' },
    ]);
    expect(rows.find((row) => row.field === 'deadStock')).toMatchObject({
      before: '2.00',
      rate: '19',
      after: '100.00',
    });
    expect(rows.find((row) => row.field === 'householdContents')).toMatchObject({
      rate: null,
      after: '1.00',
    });
    expect(rows.find((row) => row.field === 'harvestValue')?.after).toBe('100.00');
  });

  it('rounds each position up to full 50 € (same cases as PositionVatConversionTest)', () => {
    expect(positionNetAmount('119.00', '19')).toBe('100.00');
    expect(positionNetAmount('10700.00', '7')).toBe('10000.00');
    expect(positionNetAmount('0.00', '19')).toBe('0.00');
    expect(positionNetAmount('1.00', '19')).toBe('50.00');
    expect(positionNetAmount('100.00', '19')).toBe('100.00');
    expect(positionNetAmount('119.01', '19')).toBe('150.00');
    expect(positionNetAmount('10701.00', '7')).toBe('10050.00');
    expect(positionNetAmount('59.50', '19')).toBe('50.00');
    expect(positionNetAmount('999999999.99', '19')).toBe('840336150.00');
  });

  it('multiplies exactly', () => {
    expect(timesQuantity('0.84', '3')).toBe('2.52');
    expect(() => timesQuantity('1.00', '1.5')).toThrow(RangeError);
  });
});

describe('Erntewerte bei der Umrechnung (014 FR-010, FR-011)', () => {
  const grain = {
    insuredSum: 'harvestValue',
    amount: '15065.00',
    quantity: '1',
    title: 'Getreide',
    harvest: {
      cropType: 'GRAIN' as const,
      area: '12.5',
      yieldPerHectare: '65.5',
      yieldUnit: null,
      quantity: null,
      price: '18.4',
    },
  };
  const stocks = {
    insuredSum: 'harvestValue',
    amount: '10700.00',
    quantity: '1',
    title: 'Vorräte aus alter Ernte',
    harvest: {
      cropType: 'OLD_HARVEST_STOCKS' as const,
      area: null,
      yieldPerHectare: null,
      yieldUnit: null,
      quantity: null,
      price: null,
    },
  };

  it('rechnet den Preis netto und den Betrag neu (US1-8)', () => {
    expect(convertHarvests([grain, stocks], '7')).toEqual([
      {
        title: 'Getreide',
        priceBefore: '18.4',
        priceAfter: '17.20',
        unrounded: '14082.50',
        amount: '14100.00',
      },
    ]);
  });

  it('bildet Summe 1 aus berechneten Erntewerten und umgerechneten Vorräten', () => {
    const sums = Object.fromEntries(SUM_FIELDS.map((field) => [field, '0'])) as Record<
      SumField,
      string
    >;
    sums.harvestValue = '25.765,00';
    const row = convertSums(sums, '7', [grain, stocks]).find((r) => r.field === 'harvestValue');
    // 10,700 / 1.07 = 10,000 → 10,000.00; 14,082.50 → 14,100.00
    expect(row?.after).toBe('24100.00');
  });
});

describe('convertSums ohne Positionen (017)', () => {
  it('lässt Summen 1 bis 4 ohne Positionen bei 0,00 und rechnet nur 5 bis 7 mit dem Satz um', () => {
    const sums = {
      harvestValue: '0,00',
      deadStock: '0,00',
      deadStockCommercial: '0,00',
      deadStockSingleItems: '0,00',
      livestock: '0,00',
      householdContents: '0,00',
      precautionaryCover: '11.900',
      fireBrigadeCosts: '5.950',
      clearanceAndSalvageCosts: '1.190',
    };
    const rows = convertSums(sums, '19');
    const after = Object.fromEntries(rows.map((row) => [row.field, row.after]));
    expect(after.harvestValue).toBe('0.00');
    expect(after.deadStock).toBe('0.00');
    expect(after.householdContents).toBe('0.00');
    expect(after.precautionaryCover).toBe('10000.00');
    expect(after.fireBrigadeCosts).toBe('5000.00');
    expect(after.clearanceAndSalvageCosts).toBe('1000.00');
  });
});
