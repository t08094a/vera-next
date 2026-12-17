import { describe, expect, it } from 'vitest';
import {
  calculationText,
  clearanceShareHint,
  harvestAmount,
  harvestValue,
  netPrice,
  vatHint,
} from './harvest';

describe('Erntewert berechnen (014 US1)', () => {
  it('rechnet die Beispiele aus der Spezifikation', () => {
    expect(harvestValue(['70', '80', '20'])).toBe('112000.00');
    expect(harvestValue(['150', '25'])).toBe('3750.00');
    expect(harvestValue(['400', '30'])).toBe('12000.00');
    expect(harvestValue(['12.5', '65.5', '18.40'])).toBe('15065.00');
    expect(harvestValue(['10', '2000', '6.50'])).toBe('130000.00');
  });

  it('rundet nur am Ende, kaufmännisch auf Cent', () => {
    expect(harvestValue(['0.33', '0.33', '0.05'])).toBe('0.01');
    expect(harvestValue(['1.01', '1.01', '1.01'])).toBe('1.03');
    expect(harvestValue(['0', '80', '20'])).toBe('0.00');
  });

  it('rundet bei optierenden Mandaten auf volle 50 € auf (US1-8)', () => {
    const price = netPrice('18.40', '7');
    expect(price).toBe('17.20');
    expect(harvestValue(['12.5', '65.5', price])).toBe('14082.50');
    expect(harvestAmount(['12.5', '65.5', price], true)).toBe('14100.00');
    expect(harvestAmount(['12.5', '65.5', price], false)).toBe('14082.50');
    expect(harvestAmount(['100', '1'], true)).toBe('100.00');
    expect(vatHint('14082.50')).toBe(
      'Preis ohne Umsatzsteuer, Betrag auf volle 50 € aufgerundet (ungerundet 14.082,50 €)',
    );
  });

  it('kennt den höchsten Betrag', () => {
    expect(harvestAmount(['99999999.99', '1', '10'], false)).toBe('999999999.90');
    expect(harvestAmount(['99999999.99', '1', '10'], true)).toBeUndefined();
    expect(harvestAmount(['99999999.99', '99999999.99', '2'], false)).toBeUndefined();
  });

  it('lehnt Zahlen außerhalb des API-Formats ab', () => {
    expect(() => harvestValue(['1,5', '2'])).toThrow(RangeError);
    expect(() => harvestValue(['-1', '2'])).toThrow(RangeError);
  });

  it('zeigt die Rechnung als Text', () => {
    expect(
      calculationText({ cropType: 'GRAIN', area: '70', yieldPerHectare: '80', price: '20' }),
    ).toBe('70 ha × 80 dt/ha × 20,00 €/dt');
    expect(
      calculationText({
        cropType: 'SPECIAL_CROP',
        area: '12.5',
        yieldPerHectare: '2000',
        yieldUnit: 'KILOGRAM',
        price: '6.5',
      }),
    ).toBe('12,5 ha × 2.000 kg/ha × 6,50 €/kg');
    expect(calculationText({ cropType: 'SILAGE_MAIZE', quantity: '400', price: '30' })).toBe(
      '400 m³ × 30,00 €/m³',
    );
    expect(calculationText({ cropType: 'CLEARANCE_WORK' })).toBeUndefined();
  });
});

describe('Anteil der Aufräumarbeiten (014 US2, SC-003)', () => {
  it('gibt innerhalb der Spanne einschließlich der Grenzen keinen Hinweis', () => {
    expect(clearanceShareHint('100000', '7500', '7.5', '30')).toBeUndefined();
    expect(clearanceShareHint('100000', '30000', '7.5', '30')).toBeUndefined();
    expect(clearanceShareHint('100000', '10000', '7.5', '30')).toBeUndefined();
  });

  it('weist einen Cent daneben hin', () => {
    expect(clearanceShareHint('100000', '7499.99', '7.5', '30')).toBe(
      'Aufräumarbeiten in der Regel zwischen 7,5 % und 30 %; aktuell 7,5 % der Erntewerte.',
    );
    expect(clearanceShareHint('100000', '30000.01', '7.5', '30')).toContain('aktuell 30,0 %');
    expect(clearanceShareHint('100000', '5000', '7.5', '30')).toBe(
      'Aufräumarbeiten in der Regel zwischen 7,5 % und 30 %; aktuell 5,0 % der Erntewerte.',
    );
    expect(clearanceShareHint('100000', '35000', '10', '25')).toContain('aktuell 35,0 %');
  });

  it('Summe 1 = 0 € ohne Hinweis, ohne Aufräumarbeiten mit Hinweis', () => {
    expect(clearanceShareHint('0', '0', '7.5', '30')).toBeUndefined();
    expect(clearanceShareHint('100000', '0', '7.5', '30')).toContain('aktuell 0,0 %');
  });
});
