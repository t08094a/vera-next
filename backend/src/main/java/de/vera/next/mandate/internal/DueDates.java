package de.vera.next.mandate.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;

/**
 * Due dates of the retention rules (spec 004 FR-001 to FR-004, FR-012; research R3).
 *
 * <p>The period starts at the end of the year X of the end of the contract: for a termination the
 * 31.12., for an exclusion the day it takes effect (001 FR-063, FR-069). Due dates are always
 * computed from the data and never stored, so they cannot be set by hand and a restored backup
 * yields the same dates. Calendar days count in Europe/Berlin. Only archived mandates are
 * candidates; callers select them by status (FR-004).
 */
public final class DueDates {

  /** Time zone of all calendar boundaries. */
  public static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Years after X until the data without retention duty are deleted (1.1. X+4). */
  private static final int REDUCE_AFTER_YEARS = 4;

  /** Years after X until the mandate is deleted completely (1.1. X+11). */
  private static final int ERASE_AFTER_YEARS = 11;

  /** Years after the deletion until the remaining change log entries go (1.1. Y+4, FR-012). */
  private static final int RESIDUE_AFTER_YEARS = 4;

  /** Not instantiable. */
  private DueDates() {}

  /**
   * Returns the calendar day in Europe/Berlin.
   *
   * @param now the instant
   * @return today in Europe/Berlin
   */
  public static LocalDate today(Instant now) {
    return LocalDate.ofInstant(now, BERLIN);
  }

  /**
   * Returns the first end of contract that is not yet due for {@code REDUCE} and {@code RESTRICT}:
   * mandates whose contract ended before this day are due.
   *
   * @param today today in Europe/Berlin
   * @return 1.1. of the year J−3
   */
  public static LocalDate reduceCutoff(LocalDate today) {
    return firstDayOfYear(today.getYear() - REDUCE_AFTER_YEARS + 1);
  }

  /**
   * Returns the first end of contract that is not yet due for {@code ERASE}.
   *
   * @param today today in Europe/Berlin
   * @return 1.1. of the year J−10
   */
  public static LocalDate eraseCutoff(LocalDate today) {
    return firstDayOfYear(today.getYear() - ERASE_AFTER_YEARS + 1);
  }

  /**
   * Returns the first deletion instant whose remaining change log entries are not yet due.
   *
   * @param today today in Europe/Berlin
   * @return 00:00 of 1.1. of the year J−3 in Europe/Berlin
   */
  public static Instant residueCutoff(LocalDate today) {
    return firstDayOfYear(today.getYear() - RESIDUE_AFTER_YEARS + 1)
        .atStartOfDay(BERLIN)
        .toInstant();
  }

  /**
   * Tells whether the data without retention duty of an archived mandate are due (1.1. X+4).
   *
   * @param endsOn the end of the contract, {@code null} for none
   * @param today today in Europe/Berlin
   * @return whether due
   */
  public static boolean reduceDue(@Nullable LocalDate endsOn, LocalDate today) {
    return endsOn != null && endsOn.isBefore(reduceCutoff(today));
  }

  /**
   * Tells whether an archived mandate is due for complete deletion (1.1. X+11).
   *
   * @param endsOn the end of the contract, {@code null} for none
   * @param today today in Europe/Berlin
   * @return whether due
   */
  public static boolean eraseDue(@Nullable LocalDate endsOn, LocalDate today) {
    return endsOn != null && endsOn.isBefore(eraseCutoff(today));
  }

  /**
   * Tells whether the remaining change log entries of an erroneous or objected mandate are due.
   *
   * @param deletedAt when the mandate was deleted
   * @param today today in Europe/Berlin
   * @return whether due
   */
  public static boolean residueDue(Instant deletedAt, LocalDate today) {
    return deletedAt.isBefore(residueCutoff(today));
  }

  /**
   * Returns the first day of a year.
   *
   * @param year the year
   * @return 1.1. of that year
   */
  private static LocalDate firstDayOfYear(int year) {
    return LocalDate.of(year, 1, 1);
  }
}
