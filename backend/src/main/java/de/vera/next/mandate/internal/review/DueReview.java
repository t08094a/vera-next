package de.vera.next.mandate.internal.review;

import de.vera.next.mandate.internal.ReviewCandidate;
import java.time.LocalDate;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A mandate whose insured sums are to be reviewed, as shown in the list (040 FR-004;
 * contracts/openapi.yaml: DueReview).
 *
 * @param mandateId the public ID
 * @param mandateNumber the mandate number
 * @param policyholderName the name of the policyholder
 * @param lastReviewedOn the day of the last review
 * @param openVersion the number of the open version, if any
 * @param reasons why it is due
 */
public record DueReview(
    String mandateId,
    int mandateNumber,
    String policyholderName,
    LocalDate lastReviewedOn,
    @Nullable Integer openVersion,
    ReviewReasons reasons) {

  /**
   * Takes the shown values of a due mandate.
   *
   * @param mandate the due mandate
   * @param reasons why it is due
   * @return the entry
   */
  static DueReview of(ReviewCandidate mandate, ReviewReasons reasons) {
    return new DueReview(
        mandate.id(),
        mandate.mandateNumber(),
        mandate.current().get().policyholder().displayName(),
        Objects.requireNonNull(mandate.lastReviewedOn()),
        mandate.openVersion(),
        reasons);
  }

  /**
   * Names the mandate without content.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "DueReview[id=" + mandateId + "]";
  }
}
