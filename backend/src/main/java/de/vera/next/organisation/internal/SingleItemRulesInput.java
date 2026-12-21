package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of a change of the rules for single items (019 contracts/api.md: SingleItemRulesChange).
 *
 * @param version the version read before
 * @param periods the periods
 */
public record SingleItemRulesInput(
    @Nullable Long version, @Nullable List<@Nullable PeriodInput> periods) {

  /**
   * Input of one period.
   *
   * @param validFrom first day as {@code yyyy-MM-dd}
   * @param validUntil last day as {@code yyyy-MM-dd}; missing or {@code null} for an open end
   * @param valueLimit the value limit in euro
   * @param outsideSharePercent the share outside the farm in percent
   * @param depreciationPercent the depreciation per calendar year in percent
   * @param floor the floor in euro
   */
  public record PeriodInput(
      @Nullable String validFrom,
      @Nullable String validUntil,
      @Nullable String valueLimit,
      @Nullable String outsideSharePercent,
      @Nullable String depreciationPercent,
      @Nullable String floor) {}
}
