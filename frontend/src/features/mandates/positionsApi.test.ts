/**
 * Tests of the measure notation of positions (spec 011 FR-021, FR-022).
 */
import { describe, expect, it } from 'vitest';
import { formatMeasure, parseMeasure } from './positionsApi';

describe('parseMeasure', () => {
  it('liest Komma als Dezimaltrennzeichen und Punkte als Tausender', () => {
    expect(parseMeasure('18,5')).toBe('18.5');
    expect(parseMeasure('1.234,75')).toBe('1234.75');
    expect(parseMeasure('3.000')).toBe('3000');
    expect(parseMeasure(' 3 000 ')).toBe('3000');
    expect(parseMeasure('18.5')).toBe('18.5');
    expect(parseMeasure('')).toBeNull();
  });
});

describe('formatMeasure', () => {
  it('zeigt die Menge deutsch mit Einheitenzeichen', () => {
    expect(formatMeasure({ value: '3000', unit: 'LITRE' })).toBe('3.000 l');
    expect(formatMeasure({ value: '18.5', unit: 'CUBIC_METRE' })).toBe('18,5 m³');
    expect(formatMeasure({ value: '0.125', unit: 'TONNE' })).toBe('0,125 t');
  });
});
