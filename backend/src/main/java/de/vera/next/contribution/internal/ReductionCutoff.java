package de.vera.next.contribution.internal;

import com.google.errorprone.annotations.Immutable;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import org.jspecify.annotations.Nullable;

/**
 * The last day on which a reduction still lowers the contribution of the fiscal year, set for a
 * period (027 FR-006, FR-007; data-model.md: ReductionCutoff).
 *
 * @param month the month, 1 to 12
 * @param day a day that exists in this month every year, or {@code null} for the last day
 * @param period the period; the entry applies to fiscal years that start in it
 * @param note optional note, e.g. the date of the decision
 */
@Immutable
public record ReductionCutoff(
    int month, @Nullable Integer day, DatedPeriod period, @Nullable String note) {

  /** Cutoff VERA ships with: the last day of February, for every fiscal year. */
  static final ReductionCutoff SHIPPED =
      new ReductionCutoff(
          Month.FEBRUARY.getValue(),
          null,
          new DatedPeriod(ContributionSettingsValidation.EARLIEST, null),
          null);

  /**
   * Checks the day.
   *
   * @param month the month
   * @param day the day, or {@code null}
   * @param period the period
   * @param note the note
   * @throws IllegalArgumentException if the day does not exist every year
   */
  public ReductionCutoff {
    if (!existsEveryYear(month, day == null ? 1 : day)) {
      throw new IllegalArgumentException("day does not exist every year");
    }
  }

  /**
   * Tells whether a day exists in every year; 29 February does not.
   *
   * @param month the month
   * @param day the day
   * @return {@code true} if it exists every year
   */
  static boolean existsEveryYear(int month, int day) {
    return month >= 1
        && month <= Month.values().length
        && day >= 1
        && day <= Month.of(month).minLength();
  }

  /**
   * Tells whether the entry applies to a fiscal year.
   *
   * @param year the fiscal year
   * @return {@code true} if the period contains its first day
   */
  public boolean appliesTo(FiscalYear year) {
    return period.contains(year.start());
  }

  /**
   * Returns the cutoff inside a fiscal year.
   *
   * @param year the fiscal year
   * @return the day with this day and month between its first and last day
   */
  public LocalDate dateIn(FiscalYear year) {
    LocalDate date = in(year.start().getYear());
    return date.isBefore(year.start()) ? in(year.start().getYear() + 1) : date;
  }

  /**
   * Returns the day in a calendar year.
   *
   * @param calendarYear the calendar year
   * @return the day
   */
  private LocalDate in(int calendarYear) {
    YearMonth inYear = YearMonth.of(calendarYear, month);
    return day == null ? inYear.atEndOfMonth() : inYear.atDay(day);
  }
}
