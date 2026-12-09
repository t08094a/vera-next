// @vitest-environment node
/**
 * The form judges IBANs like the server: both read the same cases (007 FR-002, SC-001, research
 * R2).
 */
import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import { checkIban } from './iban';

/** One case of `cases.json`. */
interface SharedCase {
  readonly iban: string;
  readonly expected: string | null;
  readonly note: string;
}

const CASES = (
  JSON.parse(
    readFileSync(
      new URL('../../../../backend/src/test/resources/iban/cases.json', import.meta.url),
      'utf8',
    ),
  ) as { cases: SharedCase[] }
).cases;

/**
 * Result of the form for a case: null if valid, else the code.
 *
 * @param iban the IBAN of the case
 * @returns the code or null
 */
function judge(iban: string): string | null {
  const result = checkIban(iban);
  return result.valid ? null : result.code;
}

describe('checkIban', () => {
  it.each(
    CASES.filter(
      // The form removes white space and upper-cases before checking (001 research R10), the
      // server does not; these two cases differ on purpose.
      (testCase) => !/Leerzeichen|Kleinbuchstaben/u.test(testCase.note),
    ),
  )('$note', ({ iban, expected }) => {
    expect(judge(iban)).toBe(expected);
  });

  it('entfernt Leerräume und schreibt groß, korrigiert aber nichts', () => {
    expect(checkIban('de89 3704 0044 0532 0130 00')).toEqual({ valid: true, country: 'DE' });
    expect(judge('DE89 3704 0044 0532 0130 01')).toBe('INVALID_CHECKSUM');
  });

  it('nennt Land und Längen für die Meldung', () => {
    expect(checkIban('DE89 3704 0044 0532 0130 0')).toEqual({
      valid: false,
      code: 'INVALID_LENGTH',
      country: 'DE',
      expectedLength: 22,
      actualLength: 21,
    });
  });
});
