package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of a change of the rule for the review of the insured sums (040 contracts/api.md:
 * SumReviewRulesChange).
 *
 * @param version the version read before
 * @param periods the entries
 */
public record SumReviewRulesInput(
    @Nullable Long version, @Nullable List<@Nullable PeriodInput> periods) {

  /**
   * Input of one entry.
   *
   * @param validFrom first day as {@code yyyy-MM-dd}
   * @param years years since the last version was closed
   * @param yearsAfterReview years the reminder rests after a review without a change
   * @param harvestDeviationPercent deviation of the harvest value in percent
   */
  public record PeriodInput(
      @Nullable String validFrom,
      @Nullable Integer years,
      @Nullable Integer yearsAfterReview,
      @Nullable Integer harvestDeviationPercent) {}
}
