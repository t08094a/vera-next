package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts the amounts of positions to amounts without VAT when a mandate becomes VAT-deductible
 * (010 FR-030, research R7). The same rule as the conversion of the sums in the browser (008
 * FR-006, {@code vatConversion.ts}): net = gross × 100 / (100 + rate), half up to the cent, per
 * piece. Häusliches Inventar is never converted.
 */
final class PositionVatConversion {

  /** The sum that keeps its VAT (008 FR-006). */
  static final String NEVER_CONVERTED = "householdContents";

  /** A rate as the API carries it: whole percent with at most one decimal. */
  private static final Pattern RATE = Pattern.compile("([0-9]{1,2})(?:\\.([0-9]))?");

  /** Tenths in one percent. */
  private static final long TENTHS_PER_PERCENT = 10;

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
    return positions.stream()
        .map(position ->
            NEVER_CONVERTED.equals(position.insuredSum())
                ? position
                : position.withAmount(net(position.amount(), tenths)))
        .toList();
  }

  /**
   * The amount without VAT.
   *
   * @param gross the amount with VAT
   * @param tenths the rate in tenths of a percent
   * @return the amount without VAT, half up to the cent
   */
  static BigDecimal net(BigDecimal gross, BigDecimal tenths) {
    return gross
        .multiply(HUNDRED_PERCENT)
        .divide(HUNDRED_PERCENT.add(tenths), 2, RoundingMode.HALF_UP);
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
