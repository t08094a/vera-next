package de.vera.next.contribution.internal;

import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * Text in the SEPA basic character set (009 FR-022; research R3).
 *
 * <p>Allowed are {@code a-z A-Z 0-9 / - ? : ( ) . , ' +} and the space. German umlauts and ß are
 * written out (ä → ae, ß → ss), accents are removed after canonical decomposition, every other
 * character becomes a space. Runs of spaces become one, the result is trimmed and cut to the
 * maximum length.
 */
public final class SepaText {

  /** Characters outside the basic set. */
  private static final Pattern OUTSIDE = Pattern.compile("[^a-zA-Z0-9/\\-?:().,'+ ]");

  /** Combining marks left after decomposition. */
  private static final Pattern MARKS = Pattern.compile("\\p{M}+");

  /** Runs of spaces. */
  private static final Pattern SPACES = Pattern.compile(" {2,}");

  /** Utility class. */
  private SepaText() {}

  /**
   * Converts a text into the basic character set.
   *
   * @param text the text
   * @param max the longest result in characters
   * @return the converted text, possibly empty
   */
  public static String of(String text, int max) {
    String written =
        text.replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("Ä", "Ae")
            .replace("Ö", "Oe")
            .replace("Ü", "Ue")
            .replace("ß", "ss")
            .replace("ẞ", "SS");
    String plain = MARKS.matcher(Normalizer.normalize(written, Normalizer.Form.NFD)).replaceAll("");
    String allowed = OUTSIDE.matcher(plain).replaceAll(" ");
    String single = SPACES.matcher(allowed).replaceAll(" ").strip();
    return single.length() <= max ? single : single.substring(0, max).stripTrailing();
  }

  /**
   * Tells whether a text is already in the basic set and short enough, so that {@link #of} leaves
   * it unchanged.
   *
   * @param text the text
   * @param max the longest allowed length
   * @return {@code true} if unchanged
   */
  public static boolean unchanged(String text, int max) {
    return of(text, max).equals(text);
  }
}
