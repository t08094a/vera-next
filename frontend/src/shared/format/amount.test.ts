/**
 * Tests of the amount format (tasks.md T033, contracts/ui.md: Formulare).
 */
import { describe, expect, it } from 'vitest';
import { formatAmount, parseAmount } from './amount';

describe('parseAmount', () => {
  it.each([
    ['0', '0.00'],
    ['5', '5.00'],
    ['1234', '1234.00'],
    ['1234,5', '1234.50'],
    ['1234,50', '1234.50'],
    ['1.234,50', '1234.50'],
    ['1.234', '1234.00'],
    ['12.345.678,09', '12345678.09'],
    ['  1.234,50  ', '1234.50'],
    ['007', '7.00'],
  ])('liest „%s“ als %s', (input, expected) => {
    expect(parseAmount(input)).toEqual({ ok: true, value: expected });
  });

  it.each([
    ['12.5', 'AMBIGUOUS'],
    ['1,234.50', 'AMBIGUOUS'],
    ['1.23,4', 'AMBIGUOUS'],
    ['1234.50', 'AMBIGUOUS'],
    ['1.2345', 'AMBIGUOUS'],
    ['1,234', 'INVALID'],
    ['', 'REQUIRED'],
    ['   ', 'REQUIRED'],
    ['-5', 'INVALID'],
    ['1e3', 'INVALID'],
    ['12,3,4', 'INVALID'],
    ['abc', 'INVALID'],
    [',5', 'INVALID'],
    ['5,', 'INVALID'],
  ])('weist „%s“ ab (%s)', (input, error) => {
    expect(parseAmount(input)).toEqual({ ok: false, error });
  });

  it('rechnet ohne Gleitkommazahl, auch bei sehr großen Beträgen', () => {
    expect(parseAmount('9.007.199.254.740.993,01')).toEqual({
      ok: true,
      value: '9007199254740993.01',
    });
  });
});

describe('formatAmount', () => {
  it.each([
    ['0.00', '0,00'],
    ['5', '5,00'],
    ['1234.5', '1.234,50'],
    ['1234.50', '1.234,50'],
    ['12345678.09', '12.345.678,09'],
    ['9007199254740993.01', '9.007.199.254.740.993,01'],
  ])('zeigt %s als „%s“', (input, expected) => {
    expect(formatAmount(input)).toBe(expected);
  });

  it('weist Werte ab, die nicht aus der Schnittstelle stammen können', () => {
    expect(() => formatAmount('1,5')).toThrow(RangeError);
    expect(() => formatAmount('1.234')).toThrow(RangeError);
  });
});
