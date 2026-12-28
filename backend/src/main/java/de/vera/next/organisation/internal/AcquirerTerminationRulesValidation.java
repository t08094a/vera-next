package de.vera.next.organisation.internal;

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
 * Checks the rule for the termination by the acquirer of an administrator (042 FR-018, plan T-W9):
 * one to {@value #MAX_PERIODS} entries with {@value #MIN_MONTHS} to {@value #MAX_MONTHS} months,
 * each first day only once, the earliest on {@link AcquirerTerminationRulesPeriod#FIRST_FROM}.
 * Invalid input is refused with one code per field, never corrected.
 */
public final class AcquirerTerminationRulesValidation {

  /** Most entries. */
  static final int MAX_PERIODS = 50;

  /** Fewest months; § 98 VVG forbids a shorter period. */
  static final int MIN_MONTHS = 1;

  /** Most months; a technical limit against slips of the pen. */
  static final int MAX_MONTHS = 12;

  /** Utility class. */
  private AcquirerTerminationRulesValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the entries ordered by first day
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<AcquirerTerminationRulesPeriod> forChange(
      AcquirerTerminationRulesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<AcquirerTerminationRulesPeriod> periods = periods(input.periods(), errors);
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
  private static List<AcquirerTerminationRulesPeriod> periods(
      @Nullable List<AcquirerTerminationRulesInput.@Nullable PeriodInput> inputs,
      List<FieldError> errors) {
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError("periods", "REQUIRED"));
      return List.of();
    }
    if (inputs.size() > MAX_PERIODS) {
      errors.add(new FieldError("periods", "TOO_MANY"));
      return List.of();
    }
    List<AcquirerTerminationRulesPeriod> periods = new ArrayList<>();
    Set<LocalDate> starts = new HashSet<>();
    for (int index = 0; index < inputs.size(); index++) {
      String field = "periods[" + index + "]";
      AcquirerTerminationRulesInput.PeriodInput input = inputs.get(index);
      if (input == null) {
        errors.add(new FieldError(field, "REQUIRED"));
        continue;
      }
      LocalDate from = CalendarDays.check(field + ".validFrom", input.validFrom(), true, errors);
      Integer months = months(field + ".months", input.months(), errors);
      if (from != null && !starts.add(from)) {
        errors.add(new FieldError(field + ".validFrom", "OVERLAP"));
      }
      if (from != null && months != null) {
        periods.add(new AcquirerTerminationRulesPeriod(from, months));
      }
    }
    if (errors.isEmpty() && !starts.contains(AcquirerTerminationRulesPeriod.FIRST_FROM)) {
      int earliest = periods.indexOf(earliest(periods));
      errors.add(new FieldError("periods[" + earliest + "].validFrom", "FIRST_FROM"));
    }
    periods.sort(Comparator.comparing(AcquirerTerminationRulesPeriod::validFrom));
    return List.copyOf(periods);
  }

  /**
   * The entry with the earliest first day.
   *
   * @param periods at least one entry
   * @return the entry
   */
  private static AcquirerTerminationRulesPeriod earliest(
      List<AcquirerTerminationRulesPeriod> periods) {
    return periods.stream()
        .min(Comparator.comparing(AcquirerTerminationRulesPeriod::validFrom))
        .orElseThrow();
  }

  /**
   * Checks the months of an entry.
   *
   * @param field the field path
   * @param months the months
   * @param errors list to add errors to
   * @return the months, or {@code null} if missing or outside the limits
   */
  private static @Nullable Integer months(
      String field, @Nullable Integer months, List<FieldError> errors) {
    if (months == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (months < MIN_MONTHS || months > MAX_MONTHS) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return months;
  }
}
