package de.vera.next.mandate.internal;

import java.math.BigDecimal;

/**
 * The two total sums kept by the system (FR-018, FR-019, data-model.md: Regel Gesamtsummen).
 *
 * <p>Users can neither set nor change them; they follow from the nine insured sums.
 *
 * @param totalSumNew sum of the nine insured sums
 * @param totalSumPrevious previous value of {@code totalSumNew}
 */
public record TotalSums(BigDecimal totalSumNew, BigDecimal totalSumPrevious) {

  /** Value of {@code totalSumPrevious} for a new mandate. */
  private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

  /**
   * Normalizes both totals to two decimal places.
   *
   * @param totalSumNew sum of the nine insured sums
   * @param totalSumPrevious previous value of {@code totalSumNew}
   */
  public TotalSums {
    totalSumNew = totalSumNew.setScale(2);
    totalSumPrevious = totalSumPrevious.setScale(2);
  }

  /**
   * Totals of a new mandate: the sum of the insured sums, and 0 as previous value.
   *
   * @param sums the insured sums
   * @return the totals
   */
  public static TotalSums forCreation(MandateContent.InsuredSums sums) {
    return new TotalSums(sums.total(), ZERO);
  }

  /**
   * Totals after a change: if the sum changes, the old sum becomes the previous one; otherwise both
   * stay unchanged.
   *
   * @param sums the insured sums after the change
   * @return the new totals
   */
  public TotalSums afterChange(MandateContent.InsuredSums sums) {
    BigDecimal total = sums.total();
    if (total.compareTo(totalSumNew) == 0) {
      return this;
    }
    return new TotalSums(total, totalSumNew);
  }
}
