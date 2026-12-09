package de.vera.next.banking.internal.download;

import de.vera.next.banking.internal.DirectoryVersion;
import java.time.DayOfWeek;
import java.time.Month;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;

/**
 * Checks whether a downloaded version looks like a regular quarterly version of the Bundesbank (007
 * FR-014, research R12). The file is not signed (residual risk R-20); these checks catch a
 * truncated, outdated or forged file that still has the right record format.
 */
public final class Plausibility {

  /** Fewest banks with their own bank code; a real directory lists more than 3,000. */
  static final int MIN_BANKS = 3_000;

  /** Largest share of bank codes of the previous version that may be missing, in percent. */
  static final int MAX_REMOVED_PERCENT = 5;

  /** Hundred, for percentages. */
  private static final int PERCENT = 100;

  /** Shortest validity in days. */
  static final long MIN_DAYS = 80;

  /** Longest validity in days. */
  static final long MAX_DAYS = 100;

  /** Months in which a version starts. */
  private static final Set<Month> START_MONTHS =
      Set.of(Month.MARCH, Month.JUNE, Month.SEPTEMBER, Month.DECEMBER);

  /** Utility class. */
  private Plausibility() {}

  /**
   * Checks a downloaded version against the newest known one.
   *
   * @param candidate the downloaded version
   * @param newest the newest known version
   * @return the first violated rule, or empty if plausible
   */
  public static Optional<RejectionReason> check(
      DirectoryVersion candidate, DirectoryVersion newest) {
    if (candidate.validFrom().isBefore(newest.validFrom())) {
      return Optional.of(RejectionReason.OLDER_THAN_IN_USE);
    }
    if (candidate.validFrom().getDayOfWeek() != DayOfWeek.MONDAY
        || !START_MONTHS.contains(candidate.validFrom().getMonth())) {
      return Optional.of(RejectionReason.UNUSUAL_VALIDITY_START);
    }
    long days = ChronoUnit.DAYS.between(candidate.validFrom(), candidate.validUntil());
    if (days < MIN_DAYS || days > MAX_DAYS) {
      return Optional.of(RejectionReason.UNUSUAL_VALIDITY_LENGTH);
    }
    if (candidate.banks().size() < MIN_BANKS) {
      return Optional.of(RejectionReason.TOO_FEW_BANKS);
    }
    long removed =
        newest.banks().keySet().stream()
            .filter(code -> !candidate.banks().containsKey(code))
            .count();
    if (removed * PERCENT > (long) newest.banks().size() * MAX_REMOVED_PERCENT) {
      return Optional.of(RejectionReason.TOO_MANY_REMOVED);
    }
    return Optional.empty();
  }
}
