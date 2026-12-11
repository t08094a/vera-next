package de.vera.next.contribution.internal;

import com.google.errorprone.annotations.Immutable;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A period of days, both ends included; without an end it lasts until an end is entered.
 *
 * @param validFrom first day
 * @param validUntil last day, or {@code null} for an open end
 */
@Immutable
public record DatedPeriod(LocalDate validFrom, @Nullable LocalDate validUntil) {

  /**
   * Tells whether the period contains a day.
   *
   * @param day the day
   * @return {@code true} if inside
   */
  public boolean contains(LocalDate day) {
    return !day.isBefore(validFrom) && (validUntil == null || !day.isAfter(validUntil));
  }

  /**
   * Tells whether the period shares at least one day with a range.
   *
   * @param first first day of the range
   * @param last last day of the range
   * @return {@code true} if they overlap
   */
  public boolean overlaps(LocalDate first, LocalDate last) {
    return !validFrom.isAfter(last) && (validUntil == null || !validUntil.isBefore(first));
  }
}
