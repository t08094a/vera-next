package de.vera.next.contribution.internal.web;

import de.vera.next.contribution.internal.ContributionService.Expected;
import de.vera.next.contribution.internal.ContributionService.FileOrder;
import de.vera.next.contribution.internal.ContributionService.Selection;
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

/** Bodies of the requests of a holder of the role „Lastschrift“ and their checks (009, 027). */
final class ContributionRequests {

  /** A day as {@code yyyy-MM-dd}. */
  private static final Pattern DAY = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

  /** A format version name. */
  private static final Pattern VERSION = Pattern.compile("pain\\.008\\.001\\.[0-9]{2}");

  /** An amount as VERA sends it; far above every possible sum and always within a long. */
  private static final Pattern AMOUNT = Pattern.compile("[0-9]{1,15}\\.[0-9]{2}");

  /** Strict reader of a day. */
  private static final DateTimeFormatter DAY_FORMAT =
      DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

  /** Utility class. */
  private ContributionRequests() {}

  /**
   * Choice of a preview or file.
   *
   * @param referenceDate the day whose state counts (027 FR-018)
   * @param formatVersion the format version
   * @param dueDate the due date
   * @param confirmRepeat whether the warning about earlier files is confirmed (file only)
   * @param expected the numbers of the preview seen last (file only)
   */
  record ChoiceInput(
      @Nullable String referenceDate,
      @Nullable String formatVersion,
      @Nullable String dueDate,
      @Nullable Boolean confirmRepeat,
      @Nullable ExpectedInput expected) {}

  /**
   * Numbers and sums of the preview the holder saw last (027 FR-021).
   *
   * @param debitCount number of debits
   * @param debitSum sum of the debits
   * @param listCount number of mandates on the list
   * @param listSum sum of the list
   */
  record ExpectedInput(
      @Nullable Integer debitCount,
      @Nullable String debitSum,
      @Nullable Integer listCount,
      @Nullable String listSum) {}

  /**
   * Confirmation of the notice after a change of the creditor.
   *
   * @param creditorVersion the version seen
   */
  record ReviewInput(@Nullable Long creditorVersion) {}

  /**
   * Checks the choice of a preview.
   *
   * @param input the body
   * @return the choice in a readable form
   * @throws ValidationFailedException with one code per invalid field
   */
  static Selection selection(ChoiceInput input) {
    List<FieldError> errors = new ArrayList<>();
    Selection selection = selection(input, errors);
    if (selection == null) {
      throw new ValidationFailedException(errors);
    }
    return selection;
  }

  /**
   * Checks the request for a file; it must bring the numbers of the preview (027 FR-021).
   *
   * @param input the body
   * @return the request in a readable form
   * @throws ValidationFailedException with one code per invalid field
   */
  static FileOrder fileOrder(ChoiceInput input) {
    List<FieldError> errors = new ArrayList<>();
    Selection selection = selection(input, errors);
    Expected expected = null;
    if (input.expected() == null) {
      errors.add(new FieldError("expected", "REQUIRED"));
    } else {
      expected = expected(input.expected());
      if (expected == null) {
        errors.add(new FieldError("expected", "INVALID"));
      }
    }
    if (selection == null || expected == null) {
      throw new ValidationFailedException(errors);
    }
    return new FileOrder(selection, expected, Boolean.TRUE.equals(input.confirmRepeat()));
  }

  /**
   * Reads the numbers of the preview.
   *
   * @param input the numbers as sent
   * @return the numbers, or {@code null} if one is missing or not in the form VERA sends
   */
  private static @Nullable Expected expected(ExpectedInput input) {
    Integer debitCount = input.debitCount();
    Integer listCount = input.listCount();
    Long debitCents = cents(input.debitSum());
    Long listCents = cents(input.listSum());
    if (debitCount == null
        || debitCount < 0
        || listCount == null
        || listCount < 0
        || debitCents == null
        || listCents == null) {
      return null;
    }
    return new Expected(debitCount, debitCents, listCount, listCents);
  }

  /**
   * Reads an amount as VERA sends it.
   *
   * @param amount for example {@code 1234.20}
   * @return the cents, or {@code null} for any other form
   */
  private static @Nullable Long cents(@Nullable String amount) {
    if (amount == null || !AMOUNT.matcher(amount).matches()) {
      return null;
    }
    return Long.valueOf(amount.replace(".", ""));
  }

  /**
   * Checks reference day, format version and due date.
   *
   * @param input the body
   * @param errors list to add errors to
   * @return the choice, or {@code null} with at least one error
   */
  private static @Nullable Selection selection(ChoiceInput input, List<FieldError> errors) {
    LocalDate reference = day("referenceDate", input.referenceDate(), errors);
    LocalDate due = day("dueDate", input.dueDate(), errors);
    String version = input.formatVersion();
    if (version == null || version.isBlank()) {
      errors.add(new FieldError("formatVersion", "REQUIRED"));
    } else if (!VERSION.matcher(version).matches()) {
      errors.add(new FieldError("formatVersion", "INVALID"));
    }
    if (!errors.isEmpty() || reference == null || due == null || version == null) {
      return null;
    }
    return new Selection(reference, version, due);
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
