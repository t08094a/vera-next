/**
 * Tests of the check limits of the single values (013 FR-001 to FR-009, SC-001, SC-002; same cap
 * cases as backend ClearanceCapTest).
 */
import { describe, expect, it } from 'vitest';
import {
  cappedHint,
  clearanceCap,
  formatPercent,
  precautionarySuggestion,
  sumLimitHints,
  type ApiSums,
} from './sumLimits';

/**
 * Sums with the other sums split over harvest value and livestock.
 *
 * @param others the sums 1 to 4 except precaution, fire brigade and clearance
 * @param precaution Vorsorge
 * @param fire Feuerwehrkosten
 * @param clearance Aufräumungs- und Rettungskosten
 * @returns the sums in API format
 */
function sums(others: string, precaution: string, fire: string, clearance: string): ApiSums {
  return {
    harvestValue: others,
    deadStock: '0.00',
    deadStockCommercial: '0.00',
    deadStockSingleItems: '0.00',
    livestock: '0.00',
    householdContents: '0.00',
    precautionaryCover: precaution,
    fireBrigadeCosts: fire,
    clearanceAndSalvageCosts: clearance,
  };
}

describe('clearanceCap', () => {
  it.each([
    ['850000.00', '15', '150000.00'],
    ['850100.00', '15', '150017.64'],
    ['880000.00', '12', '120000.00'],
    ['100.00', '12.5', '14.28'],
    ['0.00', '15', '0.00'],
    ['0.01', '50', '0.01'],
  ])('others %s at %s %% give %s, rounded down', (others, percent, expected) => {
    expect(clearanceCap(sums(others, '0', '0', '999999'), percent)).toBe(expected);
  });

  it('is undefined while a sum is unreadable', () => {
    expect(clearanceCap({ ...sums('1', '0', '0', '0'), livestock: undefined }, '15')).toBe(
      undefined,
    );
  });
});

describe('sumLimitHints', () => {
  it('names a precaution over 20 % with the share (US1 scenario 1)', () => {
    // 800,000 others (incl. fire and clearance) + 250,000 = 1,050,000 -> 23.8 %
    const hints = sumLimitHints(sums('700000.00', '250000.00', '20000.00', '80000.00'), '15');
    expect(hints.precautionaryCover).toBe(
      'Über 20 %: Die Vorsorge beträgt 23,8 % der Gesamtsumme.',
    );
  });

  it('says nothing at exactly 20 % and one cent below; one cent above is over', () => {
    // total 1,000,000.00, precaution 200,000.00 = 20 %
    const at = sums('710000.00', '200000.00', '10000.00', '80000.00');
    expect(sumLimitHints(at, '15').precautionaryCover).toBeUndefined();
    const above = sums('709999.99', '200000.01', '10000.00', '80000.00');
    expect(sumLimitHints(above, '15').precautionaryCover).toContain('Über 20 %');
  });

  it('names fire brigade costs below 5,000 €, also 0 €, not at 5,000 €', () => {
    expect(sumLimitHints(sums('1000.00', '0', '0.00', '100'), '15').fireBrigadeCosts).toBe(
      'In der Regel mindestens 5.000 €.',
    );
    expect(sumLimitHints(sums('1000.00', '0', '4999.99', '100'), '15').fireBrigadeCosts).toBe(
      'In der Regel mindestens 5.000 €.',
    );
    expect(
      sumLimitHints(sums('1000.00', '0', '5000.00', '1000'), '15').fireBrigadeCosts,
    ).toBeUndefined();
  });

  it('names clearance below 7.5 % with the share; not at exactly 7.5 %', () => {
    // total 1,000,000; clearance 52,000 -> 5.2 %
    const low = sums('900000.00', '43000.00', '5000.00', '52000.00');
    expect(sumLimitHints(low, '15').clearanceAndSalvageCosts).toBe(
      'In der Regel zwischen 7,5 % und 15,0 % (Höchstanteil); aktuell 5,2 % der Gesamtsumme.',
    );
    const exact = sums('900000.00', '20000.00', '5000.00', '75000.00');
    expect(sumLimitHints(exact, '15').clearanceAndSalvageCosts).toBeUndefined();
    const below = sums('900000.01', '20000.00', '5000.00', '74999.99');
    expect(sumLimitHints(below, undefined).clearanceAndSalvageCosts).toBe(
      'In der Regel mindestens 7,5 %; aktuell 7,5 % der Gesamtsumme.',
    );
  });

  it('names clearance above the highest amount', () => {
    const above = sums('850000.00', '0', '5000.00', '160000.00');
    // others 855,000 -> cap 150,882.35
    expect(sumLimitHints(above, '15').clearanceAndSalvageCosts).toBe(
      'Über dem Höchstbetrag von 150.882,35 € (15,0 %); beim nächsten Bearbeiten wird er eingesetzt.',
    );
  });

  it('shows only the fire brigade hint while the total is 0 €', () => {
    expect(sumLimitHints(sums('0', '0', '0', '0'), '15')).toEqual({
      fireBrigadeCosts: 'In der Regel mindestens 5.000 €.',
    });
  });

  it('says nothing for sums inside all limits', () => {
    expect(sumLimitHints(sums('760000.00', '150000.00', '10000.00', '80000.00'), '15')).toEqual({});
  });
});

describe('cappedHint', () => {
  it('names share and highest amount', () => {
    expect(cappedHint('150000.00', '15')).toBe(
      'Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 150.000,00 € eingesetzt.',
    );
  });
});

describe('precautionarySuggestion', () => {
  it('gives 15 % of a total rounded up to full 1,000 € (US2)', () => {
    expect(precautionarySuggestion(sums('850000.00', '0', '0', '0'))).toEqual({
      precaution: '150000.00',
      total: '1000000.00',
    });
    expect(precautionarySuggestion(sums('850000.00', '999', '50.00', '50.00'))).toEqual({
      precaution: '150900.00',
      total: '1001000.00',
    });
  });

  it('offers nothing without other sums or with an unreadable one', () => {
    expect(precautionarySuggestion(sums('0', '5', '0', '0'))).toBeUndefined();
    expect(
      precautionarySuggestion({ ...sums('1', '0', '0', '0'), deadStock: undefined }),
    ).toBeUndefined();
  });
});

describe('formatPercent', () => {
  it('rounds to one decimal half up', () => {
    expect(formatPercent(238095n, 1000000n)).toBe('23,8');
    expect(formatPercent(75n, 1000n)).toBe('7,5');
    expect(formatPercent(1n, 3n)).toBe('33,3');
    expect(formatPercent(2n, 3n)).toBe('66,7');
  });
});
