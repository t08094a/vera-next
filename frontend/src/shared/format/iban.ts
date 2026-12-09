/**
 * IBAN in forms (contracts/ui.md: Formulare). Grouping spaces are for reading only; the server
 * receives the IBAN without spaces in upper case and checks it (research R10). Since 007 the form
 * checks with the same rules per SEPA country as the server (007 FR-002, research R2); the server
 * stays authoritative.
 */
import { IBAN_RULES } from './ibanRules.generated';
import type { BbanSegment } from './ibanRuleTypes';

/** Any kind of white space, including tabs and non-breaking spaces. */
const WHITE_SPACE = /\s+/gu;

/** Length of a display group. */
const GROUP_SIZE = 4;

/**
 * Prepares a typed IBAN for sending.
 *
 * @param input the text of the field
 * @returns the IBAN without white space, in upper case
 */
export function normalizeIban(input: string): string {
  return input.replace(WHITE_SPACE, '').toUpperCase();
}

/**
 * Groups an IBAN in blocks of four characters for display.
 *
 * @param iban the IBAN in any spacing
 * @returns the grouped IBAN
 */
export function formatIban(iban: string): string {
  const normalized = normalizeIban(iban);
  const groups: string[] = [];
  for (let start = 0; start < normalized.length; start += GROUP_SIZE) {
    groups.push(normalized.slice(start, start + GROUP_SIZE));
  }
  return groups.join(' ');
}

/** Error codes of an IBAN, in the order of the checks (007 data-model). */
export type IbanViolation =
  | 'INVALID_CHARACTERS'
  | 'COUNTRY_NOT_ALLOWED'
  | 'INVALID_LENGTH'
  | 'INVALID_STRUCTURE'
  | 'INVALID_CHECKSUM';

/** Result of {@link checkIban}. */
export type IbanCheck =
  | { readonly valid: true; readonly country: string }
  | {
      readonly valid: false;
      readonly code: IbanViolation;
      /** Country code, if known. */
      readonly country?: string;
      /** Length of the IBANs of the country, if known. */
      readonly expectedLength?: number;
      /** Length of the typed IBAN without spaces. */
      readonly actualLength: number;
    };

/** Longest IBAN of ISO 13616. */
const MAX_LENGTH = 34;

/** Length of the country code. */
const COUNTRY_LENGTH = 2;

/** Length of country code and check digits. */
const PREFIX_LENGTH = 4;

/** Characters of a normalised IBAN. */
const LETTERS_AND_DIGITS = /^[A-Z0-9]*$/u;

/** Characters allowed by each kind of segment. */
const SEGMENT_PATTERN: Readonly<Record<BbanSegment['kind'], string>> = {
  n: '[0-9]',
  a: '[A-Z]',
  c: '[A-Z0-9]',
};

/** Modulus of ISO 13616. */
const MODULUS = 97;

/**
 * Checks an IBAN with the rules of the server (007 FR-001 to FR-004). White space and case are
 * normalised first, as before sending; nothing else is changed or corrected.
 *
 * @param input the text of the field
 * @returns valid with the country, or the first violated rule with what a message needs
 */
export function checkIban(input: string): IbanCheck {
  const iban = normalizeIban(input);
  const actualLength = iban.length;
  if (actualLength > MAX_LENGTH || !LETTERS_AND_DIGITS.test(iban)) {
    return { valid: false, code: 'INVALID_CHARACTERS', actualLength };
  }
  const country = iban.slice(0, COUNTRY_LENGTH);
  const rule = actualLength < COUNTRY_LENGTH ? undefined : IBAN_RULES[country];
  if (rule === undefined) {
    return { valid: false, code: 'COUNTRY_NOT_ALLOWED', actualLength };
  }
  const known = { country, expectedLength: rule.length, actualLength };
  if (actualLength !== rule.length) {
    return { valid: false, code: 'INVALID_LENGTH', ...known };
  }
  const structure = new RegExp(
    `^[0-9]{2}${rule.bban.map((s) => `${SEGMENT_PATTERN[s.kind]}{${String(s.length)}}`).join('')}$`,
    'u',
  );
  if (!structure.test(iban.slice(COUNTRY_LENGTH))) {
    return { valid: false, code: 'INVALID_STRUCTURE', ...known };
  }
  if (remainder(iban) !== 1) {
    return { valid: false, code: 'INVALID_CHECKSUM', ...known };
  }
  return { valid: true, country };
}

/**
 * Computes the ISO 13616 remainder digit by digit, so no big numbers are needed.
 *
 * @param iban a structurally valid IBAN
 * @returns the remainder mod 97
 */
function remainder(iban: string): number {
  const rearranged = iban.slice(PREFIX_LENGTH) + iban.slice(0, PREFIX_LENGTH);
  let rest = 0;
  for (const character of rearranged) {
    const value = Number.parseInt(character, 36);
    rest = (rest * (value >= 10 ? 100 : 10) + value) % MODULUS;
  }
  return rest;
}

/** Text and caret of the IBAN field after formatting. */
export interface FormattedIbanInput {
  readonly value: string;
  readonly caret: number;
}

/**
 * Groups a typed IBAN in blocks of four while keeping the caret behind the same character, so
 * typing in the middle does not make the caret jump (007 FR-005, research R11).
 *
 * @param value the text of the field
 * @param caret the caret position in that text
 * @returns the grouped text and the caret position in it
 */
export function formatIbanInput(value: string, caret: number): FormattedIbanInput {
  const before = normalizeIban(value.slice(0, caret)).length;
  const formatted = formatIban(value);
  let seen = 0;
  let position = 0;
  while (position < formatted.length && seen < before) {
    if (formatted[position] !== ' ') {
      seen += 1;
    }
    position += 1;
  }
  return { value: formatted, caret: position };
}
