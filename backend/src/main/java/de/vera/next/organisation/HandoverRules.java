package de.vera.next.organisation;

import java.time.LocalDate;

/**
 * Rule for the handover of the policy and the statutes, set by administrators with the day from
 * which it applies (033 FR-010).
 */
public interface HandoverRules {

  /**
   * How many days the handover may lie before the closing of version 1 at most (033 FR-007).
   *
   * @param closingDay the day of the closing in Europe/Berlin
   * @return the days, from 1 to 365; 20 until an administrator changes it
   */
  int maxDaysBeforeClosing(LocalDate closingDay);
}
