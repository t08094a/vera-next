/* Generated from backend/src/main/resources/iban/sepa-countries.json by
 * scripts/generate-iban-rules.mjs. Do not edit; run `npm run generate:iban`. */

import type { CountryRule } from './ibanRuleTypes';

/** IBAN rules of the SEPA countries by country code. */
export const IBAN_RULES: Readonly<Record<string, CountryRule>> = {
  AD: {
    length: 24,
    bban: [
      { kind: 'n', length: 4 },
      { kind: 'n', length: 4 },
      { kind: 'c', length: 12 },
    ],
  },
  AL: {
    length: 28,
    bban: [
      { kind: 'n', length: 8 },
      { kind: 'c', length: 16 },
    ],
  },
  AT: { length: 20, bban: [{ kind: 'n', length: 16 }] },
  BE: { length: 16, bban: [{ kind: 'n', length: 12 }] },
  BG: {
    length: 22,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'n', length: 6 },
      { kind: 'c', length: 8 },
    ],
  },
  CH: {
    length: 21,
    bban: [
      { kind: 'n', length: 5 },
      { kind: 'c', length: 12 },
    ],
  },
  CY: {
    length: 28,
    bban: [
      { kind: 'n', length: 8 },
      { kind: 'c', length: 16 },
    ],
  },
  CZ: { length: 24, bban: [{ kind: 'n', length: 20 }] },
  DE: { length: 22, bban: [{ kind: 'n', length: 18 }] },
  DK: { length: 18, bban: [{ kind: 'n', length: 14 }] },
  EE: { length: 20, bban: [{ kind: 'n', length: 16 }] },
  ES: { length: 24, bban: [{ kind: 'n', length: 20 }] },
  FI: { length: 18, bban: [{ kind: 'n', length: 14 }] },
  FR: {
    length: 27,
    bban: [
      { kind: 'n', length: 10 },
      { kind: 'c', length: 11 },
      { kind: 'n', length: 2 },
    ],
  },
  GB: {
    length: 22,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'n', length: 14 },
    ],
  },
  GI: {
    length: 23,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'c', length: 15 },
    ],
  },
  GR: {
    length: 27,
    bban: [
      { kind: 'n', length: 7 },
      { kind: 'c', length: 16 },
    ],
  },
  HR: { length: 21, bban: [{ kind: 'n', length: 17 }] },
  HU: { length: 28, bban: [{ kind: 'n', length: 24 }] },
  IE: {
    length: 22,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'n', length: 14 },
    ],
  },
  IS: { length: 26, bban: [{ kind: 'n', length: 22 }] },
  IT: {
    length: 27,
    bban: [
      { kind: 'a', length: 1 },
      { kind: 'n', length: 10 },
      { kind: 'c', length: 12 },
    ],
  },
  LI: {
    length: 21,
    bban: [
      { kind: 'n', length: 5 },
      { kind: 'c', length: 12 },
    ],
  },
  LT: { length: 20, bban: [{ kind: 'n', length: 16 }] },
  LU: {
    length: 20,
    bban: [
      { kind: 'n', length: 3 },
      { kind: 'c', length: 13 },
    ],
  },
  LV: {
    length: 21,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'c', length: 13 },
    ],
  },
  MC: {
    length: 27,
    bban: [
      { kind: 'n', length: 10 },
      { kind: 'c', length: 11 },
      { kind: 'n', length: 2 },
    ],
  },
  MD: { length: 24, bban: [{ kind: 'c', length: 20 }] },
  ME: { length: 22, bban: [{ kind: 'n', length: 18 }] },
  MK: {
    length: 19,
    bban: [
      { kind: 'n', length: 3 },
      { kind: 'c', length: 10 },
      { kind: 'n', length: 2 },
    ],
  },
  MT: {
    length: 31,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'n', length: 5 },
      { kind: 'c', length: 18 },
    ],
  },
  NL: {
    length: 18,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'n', length: 10 },
    ],
  },
  NO: { length: 15, bban: [{ kind: 'n', length: 11 }] },
  PL: { length: 28, bban: [{ kind: 'n', length: 24 }] },
  PT: { length: 25, bban: [{ kind: 'n', length: 21 }] },
  RO: {
    length: 24,
    bban: [
      { kind: 'a', length: 4 },
      { kind: 'c', length: 16 },
    ],
  },
  RS: { length: 22, bban: [{ kind: 'n', length: 18 }] },
  SE: { length: 24, bban: [{ kind: 'n', length: 20 }] },
  SI: { length: 19, bban: [{ kind: 'n', length: 15 }] },
  SK: { length: 24, bban: [{ kind: 'n', length: 20 }] },
  SM: {
    length: 27,
    bban: [
      { kind: 'a', length: 1 },
      { kind: 'n', length: 10 },
      { kind: 'c', length: 12 },
    ],
  },
  VA: { length: 22, bban: [{ kind: 'n', length: 18 }] },
};
