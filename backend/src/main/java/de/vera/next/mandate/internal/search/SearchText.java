package de.vera.next.mandate.internal.search;

import de.vera.next.mandate.internal.validation.MandateInputValidator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Normalization of search terms and texts (026 FR-003, FR-004; research R3): both sides are treated
 * alike, so case, umlauts and accents do not matter. Texts are compared with {@code contains} only,
 * so no character of a term acts as a placeholder or command (FR-005).
 */
public final class SearchText {

  /** Fewest characters of a term. */
  static final int MIN_LENGTH = 2;

  /** Most characters of a term. */
  static final int MAX_LENGTH = 100;

  /** First character that is not ASCII. */
  private static final char NON_ASCII = 0x80;

  /** Utility class. */
  private SearchText() {}

  /**
   * Checks a term (026 FR-005, 028 FR-003).
   *
   * @param term the term without outer spaces
   * @return the error code, or null if allowed
   */
  public static @Nullable String problem(String term) {
    int length = term.codePointCount(0, term.length());
    if (length > MAX_LENGTH) {
      return "TOO_LONG";
    }
    if (length < MIN_LENGTH) {
      return "TOO_SHORT";
    }
    boolean allowed =
        term.codePoints().allMatch(c -> c == ' ' || MandateInputValidator.allowed(c, false));
    // The words decide, so a term always has at least one to compare.
    return allowed && !words(term).isEmpty() ? null : "INVALID_CHARACTERS";
  }

  /**
   * Normalizes a text: compatibility forms unified, lower case, ä/ö/ü/ß written out, other accents
   * removed.
   *
   * @param text the text
   * @return the normalized text
   */
  public static String normalize(String text) {
    if (isAscii(text)) {
      return text.toLowerCase(Locale.ROOT);
    }
    String lower = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    String written =
        lower.replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss");
    String split = Normalizer.normalize(written, Normalizer.Form.NFD);
    StringBuilder result = new StringBuilder(split.length());
    split
        .codePoints()
        .filter(c -> Character.getType(c) != Character.NON_SPACING_MARK)
        .forEach(result::appendCodePoint);
    return result.toString();
  }

  /**
   * Removes the separators of registration plates and serial numbers from a normalized text.
   *
   * @param normalized the normalized text
   * @return the text without spaces, hyphens, points and slashes
   */
  public static String compact(String normalized) {
    StringBuilder result = new StringBuilder(normalized.length());
    normalized.codePoints().filter(c -> !isSeparator(c)).forEach(result::appendCodePoint);
    return result.toString();
  }

  /**
   * Splits a search term into its words; words without letter and digit are dropped.
   *
   * @param term the term as entered
   * @return the words
   */
  public static List<Word> words(String term) {
    List<Word> words = new ArrayList<>();
    for (String part : normalize(term).split("\\s+", -1)) {
      if (hasLetterOrDigit(part)) {
        words.add(new Word(part, compact(part)));
      }
    }
    return List.copyOf(words);
  }

  /**
   * Tells whether a text has a letter or digit.
   *
   * @param text the text
   * @return true with at least one
   */
  public static boolean hasLetterOrDigit(String text) {
    return text.codePoints().anyMatch(Character::isLetterOrDigit);
  }

  /**
   * Whether the text has only ASCII characters, the usual case; it needs no Unicode handling.
   *
   * @param text the text
   * @return true if all characters are ASCII
   */
  private static boolean isAscii(String text) {
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) >= NON_ASCII) {
        return false;
      }
    }
    return true;
  }

  /**
   * Whether a character only separates parts of an identifier.
   *
   * @param codePoint the character
   * @return true for spaces, hyphens, points and slashes
   */
  private static boolean isSeparator(int codePoint) {
    return Character.isWhitespace(codePoint)
        || Character.getType(codePoint) == Character.DASH_PUNCTUATION
        || codePoint == '.'
        || codePoint == '/';
  }

  /**
   * One word of a search term.
   *
   * @param text the normalized word
   * @param compact the word without separators, for identifiers
   */
  public record Word(String text, String compact) {

    /**
     * Tells whether a text contains the word.
     *
     * @param normalized the normalized text
     * @return true if it does
     */
    public boolean in(String normalized) {
      return normalized.contains(text);
    }

    /**
     * Tells whether an identifier contains the word, separators disregarded (FR-004).
     *
     * @param normalized the normalized identifier
     * @return true if it does
     */
    boolean inIdentifier(String normalized) {
      return in(normalized) || SearchText.compact(normalized).contains(compact);
    }

    /**
     * Hides the word, because a search term must not reach logs (FR-016).
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Word[]";
    }
  }
}
