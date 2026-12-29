package de.vera.next.mandate.internal.review;

import de.vera.next.mandate.internal.ReviewCandidate;
import de.vera.next.organisation.SumReviewRule;
import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * State of the review of one mandate, for the hint on its page (040 FR-006, FR-009;
 * contracts/openapi.yaml: SumReview).
 *
 * @param due whether a review is due
 * @param lastReviewedOn the day of the last review, null without a closed version
 * @param deferredOn the day of the last review without a change while no version was closed since
 * @param openVersion the number of the open version, if any
 * @param reasons why it is due, both null if it is not
 * @param yearsAfterReview years the hint rests after a review without a change today
 */
public record SumReview(
    boolean due,
    @Nullable LocalDate lastReviewedOn,
    @Nullable LocalDate deferredOn,
    @Nullable Integer openVersion,
    ReviewReasons reasons,
    int yearsAfterReview) {

  /**
   * Builds the state.
   *
   * @param mandate the mandate
   * @param reasons why it is due, if it is
   * @param rule the rule that applies today
   * @return the state
   */
  static SumReview of(
      ReviewCandidate mandate, Optional<ReviewReasons> reasons, SumReviewRule rule) {
    return new SumReview(
        reasons.isPresent(),
        mandate.lastReviewedOn(),
        mandate.deferredOn(),
        mandate.openVersion(),
        reasons.orElse(ReviewReasons.NONE),
        rule.yearsAfterReview());
  }
}
