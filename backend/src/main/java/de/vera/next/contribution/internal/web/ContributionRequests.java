package de.vera.next.contribution.internal.web;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** Bodies of the requests of a holder of the role „Lastschrift“ and their checks (009). */
final class ContributionRequests {

  /** A day as {@code yyyy-MM-dd}. */
  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** A format version name. */
  private static final Pattern VERSION = Pattern.compile("pain\\.008\\.001\\.[0-9]{2}");

  /** Strict reader of a day. */
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /** Utility class. */
  private ContributionRequests() {}

  /**
   * Choice of a preview or file.
   *
   * @param fiscalYear first day of the fiscal year
   * @param formatVersion the format version
   * @param dueDate the due date
   * @param confirmRepeat whether the warning about earlier files is confirmed (file only)
   */
  record ChoiceInput(
      @Nullable String fiscalYear,
      @Nullable String formatVersion,
      @Nullable String dueDate,
      @Nullable Boolean confirmRepeat) {}

  /**
   * Confirmation of the notice after a change of the creditor.
   *
   * @param creditorVersion the version seen
   */
  record ReviewInput(@Nullable Long creditorVersion) {}

  /**
   * A checked choice.
   *
   * @param fiscalYear first day of the fiscal year
   * @param formatVersion the format version name
   * @param dueDate the due date
   * @param confirmRepeat whether confirmed
   */
  record CheckedChoice(
      LocalDate fiscalYear, String formatVersion, LocalDate dueDate, boolean confirmRepeat) {}

  /**
   * Checks a choice.
   *
   * @param input the body
   * @return the checked choice
   * @throws ValidationFailedException with one code per invalid field
   */
  static CheckedChoice check(ChoiceInput input) {
    List<FieldError> errors = new ArrayList<>();
    LocalDate year = day("fiscalYear", input.fiscalYear(), errors);
    LocalDate due = day("dueDate", input.dueDate(), errors);
    String version = input.formatVersion();
    if (version == null || version.isBlank()) {
      errors.add(new FieldError("formatVersion", "REQUIRED"));
    } else if (!VERSION.matcher(version).matches()) {
      errors.add(new FieldError("formatVersion", "INVALID"));
    }
    if (!errors.isEmpty() || year == null || due == null || version == null) {
      throw new ValidationFailedException(errors);
    }
    return new CheckedChoice(year, version, due, Boolean.TRUE.equals(input.confirmRepeat()));
  }

  /**
   * Checks the version of a confirmation.
   *
   * @param input the body
   * @return the version
   * @throws ValidationFailedException if missing or negative
   */
  static long check(ReviewInput input) {
    Long version = input.creditorVersion();
    if (version == null || version < 1) {
      throw new ValidationFailedException(List.of(new FieldError("creditorVersion", "REQUIRED")));
    }
    return version;
  }

  /**
   * Reads a day.
   *
   * @param field the field
   * @param text the text
   * @param errors list to add errors to
   * @return the day, or {@code null}
   */
  private static @Nullable LocalDate day(
      String field, @Nullable String text, List<FieldError> errors) {
    if (text == null || text.isBlank()) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (!DAY.matcher(text).matches()) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
    try {
      return LocalDate.parse(text, DAY_FORMAT);
    } catch (DateTimeParseException invalid) {
      errors.add(new FieldError(field, "INVALID"));
      return null;
    }
  }
}
