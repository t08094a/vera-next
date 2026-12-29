package de.vera.next.annex.internal.document;

import java.nio.charset.Charset;
import java.nio.charset.CharsetEncoder;
import java.util.Set;

/**
 * The characters the standard font of the annexes can show: Windows-1252 (041 research R5). A text
 * of an administrator with others is refused; in details of a mandate they become „?“, as on the
 * insurance certificate (021 research R2).
 */
public final class WinAnsi {

  /** The encoding of the standard font. */
  private static final Charset CHARSET = Charset.forName("windows-1252");

  /** Character types that are invisible, change the direction of writing or break lines. */
  private static final Set<Integer> INVISIBLE =
      Set.of(
          (int) Character.CONTROL,
          (int) Character.FORMAT,
          (int) Character.LINE_SEPARATOR,
          (int) Character.PARAGRAPH_SEPARATOR,
          (int) Character.SURROGATE);

  /** Utility class. */
  private WinAnsi() {}

  /**
   * Whether a text consists of visible characters of the font, blanks and line breaks.
   *
   * @param text the text
   * @return {@code true} if every character can be printed
   */
  public static boolean printableOnly(String text) {
    CharsetEncoder encoder = CHARSET.newEncoder();
    return text.codePoints().allMatch(c -> c == '\n' || shows(encoder, c));
  }

  /**
   * Replaces what cannot be printed by „?“.
   *
   * @param text the text
   * @return the printable text
   */
  static String printable(String text) {
    CharsetEncoder encoder = CHARSET.newEncoder();
    StringBuilder out = new StringBuilder(text.length());
    text.codePoints().forEach(c -> out.appendCodePoint(c == '\n' || shows(encoder, c) ? c : '?'));
    return out.toString();
  }

  /**
   * Whether the font shows a character.
   *
   * @param encoder the encoder
   * @param codePoint the character
   * @return {@code true} if it is visible or a blank
   */
  private static boolean shows(CharsetEncoder encoder, int codePoint) {
    return !INVISIBLE.contains(Character.getType(codePoint))
        && Character.isBmpCodePoint(codePoint)
        && encoder.canEncode((char) codePoint);
  }
}
