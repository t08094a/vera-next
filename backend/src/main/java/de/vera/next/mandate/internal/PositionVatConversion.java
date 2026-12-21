package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the amounts of positions to amounts without VAT when a mandate becomes VAT-deductible
 * (010 FR-030, research R7): net = gross × 100 / (100 + rate) per piece, rounded up to full 50 €
 * (Jochen 2026-12-16), exactly as {@code positionNetAmount} in {@code vatConversion.ts}. Häusliches
 * Inventar is never converted. Calculated harvest values convert their price instead (014 FR-010).
 */
final class PositionVatConversion {

  /** The sum that keeps its VAT (008 FR-006). */
  static final String NEVER_CONVERTED = "householdContents";

  /** A rate as the API carries it: whole percent with at most one decimal. */
  private static final Pattern RATE = Pattern.compile("([0-9]{1,2})(?:\\.([0-9]))?");

  /** Tenths in one percent. */
  private static final long TENTHS_PER_PERCENT = 10;

  /** Positions are rounded up to multiples of this amount in euros. */
  private static final BigDecimal ROUNDING_STEP = BigDecimal.valueOf(50);

  /** One hundred percent in tenths of a percent. */
  private static final BigDecimal HUNDRED_PERCENT = BigDecimal.valueOf(1000);

  /** Not instantiated. */
  private PositionVatConversion() {}

  /**
   * Converts the positions.
   *
   * @param positions the stored positions
   * @param rate the chosen rate, for example {@code "19"}
   * @return the positions with converted amounts; Häusliches Inventar unchanged
   * @throws IllegalArgumentException if the rate is not in API format
   */
  static List<Position> convert(List<Position> positions, String rate) {
    BigDecimal tenths = tenths(rate);
    return positions.stream().map(position -> converted(position, tenths)).toList();
  }

  /**
   * Converts one position. A calculated harvest value gets its price without VAT on cent and its
   * amount calculated anew, rounded up to full 50 € (014 FR-010); all other positions get their
   * amount without VAT, rounded up to full 50 €.
   *
   * @param position the stored position
   * @param tenths the rate in tenths of a percent
   * @return the converted position; Häusliches Inventar unchanged
   */
  private static Position converted(Position position, BigDecimal tenths) {
    if (NEVER_CONVERTED.equals(position.insuredSum())) {
      return position;
    }
    HarvestDetails harvest = position.harvest();
    if (harvest != null && harvest.cropType().calculated()) {
      HarvestDetails net = HarvestCalculation.withNetPrice(harvest, tenths);
      return position.withHarvest(net, HarvestCalculation.amount(net, true));
    }
    Position net = position.withAmount(roundedNet(position.amount(), tenths));
    SingleItemDetails item = position.singleItem();
    if (item == null || item.price() == null) {
      return net;
    }
    // The price of a single item is netto for VAT-deductible mandates, like the amount (019
    // FR-004).
    return net.withSingleItem(item.withPrice(netOnCent(item.price(), tenths)));
  }

  /**
   * An amount without VAT on full cents, for the price of a single item (019 FR-004).
   *
   * @param gross the amount with VAT
   * @param tenths the rate in tenths of a percent
   * @return the amount without VAT, rounded half up to cents
   */
  static BigDecimal netOnCent(BigDecimal gross, BigDecimal tenths) {
    return gross
        .multiply(HUNDRED_PERCENT)
        .divide(HUNDRED_PERCENT.add(tenths), 2, RoundingMode.HALF_UP);
  }

  /**
   * The amount of a position without VAT, rounded up to full 50 €.
   *
   * @param gross the amount per piece with VAT
   * @param tenths the rate in tenths of a percent
   * @return the amount without VAT, a multiple of 50 € with two decimals
   */
  static BigDecimal roundedNet(BigDecimal gross, BigDecimal tenths) {
    return gross
        .multiply(HUNDRED_PERCENT)
        .divide(HUNDRED_PERCENT.add(tenths).multiply(ROUNDING_STEP), 0, RoundingMode.CEILING)
        .multiply(ROUNDING_STEP)
        .setScale(2, RoundingMode.UNNECESSARY);
  }

  /**
   * Reads a rate.
   *
   * @param rate for example {@code "19"} or {@code "5.5"}
   * @return the rate in tenths of a percent
   * @throws IllegalArgumentException if the rate is not in API format
   */
  static BigDecimal tenths(String rate) {
    Matcher match = RATE.matcher(rate);
    if (!match.matches()) {
      throw new IllegalArgumentException("not a rate of the API");
    }
    String decimal = match.group(2);
    return BigDecimal.valueOf(
        Long.parseLong(match.group(1)) * TENTHS_PER_PERCENT
            + (decimal == null ? 0 : Long.parseLong(decimal)));
  }
}
