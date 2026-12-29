package de.vera.next.mandate.internal.review;

import org.jspecify.annotations.Nullable;

/**
 * Why the insured sums of a mandate are to be reviewed (040 FR-002, FR-003; contracts/openapi.yaml:
 * SumReviewReasons).
 *
 * @param overdueAfterYears the period that has passed since the last review, or null
 * @param harvestValue the deviation of the harvest value by changed prices, or null
 */
public record ReviewReasons(
    @Nullable Integer overdueAfterYears, @Nullable HarvestDeviation harvestValue) {

  /** No reason: the mandate is not due. */
  static final ReviewReasons NONE = new ReviewReasons(null, null);
}
