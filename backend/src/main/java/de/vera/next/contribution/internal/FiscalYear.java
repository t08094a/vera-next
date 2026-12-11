package de.vera.next.contribution.internal;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * A fiscal year of twelve months (009 FR-003).
 *
 * @param start first day
 */
public record FiscalYear(LocalDate start) {

  /** Years of a century, for the two-digit end year. */
  private static final int CENTURY = 100;

  /**
   * Returns the fiscal year that contains a day.
   *
   * @param begin the first day of every fiscal year, never 29 February
   * @param day the day
   * @return the fiscal year
   */
  public static FiscalYear containing(MonthDay begin, LocalDate day) {
    LocalDate start = begin.atYear(day.getYear());
    return new FiscalYear(start.isAfter(day) ? start.minusYears(1) : start);
  }

  /**
   * Returns the last day.
   *
   * @return the day before the next fiscal year starts
   */
  public LocalDate end() {
    return start.plusYears(1).minusDays(1);
  }

  /**
   * Returns the fiscal year before.
   *
   * @return the previous fiscal year
   */
  public FiscalYear previous() {
    return new FiscalYear(start.minusYears(1));
  }

  /**
   * Names the fiscal year after the calendar year of its start.
   *
   * @return {@code "2026"} for a start on 1 January, otherwise for example {@code "2026/27"}
   */
  public String label() {
    if (start.getDayOfYear() == 1) {
      return Integer.toString(start.getYear());
    }
    return start.getYear() + "/" + String.format("%02d", (start.getYear() + 1) % CENTURY);
  }

  /**
   * Tells whether a day lies in the fiscal year.
   *
   * @param day the day
   * @return {@code true} if between first and last day, both included
   */
  public boolean contains(LocalDate day) {
    return !day.isBefore(start) && !day.isAfter(end());
  }
}
