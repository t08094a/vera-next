package de.vera.next.mandate.internal.review.web;

import de.vera.next.mandate.internal.review.DueReviewPage;
import de.vera.next.mandate.internal.review.SumReview;
import de.vera.next.mandate.internal.review.SumReviews;
import de.vera.next.mandate.internal.web.MandateResponse;
import de.vera.next.mandate.internal.web.MandateResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints for the review of the insured sums (040 contracts/api.md), only for the logged in
 * trusted person and her own mandates. Only translates between HTTP and {@link SumReviews}, which
 * checks caller, ownership, version, values and limits.
 */
@RestController
@ConditionalOnWebApplication
@RequestMapping(path = "/api/mandates", produces = MediaType.APPLICATION_JSON_VALUE)
class SumReviewController {

  /**
   * Longest text accepted at all; a technical limit far above the 500 characters of a note, whose
   * excess the service answers at the field.
   */
  private static final int MAX_RAW_NOTE = 2000;

  private final SumReviews reviews;
  private final MandateResponses responses;

  /**
   * Creates the controller.
   *
   * @param reviews the reviews
   * @param responses the answers with mandate
   */
  SumReviewController(SumReviews reviews, MandateResponses responses) {
    this.reviews = reviews;
    this.responses = responses;
  }

  /**
   * Operation {@code listDueReviews}: the own mandates whose sums are to be reviewed.
   *
   * @param page the page, starting at 0
   * @return the page
   */
  @GetMapping("/reviews")
  DueReviewPage listDueReviews(@RequestParam(defaultValue = "0") int page) {
    return reviews.list(page);
  }

  /**
   * Operation {@code countDueReviews}: how many own mandates are due.
   *
   * @return the number
   */
  @GetMapping("/reviews/count")
  Count countDueReviews() {
    return new Count(reviews.count());
  }

  /**
   * Operation {@code getSumReview}: whether the sums of a mandate are to be reviewed, and why.
   *
   * @param mandateId the public ID
   * @return the state
   */
  @GetMapping("/{mandateId}/review")
  SumReview getSumReview(@PathVariable String mandateId) {
    return reviews.of(mandateId);
  }

  /**
   * Operation {@code confirmSumReview}: stores a review without a change after confirmation.
   *
   * @param mandateId the public ID
   * @param body version, confirmation and note
   * @return the mandate after the review
   */
  @PostMapping(path = "/{mandateId}/review", consumes = MediaType.APPLICATION_JSON_VALUE)
  MandateResponse confirmSumReview(
      @PathVariable String mandateId, @Valid @RequestBody Confirmation body) {
    return responses.of(reviews.confirm(mandateId, body.version(), body.note()));
  }

  /**
   * Answer of {@code countDueReviews} (contracts/openapi.yaml: DueReviewCount).
   *
   * @param dueItems the number of due mandates
   */
  record Count(int dueItems) {}

  /**
   * Body of {@code confirmSumReview}; the confirmation must be given explicitly. A missing note is
   * answered by the service at its field.
   *
   * @param version the version the review is based on
   * @param confirmed must be {@code true}
   * @param note what was discussed
   */
  record Confirmation(
      @NotNull @Min(0) Long version,
      @NotNull @AssertTrue Boolean confirmed,
      @Nullable @Size(max = MAX_RAW_NOTE) String note) {

    /**
     * Hides the note.
     *
     * @return the version only
     */
    @Override
    public String toString() {
      return "Confirmation[version=" + version + "]";
    }
  }
}
