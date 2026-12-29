package de.vera.next.organisation.internal;

import de.vera.next.organisation.SumReviewRule;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Checks the rule for the review of the insured sums of an administrator (040 FR-010, plan T-U11):
 * one to {@value #MAX_PERIODS} entries with {@value #MIN_YEARS} to {@value #MAX_YEARS} years, also
 * after a review without a change, and {@value #MIN_PERCENT} to {@value #MAX_PERCENT} percent, each
 * first day only once, the earliest on {@link SumReviewRulesPeriod#FIRST_FROM}. Invalid input is
 * refused with one code per field, never corrected.
 */
public final class SumReviewRulesValidation {

  /** Most entries. */
  static final int MAX_PERIODS = 50;

  /** Fewest years. */
  static final int MIN_YEARS = 1;

  /** Most years; a technical limit against slips of the pen. */
  static final int MAX_YEARS = 10;

  /** Smallest deviation; below, almost every issue of the prices would reach it. */
  static final int MIN_PERCENT = 5;

  /** Largest deviation; a technical limit against slips of the pen. */
  static final int MAX_PERCENT = 100;

  /** Utility class. */
  private SumReviewRulesValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the entries ordered by first day
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<SumReviewRulesPeriod> forChange(SumReviewRulesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<SumReviewRulesPeriod> periods = periods(input.periods(), errors);
    if (!errors.isEmpty()) {
      throw new ValidationFailedException(errors);
    }
    return periods;
  }

  /**
   * Checks the entries.
   *
   * @param inputs the entries, may be missing
   * @param errors list to add errors to
   * @return the valid entries ordered by first day
   */
  private static List<SumReviewRulesPeriod> periods(
      @Nullable List<SumReviewRulesInput.@Nullable PeriodInput> inputs, List<FieldError> errors) {
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError("periods", "REQUIRED"));
      return List.of();
    }
    if (inputs.size() > MAX_PERIODS) {
      errors.add(new FieldError("periods", "TOO_MANY"));
      return List.of();
    }
    List<SumReviewRulesPeriod> periods = new ArrayList<>();
    Set<LocalDate> starts = new HashSet<>();
    for (int index = 0; index < inputs.size(); index++) {
      String field = "periods[" + index + "]";
      SumReviewRulesInput.PeriodInput input = inputs.get(index);
      if (input == null) {
        errors.add(new FieldError(field, "REQUIRED"));
        continue;
      }
      LocalDate from = CalendarDays.check(field + ".validFrom", input.validFrom(), true, errors);
      Integer years = inRange(field + ".years", input.years(), MIN_YEARS, MAX_YEARS, errors);
      Integer rest =
          inRange(
              field + ".yearsAfterReview", input.yearsAfterReview(), MIN_YEARS, MAX_YEARS, errors);
      Integer percent =
          inRange(
              field + ".harvestDeviationPercent",
              input.harvestDeviationPercent(),
              MIN_PERCENT,
              MAX_PERCENT,
              errors);
      if (from != null && !starts.add(from)) {
        errors.add(new FieldError(field + ".validFrom", "OVERLAP"));
      }
      if (from != null && years != null && rest != null && percent != null) {
        periods.add(new SumReviewRulesPeriod(from, new SumReviewRule(years, rest, percent)));
      }
    }
    if (errors.isEmpty() && !starts.contains(SumReviewRulesPeriod.FIRST_FROM)) {
      int earliest = periods.indexOf(earliest(periods));
      errors.add(new FieldError("periods[" + earliest + "].validFrom", "FIRST_FROM"));
    }
    periods.sort(Comparator.comparing(SumReviewRulesPeriod::validFrom));
    return List.copyOf(periods);
  }

  /**
   * The entry with the earliest first day.
   *
   * @param periods at least one entry
   * @return the entry
   */
  private static SumReviewRulesPeriod earliest(List<SumReviewRulesPeriod> periods) {
    return periods.stream()
        .min(Comparator.comparing(SumReviewRulesPeriod::validFrom))
        .orElseThrow();
  }

  /**
   * Checks a number of an entry.
   *
   * @param field the field path
   * @param value the number
   * @param min the smallest allowed number
   * @param max the largest allowed number
   * @param errors list to add errors to
   * @return the number, or {@code null} if missing or outside the limits
   */
  private static @Nullable Integer inRange(
      String field, @Nullable Integer value, int min, int max, List<FieldError> errors) {
    if (value == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (value < min || value > max) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return value;
  }
}
