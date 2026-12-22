import { describe, expect, it } from 'vitest';
import {
  belongsToSingleItems,
  defaultFirstDepreciation,
  germanPercent,
  isSingleItem,
  versionStart,
} from './singleItem';
import type { SingleItemRules } from './singleItemRulesApi';

const RULES: SingleItemRules = {
  valueLimit: '50000.00',
  outsideSharePercent: '50',
  depreciationPercent: '10',
  floor: '50000.00',
};

describe('Einzelstück über der Wertgrenze (019)', () => {
  it('gilt im Toten Inventar über der Wertgrenze, nicht bei Erntewerten oder ohne Regeln', () => {
    expect(isSingleItem(RULES, 'deadStockSingleItems', 'GENERAL', '50000.01')).toBe(true);
    expect(isSingleItem(RULES, 'deadStock', 'MACHINE', '140000.00')).toBe(true);
    expect(isSingleItem(RULES, 'deadStockCommercial', 'VEHICLE', '60000.00')).toBe(true);
    expect(isSingleItem(RULES, 'deadStockSingleItems', 'GENERAL', '50000.00')).toBe(false);
    expect(isSingleItem(RULES, 'livestock', 'GENERAL', '140000.00')).toBe(false);
    expect(isSingleItem(RULES, 'harvestValue', 'HARVEST', '140000.00')).toBe(false);
    expect(isSingleItem(undefined, 'deadStockSingleItems', 'GENERAL', '140000.00')).toBe(false);
    expect(isSingleItem(RULES, 'deadStockSingleItems', 'GENERAL', undefined)).toBe(false);
  });

  it('nimmt die Wertgrenze aus den Regeln', () => {
    const higher = { ...RULES, valueLimit: '80000.00' };
    expect(isSingleItem(higher, 'deadStockSingleItems', 'GENERAL', '70000.00')).toBe(false);
  });

  it('belegt die erste Abschreibung mit dem 01.01. nach „gültig ab“ vor', () => {
    expect(defaultFirstDepreciation('2021-01-01')).toBe('2022-01-01');
    expect(defaultFirstDepreciation('2026-07-15')).toBe('2027-01-01');
  });

  it('meldet „gehört nach 2c“ nur in 2a/2b mit einer zutreffenden Bedingung', () => {
    expect(belongsToSingleItems('deadStock', true, false, false)).toBe(true);
    expect(belongsToSingleItems('deadStockCommercial', false, false, true)).toBe(true);
    expect(belongsToSingleItems('deadStock', false, false, false)).toBe(false);
    expect(belongsToSingleItems('deadStockSingleItems', true, true, true)).toBe(false);
  });

  it('schreibt Prozentwerte deutsch', () => {
    expect(germanPercent('7.5')).toBe('7,5');
    expect(germanPercent('50')).toBe('50');
  });

  it('beginnt eine spätere Version frühestens heute (020 research R11)', () => {
    const today = new Date(2026, 10, 29);
    const content = { validFrom: '2020-03-01' };
    expect(versionStart({ content }, today)).toBe('2020-03-01');
    expect(versionStart({ content, openVersion: { number: 1 } }, today)).toBe('2020-03-01');
    expect(versionStart({ content, openVersion: { number: 2 } }, today)).toBe('2026-11-29');
    expect(
      defaultFirstDepreciation(versionStart({ content, openVersion: { number: 2 } }, today)),
    ).toBe('2027-01-01');
  });
});
