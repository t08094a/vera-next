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

  /** Years of the lunar cycle (Golden Number). */
  private static final int METONIC = 19;

  /** Years of a century. */
  private static final int CENTURY = 100;

  /** Years of a leap cycle and centuries of a Gregorian cycle. */
  private static final int FOUR = 4;

  /** Offset of the lunar correction. */
  private static final int LUNAR_OFFSET = 8;

  /** Centuries of the lunar correction. */
  private static final int LUNAR_CENTURIES = 25;

  /** Divisor of the lunar correction. */
  private static final int LUNAR_DIVISOR = 3;

  /** Offset of the epact. */
  private static final int EPACT_OFFSET = 15;

  /** Days of a lunar month, rounded. */
  private static final int LUNAR_MONTH = 30;

  /** Offset of the weekday correction. */
  private static final int WEEKDAY_OFFSET = 32;

  /** Days of a week. */
  private static final int WEEK = 7;

  /** Factor of the epact in the final correction. */
  private static final int EPACT_FACTOR = 11;

  /** Factor of the weekday in the final correction. */
  private static final int WEEKDAY_FACTOR = 22;

  /** Divisor of the final correction. */
  private static final int FINAL_DIVISOR = 451;

  /** Offset of month and day. */
  private static final int MONTH_OFFSET = 114;

  /** Divisor of month and day. */
  private static final int MONTH_DIVISOR = 31;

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
   * Computes Easter Sunday with the anonymous Gregorian algorithm (Meeus/Jones/Butcher).
   *
   * @param year the year
   * @return Easter Sunday of the year
   */
  static LocalDate easterSunday(int year) {
    int a = year % METONIC;
    int b = year / CENTURY;
    int c = year % CENTURY;
    int f = (b + LUNAR_OFFSET) / LUNAR_CENTURIES;
    int g = (b - f + 1) / LUNAR_DIVISOR;
    int h = (METONIC * a + b - b / FOUR - g + EPACT_OFFSET) % LUNAR_MONTH;
    int l = (WEEKDAY_OFFSET + 2 * (b % FOUR) + 2 * (c / FOUR) - h - c % FOUR) % WEEK;
    int m = (a + EPACT_FACTOR * h + WEEKDAY_FACTOR * l) / FINAL_DIVISOR;
    int n = h + l - WEEK * m + MONTH_OFFSET;
    return LocalDate.of(year, n / MONTH_DIVISOR, n % MONTH_DIVISOR + 1);
  }
}
