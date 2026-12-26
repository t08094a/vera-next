package de.vera.next.contribution.internal;

import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * The sum the contribution of a mandate is computed from (027 FR-002, FR-003; data-model.md:
 * ContributionBasis): the higher of the total on the reference day and the total at the cutoff. A
 * reduction after the cutoff therefore does not lower the contribution, an increase always counts.
 *
 * @param sum the sum
 * @param raised whether it is higher than the total on the reference day
 */
record ContributionBasis(BigDecimal sum, boolean raised) {

  /**
   * Compares the two states of a mandate.
   *
   * @param total the total on the reference day
   * @param atCutoff the total at the cutoff, or {@code null} without a state there
   * @return the basis
   */
  static ContributionBasis of(BigDecimal total, @Nullable BigDecimal atCutoff) {
    return atCutoff != null && atCutoff.compareTo(total) > 0
        ? new ContributionBasis(atCutoff, true)
        : new ContributionBasis(total, false);
  }

  /**
   * Hides the sum.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "ContributionBasis[redacted]";
  }
}
