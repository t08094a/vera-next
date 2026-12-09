/**
 * Types of the generated IBAN rules (007 data-model, Länderregel; research R2).
 */

/** One run of characters of a BBAN: n digits, a upper case letters, c both. */
export interface BbanSegment {
  readonly kind: 'n' | 'a' | 'c';
  readonly length: number;
}

/** IBAN rule of one country. */
export interface CountryRule {
  /** Total length of the IBAN. */
  readonly length: number;
  /** Segments of the country specific part in order. */
  readonly bban: readonly BbanSegment[];
}
