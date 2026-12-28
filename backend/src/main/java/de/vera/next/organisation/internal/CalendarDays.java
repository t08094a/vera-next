package de.vera.next.organisation.internal;

import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Checks the calendar days of settings that apply from a day (019 FR-015, 033 FR-010). */
final class CalendarDays {

  /** Earliest day. */
  static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

  /** Latest day. */
  private static final LocalDate LATEST = LocalDate.of(2199, 12, 31);

  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /** Utility class. */
  private CalendarDays() {}

  /**
   * Checks a day from 01.01.1900 to 31.12.2199.
   *
   * @param field the field path
   * @param value the value
   * @param required whether the day is required
   * @param errors list to add errors to
   * @return the day, or {@code null} if missing or invalid
   */
  static @Nullable LocalDate check(
      String field, @Nullable String value, boolean required, List<FieldError> errors) {
    if (value == null || value.isEmpty()) {
      if (required) {
        errors.add(new FieldError(field, "REQUIRED"));
      }
      return null;
    }
    LocalDate day;
    try {
      day = DAY.matcher(value).matches() ? LocalDate.parse(value, DAY_FORMAT) : null;
    } catch (DateTimeException e) {
      day = null;
    }
    if (day == null) {
      errors.add(new FieldError(field, "INVALID_FORMAT"));
      return null;
    }
    if (day.isBefore(EARLIEST) || day.isAfter(LATEST)) {
      errors.add(new FieldError(field, "INVALID_DATE"));
      return null;
    }
    return day;
  }
}
