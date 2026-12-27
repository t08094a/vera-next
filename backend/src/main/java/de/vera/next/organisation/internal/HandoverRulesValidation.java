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
 * Checks the rule for the handover of an administrator (033 FR-010, plan T-H5): one to {@value
 * #MAX_PERIODS} entries with {@value #MIN_DAYS} to {@value #MAX_DAYS} days, each first day only
 * once, the earliest on {@link HandoverRulesPeriod#FIRST_FROM}. Invalid input is refused with one
 * code per field, never corrected.
 */
public final class HandoverRulesValidation {

  /** Most entries. */
  static final int MAX_PERIODS = 50;

  /** Fewest days. */
  static final int MIN_DAYS = 1;

  /** Most days; a technical limit against slips of the pen. */
  static final int MAX_DAYS = 365;

  /** Utility class. */
  private HandoverRulesValidation() {}

  /**
   * Checks the input of a change.
   *
   * @param input the input
   * @return the entries ordered by first day
   * @throws ValidationFailedException with one code per invalid field
   */
  public static List<HandoverRulesPeriod> forChange(HandoverRulesInput input) {
    List<FieldError> errors = new ArrayList<>();
    Long version = input.version();
    if (version == null) {
      errors.add(new FieldError("version", "REQUIRED"));
    } else if (version < 0) {
      errors.add(new FieldError("version", "OUT_OF_RANGE"));
    }
    List<HandoverRulesPeriod> periods = periods(input.periods(), errors);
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
  private static List<HandoverRulesPeriod> periods(
      @Nullable List<HandoverRulesInput.@Nullable PeriodInput> inputs, List<FieldError> errors) {
    if (inputs == null || inputs.isEmpty()) {
      errors.add(new FieldError("periods", "REQUIRED"));
      return List.of();
    }
    if (inputs.size() > MAX_PERIODS) {
      errors.add(new FieldError("periods", "TOO_MANY"));
      return List.of();
    }
    List<HandoverRulesPeriod> periods = new ArrayList<>();
    Set<LocalDate> starts = new HashSet<>();
    for (int index = 0; index < inputs.size(); index++) {
      String field = "periods[" + index + "]";
      HandoverRulesInput.PeriodInput input = inputs.get(index);
      if (input == null) {
        errors.add(new FieldError(field, "REQUIRED"));
        continue;
      }
      LocalDate from = CalendarDays.check(field + ".validFrom", input.validFrom(), true, errors);
      Integer days = days(field + ".days", input.days(), errors);
      if (from != null && !starts.add(from)) {
        errors.add(new FieldError(field + ".validFrom", "OVERLAP"));
      }
      if (from != null && days != null) {
        periods.add(new HandoverRulesPeriod(from, days));
      }
    }
    if (errors.isEmpty() && !starts.contains(HandoverRulesPeriod.FIRST_FROM)) {
      int earliest = periods.indexOf(earliest(periods));
      errors.add(new FieldError("periods[" + earliest + "].validFrom", "FIRST_FROM"));
    }
    periods.sort(Comparator.comparing(HandoverRulesPeriod::validFrom));
    return List.copyOf(periods);
  }

  /**
   * The entry with the earliest first day.
   *
   * @param periods at least one entry
   * @return the entry
   */
  private static HandoverRulesPeriod earliest(List<HandoverRulesPeriod> periods) {
    return periods.stream()
        .min(Comparator.comparing(HandoverRulesPeriod::validFrom))
        .orElseThrow();
  }

  /**
   * Checks the days of an entry.
   *
   * @param field the field path
   * @param days the days
   * @param errors list to add errors to
   * @return the days, or {@code null} if missing or outside the limits
   */
  private static @Nullable Integer days(
      String field, @Nullable Integer days, List<FieldError> errors) {
    if (days == null) {
      errors.add(new FieldError(field, "REQUIRED"));
      return null;
    }
    if (days < MIN_DAYS || days > MAX_DAYS) {
      errors.add(new FieldError(field, "OUT_OF_RANGE"));
      return null;
    }
    return days;
  }
}
