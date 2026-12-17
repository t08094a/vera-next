package de.vera.next.organisation;

import java.math.BigDecimal;

/**
 * The highest share of the clearance and salvage costs in the total insured sum (013 FR-005,
 * FR-010), set by administrators; 15 % until one changes it.
 */
public interface ClearanceCostLimit {

  /**
   * Returns the highest share in percent.
   *
   * @return the share, from 1 to 50 with at most one decimal, for example {@code 15} or {@code
   *     12.5}
   */
  BigDecimal clearanceMaxPercent();
}
