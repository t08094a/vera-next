/**
 * IBAN in forms (contracts/ui.md: Formulare). Grouping spaces are for reading only; the server
 * receives the IBAN without spaces in upper case and checks it (research R10).
 */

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
