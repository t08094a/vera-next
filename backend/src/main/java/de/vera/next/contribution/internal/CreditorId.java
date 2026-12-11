package de.vera.next.contribution.internal;

import java.math.BigInteger;
import java.util.regex.Pattern;

/**
 * Checks a SEPA creditor identifier (009 FR-002).
 *
 * <p>Structure after the EPC: country code, two check digits, three characters of a business code
 * that the check ignores, and the national identifier. The check digits follow ISO 7064 MOD 97-10
 * over national identifier, country code and {@code 00}. A German identifier has 18 characters with
 * an eleven-digit national identifier. Only upper-case letters and digits are accepted.
 */
public final class CreditorId {

  /** General structure, at most 35 characters. */
  private static final Pattern GENERAL =
      Pattern.compile("[A-Z]{2}[0-9]{2}[A-Z0-9]{3}[A-Z0-9]{1,28}");

  /** German structure. */
  private static final Pattern GERMAN = Pattern.compile("DE[0-9]{2}[A-Z0-9]{3}[0-9]{11}");

  /** Utility class. */
  private CreditorId() {}

  /**
   * Tells whether a creditor identifier is valid.
   *
   * @param id the identifier
   * @return {@code true} if structure and check digits are right
   */
  public static boolean valid(String id) {
    if (!GENERAL.matcher(id).matches()) {
      return false;
    }
    if (id.startsWith("DE") && !GERMAN.matcher(id).matches()) {
      return false;
    }
    String rearranged = id.substring(7) + id.substring(0, 2) + id.substring(2, 4);
    StringBuilder digits = new StringBuilder();
    for (int index = 0; index < rearranged.length(); index++) {
      char character = rearranged.charAt(index);
      digits.append(
          Character.isDigit(character) ? String.valueOf(character) : (character - 'A' + 10));
    }
    return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
  }
}
