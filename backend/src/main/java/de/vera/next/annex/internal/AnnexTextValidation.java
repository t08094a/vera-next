package de.vera.next.annex.internal;

import de.vera.next.annex.internal.document.WinAnsi;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Checks the text of an annex (041 FR-012, plan T-A5, T-A10; data-model.md „Prüfregeln“). Invalid
 * input is refused, never changed; only blanks and empty lines at both ends are dropped. The limits
 * are technical: they keep the request below 64 KB and the document small (research R12).
 */
final class AnnexTextValidation {

  /** Most characters of a text. */
  static final int MAX_LENGTH = 20_000;

  /** Most lines of a text. */
  static final int MAX_LINES = 1_000;

  /** Utility class. */
  private AnnexTextValidation() {}

  /**
   * Checks a text.
   *
   * @param text the text
   * @param errors gets the code of the text, if it is invalid
   * @return the text without blanks at both ends
   */
  static String check(@Nullable String text, List<FieldError> errors) {
    String trimmed = text == null ? "" : trimmed(text);
    String error = text == null ? "REQUIRED" : error(text, trimmed, MAX_LENGTH, MAX_LINES);
    if (error != null) {
      errors.add(new FieldError(AnnexBodyValidation.TEXT, error));
    }
    return trimmed;
  }

  /**
   * The first rule a text breaks. Characters are checked in the text as sent, so that none is
   * dropped silently at an end.
   *
   * @param sent the text as sent
   * @param trimmed the text without blanks at both ends
   * @param maxLength most characters
   * @param maxLines most lines
   * @return the code, or {@code null}
   */
  static @Nullable String error(String sent, String trimmed, int maxLength, int maxLines) {
    if (trimmed.isEmpty()) {
      return "REQUIRED";
    }
    if (trimmed.length() > maxLength) {
      return "TOO_LONG";
    }
    if (trimmed.lines().count() > maxLines) {
      return "TOO_MANY_LINES";
    }
    return WinAnsi.printableOnly(sent) ? null : "INVALID_CHARACTERS";
  }

  /**
   * Drops blanks and line breaks at both ends, also protected blanks.
   *
   * @param text the text
   * @return the rest
   */
  static String trimmed(String text) {
    int start = 0;
    int end = text.length();
    while (start < end && blank(text.charAt(start))) {
      start++;
    }
    while (end > start && blank(text.charAt(end - 1))) {
      end--;
    }
    return text.substring(start, end);
  }

  /**
   * Whether a character is a blank or a line break. Other white space stays, so that the check of
   * the characters refuses it.
   *
   * @param character the character
   * @return {@code true} for blanks and {@code \n}
   */
  private static boolean blank(char character) {
    return character == '\n' || Character.getType(character) == Character.SPACE_SEPARATOR;
  }
}
