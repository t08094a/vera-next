package de.vera.next.mandate.internal.review;

import de.vera.next.mandate.internal.ReviewCandidate;
import de.vera.next.organisation.SumReviewRule;
import de.vera.next.reference.GrainPriceIssue;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Decides whether the insured sums of a mandate are to be reviewed (040 FR-001 to FR-003). Computed
 * on every request and never stored (research R1).
 *
 * @param rule the rule that applies today
 * @param issues the adopted prices for grain
 * @param today today in Europe/Berlin
 */
record DueCheck(SumReviewRule rule, List<GrainPriceIssue> issues, LocalDate today) {

  /**
   * The reasons for a review.
   *
   * @param mandate the mandate; decrypted only if the prices have changed enough
   * @return at least one reason, or empty if the mandate is not due
   */
  Optional<ReviewReasons> reasons(ReviewCandidate mandate) {
    LocalDate reviewed = mandate.lastReviewedOn();
    if (!mandate.running() || reviewed == null) {
      return Optional.empty();
    }
    int years = mandate.deferredOn() == null ? rule.years() : rule.yearsAfterReview();
    boolean overdue = !today.isBefore(reviewed.plusYears(years));
    Optional<HarvestDeviation> harvest = harvestDeviation(mandate, reviewed);
    if (!overdue && harvest.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(new ReviewReasons(overdue ? years : null, harvest.orElse(null)));
  }

  /**
   * The deviation of the harvest value since the last review.
   *
   * @param mandate the mandate
   * @param reviewed the day of the last review
   * @return the deviation, empty below the threshold
   */
  private Optional<HarvestDeviation> harvestDeviation(ReviewCandidate mandate, LocalDate reviewed) {
    int threshold = rule.harvestDeviationPercent();
    return PriceChange.since(issues, reviewed)
        .filter(change -> change.canReach(threshold))
        .flatMap(change -> HarvestDeviation.of(mandate.lastVersion().get(), change, threshold));
  }
}
