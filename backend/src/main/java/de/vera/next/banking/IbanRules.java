package de.vera.next.banking;

import de.vera.next.banking.internal.CountryRule;
import de.vera.next.banking.internal.CountryRuleTable;
import java.util.Optional;
import java.util.Set;

/**
 * Checks IBANs against the rules of the SEPA countries (007 FR-001 to FR-003, research R1).
 *
 * <p>Assumes an IBAN without white space in upper case; normalising is left to the form (001
 * research R10), so lower case and spaces are refused here. The rules come from one table, {@code
 * iban/sepa-countries.json}, from which the rules of the form are generated (research R2). Results
 * never contain the IBAN, so they can be reported and logged safely (FR-011).
 */
public final class IbanRules {

  /** Longest IBAN of ISO 13616. */
  private static final int MAX_LENGTH = 34;

  /** Length of country code and check digits. */
  private static final int PREFIX_LENGTH = 4;

  /** Length of the country code. */
  private static final int COUNTRY_LENGTH = 2;

  /** Modulus of ISO 13616. */
  private static final int MODULUS = 97;

  /** Shift for appending one decimal digit. */
  private static final int ONE_DIGIT = 10;

  /** Shift for appending a letter, which counts as two decimal digits. */
  private static final int TWO_DIGITS = 100;

  /** Remainder of a valid IBAN. */
  private static final int VALID_REMAINDER = 1;

  /** Value of the letter A in the checksum. */
  private static final int LETTER_OFFSET = 10;

  /** The rules of the SEPA countries, read once. */
  private static final IbanRules SEPA = new IbanRules(CountryRuleTable.sepa());

  /** Rules by country. */
  private final CountryRuleTable table;

  /**
   * Creates rules from a table.
   *
   * @param table the country rules
   */
  private IbanRules(CountryRuleTable table) {
    this.table = table;
  }

  /**
   * Returns the rules of the SEPA countries.
   *
   * @return the rules
   * @throws IllegalStateException if the table is missing or inconsistent (stops the start)
   */
  public static IbanRules sepa() {
    return SEPA;
  }

  /**
   * Checks an IBAN.
   *
   * @param iban the IBAN without white space, in upper case
   * @return the first violated rule, or empty if the IBAN is valid
   */
  public Optional<IbanViolation> check(String iban) {
    if (iban.length() > MAX_LENGTH || !onlyLettersAndDigits(iban)) {
      return Optional.of(IbanViolation.INVALID_CHARACTERS);
    }
    Optional<CountryRule> rule =
        iban.length() < COUNTRY_LENGTH
            ? Optional.empty()
            : table.rule(iban.substring(0, COUNTRY_LENGTH));
    if (rule.isEmpty()) {
      return Optional.of(IbanViolation.COUNTRY_NOT_ALLOWED);
    }
    if (iban.length() != rule.get().length()) {
      return Optional.of(IbanViolation.INVALID_LENGTH);
    }
    if (!isDigit(iban.charAt(COUNTRY_LENGTH))
        || !isDigit(iban.charAt(COUNTRY_LENGTH + 1))
        || !rule.get().matchesBban(iban.substring(PREFIX_LENGTH))) {
      return Optional.of(IbanViolation.INVALID_STRUCTURE);
    }
    return remainder(iban) == VALID_REMAINDER
        ? Optional.empty()
        : Optional.of(IbanViolation.INVALID_CHECKSUM);
  }

  /**
   * Returns the country codes the rules know.
   *
   * @return the country codes
   */
  public Set<String> countries() {
    return table.countries();
  }

  /**
   * Returns the length of the IBANs of a country.
   *
   * @param country the country code
   * @return the length, or empty if the country is not allowed
   */
  public Optional<Integer> lengthOf(String country) {
    return table.rule(country).map(CountryRule::length);
  }

  /**
   * Tells whether a text has only the characters A–Z and 0–9.
   *
   * @param text the text
   * @return true if so
   */
  private static boolean onlyLettersAndDigits(String text) {
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (!isDigit(c) && !isLetter(c)) {
        return false;
      }
    }
    return true;
  }

  /**
   * Computes the ISO 13616 remainder digit by digit, so no big numbers are needed.
   *
   * @param iban a structurally valid IBAN
   * @return the remainder mod 97
   */
  private static int remainder(String iban) {
    String rearranged = iban.substring(PREFIX_LENGTH) + iban.substring(0, PREFIX_LENGTH);
    int remainder = 0;
    for (int i = 0; i < rearranged.length(); i++) {
      char c = rearranged.charAt(i);
      int value = isDigit(c) ? c - '0' : c - 'A' + LETTER_OFFSET;
      int factor = value >= LETTER_OFFSET ? TWO_DIGITS : ONE_DIGIT;
      remainder = (remainder * factor + value) % MODULUS;
    }
    return remainder;
  }

  /**
   * Tells whether a character is an ASCII digit.
   *
   * @param c the character
   * @return true if 0–9
   */
  static boolean isDigit(char c) {
    return c >= '0' && c <= '9';
  }

  /**
   * Tells whether a character is an ASCII upper case letter.
   *
   * @param c the character
   * @return true if A–Z
   */
  static boolean isLetter(char c) {
    return c >= 'A' && c <= 'Z';
  }
}
