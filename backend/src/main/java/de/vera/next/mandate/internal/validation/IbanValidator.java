package de.vera.next.mandate.internal.validation;

import java.math.BigInteger;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Checks an IBAN (data-model.md: MandateContent.bankAccount.iban, research R10).
 *
 * <p>Expects upper case without spaces; the frontend removes grouping spaces before sending. Two
 * letters, two check digits and 11 to 30 letters or digits (15 to 34 characters), German IBANs
 * exactly 22 characters, checksum modulo 97 equal to 1 (ISO 13616).
 */
public final class IbanValidator {

  /** Structure of an IBAN. */
  private static final Pattern FORMAT = Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{11,30}");

  /** Length of a German IBAN. */
  private static final int GERMAN_LENGTH = 22;

  /** Position of the country specific part. */
  private static final int BBAN_START = 4;

  /** Remainder of a valid IBAN. */
  private static final BigInteger VALID_REMAINDER = BigInteger.ONE;

  /** Modulus of ISO 13616. */
  private static final BigInteger MODULUS = BigInteger.valueOf(97);

  /** Offset of letter values: A = 10. */
  private static final int LETTER_OFFSET = 10;

  /** Utility class. */
  private IbanValidator() {}

  /**
   * Checks the IBAN.
   *
   * @param iban the trimmed IBAN
   * @return {@code FORMAT} or {@code INVALID_CHECKSUM}, or empty if valid
   */
  public static Optional<String> check(String iban) {
    if (!FORMAT.matcher(iban).matches()
        || (iban.startsWith("DE") && iban.length() != GERMAN_LENGTH)) {
      return Optional.of("FORMAT");
    }
    String rearranged = iban.substring(BBAN_START) + iban.substring(0, BBAN_START);
    StringBuilder digits = new StringBuilder(rearranged.length() * 2);
    for (int i = 0; i < rearranged.length(); i++) {
      char c = rearranged.charAt(i);
      if (c >= 'A' && c <= 'Z') {
        digits.append(c - 'A' + LETTER_OFFSET);
      } else {
        digits.append(c);
      }
    }
    boolean valid = new BigInteger(digits.toString()).mod(MODULUS).equals(VALID_REMAINDER);
    return valid ? Optional.empty() : Optional.of("INVALID_CHECKSUM");
  }
}
