package de.vera.next.contribution.internal;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

/**
 * Due dates of a collection (009 FR-019; research R5).
 *
 * <p>A due date must be a TARGET2 business day: no Saturday or Sunday, not 1 January, Good Friday,
 * Easter Monday, 1 May, 25 or 26 December. It lies at the earliest on the second business day after
 * the day of creation and at the latest {@value #LATEST_DAYS} days after it.
 */
public final class CollectionDates {

  /** Most days between creation and due date. */
  static final int LATEST_DAYS = 30;

  /** Fixed TARGET2 holidays. */
  private static final Set<MonthDay> FIXED =
      Set.of(MonthDay.of(1, 1), MonthDay.of(5, 1), MonthDay.of(12, 25), MonthDay.of(12, 26));

  /** Utility class. */
  private CollectionDates() {}

  /**
   * Tells whether a day is a TARGET2 business day.
   *
   * @param day the day
   * @return {@code true} if payments are settled on it
   */
  public static boolean businessDay(LocalDate day) {
    DayOfWeek weekday = day.getDayOfWeek();
    if (weekday == DayOfWeek.SATURDAY || weekday == DayOfWeek.SUNDAY) {
      return false;
    }
    if (FIXED.contains(MonthDay.from(day))) {
      return false;
    }
    LocalDate easter = easterSunday(day.getYear());
    return !day.equals(easter.minusDays(2)) && !day.equals(easter.plusDays(1));
  }

  /**
   * Returns the earliest allowed due date.
   *
   * @param today the day of creation
   * @return the second business day after it
   */
  public static LocalDate earliest(LocalDate today) {
    LocalDate day = today;
    int found = 0;
    while (found < 2) {
      day = day.plusDays(1);
      if (businessDay(day)) {
        found++;
      }
    }
    return day;
  }

  /**
   * Returns the latest allowed due date.
   *
   * @param today the day of creation
   * @return the day {@value #LATEST_DAYS} days later
   */
  public static LocalDate latest(LocalDate today) {
    return today.plusDays(LATEST_DAYS);
  }

  /**
   * Tells whether a due date is allowed.
   *
   * @param dueDate the due date
   * @param today the day of creation
   * @return {@code true} if it is a business day between earliest and latest
   */
  public static boolean allowed(LocalDate dueDate, LocalDate today) {
    return businessDay(dueDate)
        && !dueDate.isBefore(earliest(today))
        && !dueDate.isAfter(latest(today));
  }

  /**
   * Computes Easter Sunday with the anonymous Gregorian algorithm.
   *
   * @param year the year
   * @return Easter Sunday of the year
   */
  static LocalDate easterSunday(int year) {
    int a = year % 19;
    int b = year / 100;
    int c = year % 100;
    int d = b / 4;
    int e = b % 4;
    int f = (b + 8) / 25;
    int g = (b - f + 1) / 3;
    int h = (19 * a + b - d - g + 15) % 30;
    int i = c / 4;
    int k = c % 4;
    int l = (32 + 2 * e + 2 * i - h - k) % 7;
    int m = (a + 11 * h + 22 * l) / 451;
    int month = (h + l - 7 * m + 114) / 31;
    int day = (h + l - 7 * m + 114) % 31 + 1;
    return LocalDate.of(year, month, day);
  }
}
