package de.vera.next.mandate.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The cap of the clearance and salvage costs (013 FR-005, FR-012): at most the highest share p of
 * the total insured sum. Because the total contains the clearance costs themselves, the highest
 * amount is the other sums × p ÷ (100 − p), rounded down to full cents.
 */
final class ClearanceCap {

  /** Field of the clearance costs in the input and in field errors. */
  static final String FIELD = "insuredSums.clearanceAndSalvageCosts";

  /** Code of the field error above the cap. */
  static final String ABOVE_LIMIT = "ABOVE_LIMIT";

  /** One hundred percent. */
  private static final BigDecimal HUNDRED = new BigDecimal(100);

  /** Utility class. */
  private ClearanceCap() {}

  /**
   * Computes the highest amount of the clearance costs.
   *
   * @param others the sum of all other eight sums
   * @param percent the highest share in percent, from 1 to 50
   * @return the highest amount with two decimals, rounded down
   */
  static BigDecimal highestAmount(BigDecimal others, BigDecimal percent) {
    return others.multiply(percent).divide(HUNDRED.subtract(percent), 2, RoundingMode.DOWN);
  }

  /**
   * Rejects clearance costs above the highest amount; never corrects them (001 FR-022).
   *
   * @param sums the entered sums, positions already applied
   * @param percent the highest share in percent
   * @throws ValidationFailedException with {@value #ABOVE_LIMIT} at {@value #FIELD}
   */
  static void require(MandateContent.InsuredSums sums, BigDecimal percent) {
    BigDecimal clearance = sums.clearanceAndSalvageCosts();
    BigDecimal others =
        sums.byField().values().stream()
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .subtract(clearance);
    if (clearance.compareTo(highestAmount(others, percent)) > 0) {
      throw new ValidationFailedException(List.of(new FieldError(FIELD, ABOVE_LIMIT)));
    }
  }
}
