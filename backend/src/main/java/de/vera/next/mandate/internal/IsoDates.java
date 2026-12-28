package de.vera.next.mandate.internal;

import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Parses the dates of requests that are not part of the content of a mandate. */
final class IsoDates {

  /** ISO calendar date with four digit year. */
  private static final Pattern ISO_DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** Utility class. */
  private IsoDates() {}

  /**
   * Parses an optional ISO date.
   *
   * @param field the field name
   * @param text the text, or null
   * @param errors collected errors; {@code FORMAT} is added for a malformed text
   * @return the date, or null if missing or malformed
   */
  static @Nullable LocalDate parse(String field, @Nullable String text, List<FieldError> errors) {
    if (text == null) {
      return null;
    }
    if (ISO_DATE.matcher(text).matches()) {
      try {
        return LocalDate.parse(text);
      } catch (java.time.DateTimeException malformed) {
        // reported below
      }
    }
    errors.add(new FieldError(field, "FORMAT"));
    return null;
  }

  /**
   * Parses a required ISO date.
   *
   * @param field the field name
   * @param text the text, or null
   * @param errors collected errors; {@code REQUIRED} is added for a missing or blank text, {@code
   *     FORMAT} for a malformed one
   * @return the date, or null if missing or malformed
   */
  static @Nullable LocalDate parseRequired(
      String field, @Nullable String text, List<FieldError> errors) {
    if (text == null || text.isBlank()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    return parse(field, text, errors);
  }
}
