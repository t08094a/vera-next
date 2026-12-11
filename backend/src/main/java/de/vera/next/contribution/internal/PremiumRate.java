package de.vera.next.contribution.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A premium rate set by the board for a period (009 FR-004).
 *
 * @param perMille the rate in per mille as plain decimal text with at most three decimals, e.g.
 *     {@code "0.6"}
 * @param period the period
 * @param note optional note, e.g. the date of the board decision
 */
public record PremiumRate(String perMille, DatedPeriod period, @Nullable String note) {

  /** Decimal places of a thousandth. */
  private static final int MILLI_DIGITS = 3;

  /**
   * Returns the rate in thousandths of a per mille.
   *
   * @return for example 600 for 0.6 ‰
   */
  public int milli() {
    return new BigDecimal(perMille).movePointRight(MILLI_DIGITS).intValueExact();
  }

  /**
   * Tells whether the rate applies on a day.
   *
   * @param day the day
   * @return {@code true} if the period contains it
   */
  public boolean appliesOn(LocalDate day) {
    return period.contains(day);
  }
}
