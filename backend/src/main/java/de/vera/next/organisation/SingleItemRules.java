package de.vera.next.organisation;

import java.util.Optional;

/**
 * The rules for single items above the value limit with their periods, set by administrators (019
 * FR-014). A depreciation plan uses the version valid on its first depreciation (FR-011).
 */
public interface SingleItemRules {

  /**
   * Returns the version whose period contains a day.
   *
   * @param day the day, for example the first depreciation of a plan
   * @return the version, or empty for a day before 01.01.1900
   */
  Optional<SingleItemRuleValues> validOn(java.time.LocalDate day);

  /**
   * Returns the version valid today in Europe/Berlin.
   *
   * @return the version
   */
  SingleItemRuleValues today();
}
