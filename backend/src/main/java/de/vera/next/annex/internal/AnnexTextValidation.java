package de.vera.next.annex.internal;

import de.vera.next.annex.internal.document.WinAnsi;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Checks the text of an annex (041 FR-012, plan T-A5, T-A10; data-model.md „Prüfregeln“). Invalid
 * input is refused, never changed; only blanks and empty lines at both ends are dropped. The limits
 * are technical: they keep the request below 64 KB and the document small (research R12).
 */
public final class AnnexTextValidation {

  /** Most characters of a text. */
  static final int MAX_LENGTH = 20_000;

  /** Most lines of a text. */
  static final int MAX_LINES = 1_000;

  /** Utility class. */
  private AnnexTextValidation() {}

  /**
   * Checks the input of a publication.
   *
   * @param version the number of the version read before, 0 without
   * @param text the text
   * @return the text without blanks at both ends
   * @throws ValidationFailedException with one code per invalid field
   */
  public static String forPublishing(@Nullable Long version, @Nullable String text) {
    List<FieldError> errors = new ArrayList<>();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    return check(text, errors);
  }

  /**
   * Checks a text, for a sample.
   *
   * @param text the text
   * @return the text without blanks at both ends
   * @throws ValidationFailedException with the code of the field {@code text}
   */
  public static String text(@Nullable String text) {
    return check(text, new ArrayList<>());
  }

  /**
   * Checks a text.
   *
   * @param text the text
   * @param errors errors of other fields; gets the one of the text
   * @return the text without blanks at both ends
   */
  private static String check(@Nullable String text, List<FieldError> errors) {
    String trimmed = text == null ? "" : trimmed(text);
    String error = text == null ? "REQUIRED" : error(text, trimmed);
    if (error != null) {
      errors.add(new FieldError("text", error));
    }
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return trimmed;
  }

  /**
   * The first rule a text breaks. Characters are checked in the text as sent, so that none is
   * dropped silently at an end.
   *
   * @param sent the text as sent
   * @param trimmed the text without blanks at both ends
   * @return the code, or {@code null}
   */
  private static @Nullable String error(String sent, String trimmed) {
    if (trimmed.isEmpty()) {
      return "REQUIRED";
    }
    if (trimmed.length() > MAX_LENGTH) {
      return "TOO_LONG";
    }
    if (trimmed.lines().count() > MAX_LINES) {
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
  private static String trimmed(String text) {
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
