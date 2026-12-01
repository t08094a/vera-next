/**
 * Tests of the German date format.
 */
import { describe, expect, it } from 'vitest';
import { formatDate } from './date';

describe('formatDate', () => {
  it('zeigt ISO-Daten als TT.MM.JJJJ ohne Zeitzonenumrechnung', () => {
    expect(formatDate('2026-12-31')).toBe('31.12.2026');
    expect(formatDate('1900-01-01')).toBe('01.01.1900');
  });

  it('weist anderes ab', () => {
    expect(() => formatDate('31.12.2026')).toThrow(RangeError);
  });
});
