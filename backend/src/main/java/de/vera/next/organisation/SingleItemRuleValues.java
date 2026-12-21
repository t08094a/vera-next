package de.vera.next.organisation;

import java.math.BigDecimal;

/**
 * One version of the rules for single items above the value limit (019 FR-014): from which amount
 * per piece the rule applies, the share of use outside the insured farm that counts, the yearly
 * depreciation and the floor of the insured sum.
 *
 * @param valueLimit the value limit in euro; the rule applies above it
 * @param outsideSharePercent the share of use outside the farm in percent, for example {@code 50}
 * @param depreciationPercent the depreciation per calendar year in percent of the initial sum
 * @param floor the floor in euro; the insured sum of the item does not fall below it
 */
public record SingleItemRuleValues(
    BigDecimal valueLimit,
    BigDecimal outsideSharePercent,
    BigDecimal depreciationPercent,
    BigDecimal floor) {

  /** The rules until an administrator changes them: 50,000 €, 50 %, 10 %, 50,000 € (019 FR-014). */
  public static final SingleItemRuleValues DEFAULT =
      new SingleItemRuleValues(
          new BigDecimal("50000"),
          new BigDecimal("50"),
          new BigDecimal("10"),
          new BigDecimal("50000"));
}
