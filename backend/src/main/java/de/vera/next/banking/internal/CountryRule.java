package de.vera.next.banking.internal;

import java.util.List;

/**
 * IBAN rule of one country: total length and structure of the country specific part (BBAN), as in
 * the IBAN registry (007 data-model, Länderregel).
 *
 * @param country the ISO 3166-1 alpha-2 code
 * @param length the total length of the IBAN
 * @param bban the segments of the BBAN in order
 */
public record CountryRule(String country, int length, List<Segment> bban) {

  /**
   * Creates the rule with an unmodifiable copy of the segments.
   *
   * @param country the country code
   * @param length the total length
   * @param bban the segments
   */
  public CountryRule {
    bban = List.copyOf(bban);
  }

  /**
   * Tells whether a BBAN has the structure of this country. The length must already match.
   *
   * @param bban the IBAN without country code and check digits
   * @return true if every character fits its segment
   */
  public boolean matchesBban(String bban) {
    int position = 0;
    for (Segment segment : this.bban) {
      for (int i = 0; i < segment.length(); i++) {
        if (position >= bban.length() || !segment.kind().allows(bban.charAt(position))) {
          return false;
        }
        position++;
      }
    }
    return position == bban.length();
  }

  /**
   * A run of characters of one kind.
   *
   * @param kind the allowed characters
   * @param length the number of characters
   */
  public record Segment(Kind kind, int length) {}

  /** Allowed characters of a segment; the codes are those of the IBAN registry. */
  public enum Kind {
    /** Digits, code {@code n}. */
    DIGITS("n"),
    /** Upper case letters, code {@code a}. */
    LETTERS("a"),
    /** Digits or upper case letters, code {@code c}. */
    LETTERS_OR_DIGITS("c");

    /** Code of the IBAN registry. */
    private final String code;

    /**
     * Creates a kind.
     *
     * @param code the code of the IBAN registry
     */
    Kind(String code) {
      this.code = code;
    }

    /**
     * Finds the kind of a registry code.
     *
     * @param code {@code n}, {@code a} or {@code c}
     * @return the kind
     * @throws IllegalArgumentException for any other code
     */
    public static Kind ofCode(String code) {
      for (Kind kind : values()) {
        if (kind.code.equals(code)) {
          return kind;
        }
      }
      throw new IllegalArgumentException("Unknown BBAN kind");
    }

    /**
     * Tells whether a character is allowed.
     *
     * @param ch the character
     * @return true if allowed
     */
    boolean allows(char ch) {
      boolean digit = ch >= '0' && ch <= '9';
      boolean letter = ch >= 'A' && ch <= 'Z';
      return switch (this) {
        case DIGITS -> digit;
        case LETTERS -> letter;
        case LETTERS_OR_DIGITS -> digit || letter;
      };
    }
  }
}
