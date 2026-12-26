/**
 * Normalization of terms and texts as `SearchText` on the server (026 FR-003, FR-004; 029 research
 * R2). Both sides must give the same result; `search-cases.json` is applied to both.
 *
 * Only `includes` compares, so no character of a term acts as a placeholder or command (029 FR-003).
 */

/** White space that separates words; the server knows only the ASCII ones, unlike `\s` here. */
const WORD_SEPARATOR = /[ \t\n\v\f\r]+/;

/** Characters that only separate the parts of an identifier: spaces, dashes, points, slashes. */
// eslint-disable-next-line no-control-regex -- the server counts these control characters as space
const IDENTIFIER_SEPARATORS = /[\p{Z}\t-\r\x1c-\x1f\p{Pd}./]/gu;

/** A letter or decimal digit, as `Character.isLetterOrDigit` on the server. */
const LETTER_OR_DIGIT = /[\p{L}\p{Nd}]/u;

/** One word of a term. */
export interface Word {
  /** The normalized word. */
  readonly text: string;
  /** The word without separators, for identifiers. */
  readonly compact: string;
}

/**
 * Normalizes a text: compatibility forms unified, lower case, ä/ö/ü/ß written out, other accents
 * removed.
 *
 * @param text the text
 * @returns the normalized text
 */
export function normalize(text: string): string {
  return text
    .normalize('NFKC')
    .toLowerCase()
    .replaceAll('ä', 'ae')
    .replaceAll('ö', 'oe')
    .replaceAll('ü', 'ue')
    .replaceAll('ß', 'ss')
    .normalize('NFD')
    .replace(/\p{Mn}/gu, '');
}

/**
 * Removes the separators of registration plates and serial numbers.
 *
 * @param normalized the normalized text
 * @returns the text without spaces, hyphens, points and slashes
 */
export function compact(normalized: string): string {
  return normalized.replace(IDENTIFIER_SEPARATORS, '');
}

/**
 * Splits a term into its words; words without letter and digit are dropped.
 *
 * @param term the term as entered
 * @returns the words
 */
export function words(term: string): readonly Word[] {
  return normalize(term)
    .split(WORD_SEPARATOR)
    .filter((part) => LETTER_OR_DIGIT.test(part))
    .map((part) => ({ text: part, compact: compact(part) }));
}
