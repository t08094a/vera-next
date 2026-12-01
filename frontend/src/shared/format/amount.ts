/**
 * Amounts in German format (contracts/ui.md: Formulare, research R10).
 *
 * The API carries amounts as decimal strings such as `"1234.50"`. Users type and read them as
 * `1.234,50`. Conversion works on the digits only, never with floating point numbers, and
 * refuses input that could be read in two ways instead of guessing.
 */

/** Why an input is not an amount. */
export type AmountError = 'REQUIRED' | 'INVALID' | 'AMBIGUOUS';

/** Result of reading an input. */
export type AmountResult =
  | { readonly ok: true; readonly value: string }
  | { readonly ok: false; readonly error: AmountError };

/** Digits without grouping, optionally with one or two decimals after a comma. */
const PLAIN = /^(\d+)(?:,(\d{1,2}))?$/;

/** Digits grouped in thousands with dots, optionally with decimals after a comma. */
const GROUPED = /^(\d{1,3}(?:\.\d{3})+)(?:,(\d{1,2}))?$/;

/** Amounts as the API sends them. */
const API_FORMAT = /^(\d+)(?:\.(\d{1,2}))?$/;

/** Characters that only appear in the two German separators and digits. */
const NUMBER_CHARACTERS = /^[\d.,]+$/;

/** Size of a thousands group. */
const GROUP_SIZE = 3;

/**
 * Reads an amount typed by the user.
 *
 * @param input the text of the field
 * @returns the amount in API format with two decimals, or the reason it was refused
 */
export function parseAmount(input: string): AmountResult {
  const text = input.trim();
  if (text === '') {
    return { ok: false, error: 'REQUIRED' };
  }
  const match = PLAIN.exec(text) ?? GROUPED.exec(text);
  if (match !== null) {
    const integer = (match[1] ?? '').replaceAll('.', '');
    return { ok: true, value: `${stripLeadingZeros(integer)}.${(match[2] ?? '').padEnd(2, '0')}` };
  }
  if (NUMBER_CHARACTERS.test(text) && text.includes('.')) {
    return { ok: false, error: 'AMBIGUOUS' };
  }
  return { ok: false, error: 'INVALID' };
}

/**
 * Shows an amount of the API in German format.
 *
 * @param value amount in API format, for example `"1234.5"`
 * @returns the amount with thousands dots and two decimals, for example `"1.234,50"`
 * @throws {RangeError} if the value is not in API format
 */
export function formatAmount(value: string): string {
  const match = API_FORMAT.exec(value);
  if (match === null) {
    throw new RangeError('Not an amount of the API');
  }
  const integer = stripLeadingZeros(match[1] ?? '0');
  const decimals = (match[2] ?? '').padEnd(2, '0');
  return `${groupThousands(integer)},${decimals}`;
}

/**
 * Removes leading zeros but keeps a single zero.
 *
 * @param digits the integer digits
 * @returns the digits without leading zeros
 */
function stripLeadingZeros(digits: string): string {
  const stripped = digits.replace(/^0+/, '');
  return stripped === '' ? '0' : stripped;
}

/**
 * Inserts dots between groups of three digits from the right.
 *
 * @param digits the integer digits
 * @returns the grouped digits
 */
function groupThousands(digits: string): string {
  const groups: string[] = [];
  for (let end = digits.length; end > 0; end -= GROUP_SIZE) {
    groups.unshift(digits.slice(Math.max(0, end - GROUP_SIZE), end));
  }
  return groups.join('.');
}
