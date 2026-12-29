package de.vera.next.mandate.internal.review;

import de.vera.next.mandate.internal.HarvestDetails;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.Position;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Optional;

/**
 * Deviation of the harvest value by changed prices for grain (040 FR-003; contracts/openapi.yaml:
 * HarvestValueDeviation). Only a hint to review the sum; VERA never changes an amount.
 *
 * @param deviationPercent the deviation in whole percent; positive if the harvest value would be
 *     higher today
 * @param pricesBefore month of the prices at the last review
 * @param pricesNow month of the newest prices
 */
public record HarvestDeviation(int deviationPercent, YearMonth pricesBefore, YearMonth pricesNow) {

  /**
   * Converts the harvest value with the change of the prices.
   *
   * @param content the last closed version
   * @param change the change of the prices since the last review
   * @param thresholdPercent the deviation from which a review is due
   * @return the deviation; empty below the threshold or without a harvest value
   */
  static Optional<HarvestDeviation> of(
      MandateContent content, PriceChange change, int thresholdPercent) {
    BigDecimal total = content.insuredSums().harvestValue();
    if (total.signum() == 0) {
      return Optional.empty();
    }
    BigDecimal difference =
        content.positions().stream()
            .map(position -> difference(position, change))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal deviation = difference.divide(total, MathContext.DECIMAL64);
    if (!PriceChange.reaches(deviation, thresholdPercent)) {
      return Optional.empty();
    }
    int percent = deviation.movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValue();
    return Optional.of(new HarvestDeviation(percent, change.before(), change.now()));
  }

  /**
   * By how much the amount of a position would change.
   *
   * @param position the position
   * @param change the change of the prices
   * @return the difference in euros; 0 for crops without a price in the telegram
   */
  private static BigDecimal difference(Position position, PriceChange change) {
    HarvestDetails harvest = position.harvest();
    if (harvest == null) {
      return BigDecimal.ZERO;
    }
    BigDecimal factor =
        switch (harvest.cropType()) {
          case GRAIN -> change.grainFactor();
          case PURCHASED_FEED -> change.feedFactor();
          default -> BigDecimal.ONE;
        };
    return position.amount().multiply(factor.subtract(BigDecimal.ONE));
  }
}
