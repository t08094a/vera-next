package de.vera.next.organisation;

/**
 * When the insured sums of a mandate are to be reviewed (040 FR-010).
 *
 * @param years years since the last version was closed, from 1 to 10
 * @param yearsAfterReview years the reminder rests after a review without a change, from 1 to 10
 * @param harvestDeviationPercent deviation of the harvest value by changed prices, from 5 to 100
 */
public record SumReviewRule(int years, int yearsAfterReview, int harvestDeviationPercent) {}
