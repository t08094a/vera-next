package de.vera.next.organisation;

import java.time.LocalDate;

/**
 * Rule for the review of the insured sums, set by administrators with the day from which it applies
 * (040 FR-010).
 */
public interface SumReviewRules {

  /**
   * The rule that applies on a day.
   *
   * @param day the day in Europe/Berlin
   * @return the rule; 3 years and 20 percent until an administrator changes it
   */
  SumReviewRule on(LocalDate day);
}
