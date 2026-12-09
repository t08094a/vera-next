package de.vera.next.banking;

/**
 * Why an IBAN is refused (007 data-model, IBAN-Prüfung). The order of the constants is the order
 * of the checks; the first failing check is reported. The names are the error codes of the API.
 */
public enum IbanViolation {
  /** A character other than A–Z and 0–9, or more than 34 characters. */
  INVALID_CHARACTERS,
  /** Fewer than two characters, or a country outside the SEPA schemes. */
  COUNTRY_NOT_ALLOWED,
  /** The length differs from the length of the country. */
  INVALID_LENGTH,
  /** The check digits are not digits, or the country specific part has the wrong structure. */
  INVALID_STRUCTURE,
  /** The check digits are wrong (ISO 13616, mod 97). */
  INVALID_CHECKSUM
}
