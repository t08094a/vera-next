package de.vera.next.organisation;

import java.time.LocalDate;

/**
 * Period in which the acquirer of a farm can terminate the insurance (§ 96 Abs. 2 VVG), set by
 * administrators with the day from which it applies (042 FR-018).
 */
public interface AcquirerTerminationRules {

  /**
   * How many months the acquirer has.
   *
   * @param periodStart the first day of the period: the transfer or the day the acquirer learned of
   *     the insurance
   * @return the months, from 1 to 12; 1 until an administrator changes it
   */
  int months(LocalDate periodStart);
}
