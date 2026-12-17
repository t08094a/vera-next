package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Calculates the amount of a harvest value position (014 FR-003, FR-004, FR-010; research R2),
 * exactly as {@code harvest.ts} in the browser: one rounding on cent, half up, at the end; for
 * VAT-deductible mandates the amount is rounded up to full 50 €.
 */
public final class HarvestCalculation {

  /** Largest amount of a position (010). */
  static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999.99");

  /** Amounts of VAT-deductible mandates are rounded up to multiples of this amount in euros. */
  private static final BigDecimal ROUNDING_STEP = BigDecimal.valueOf(50);

  /** One hundred percent in tenths of a percent. */
  private static final BigDecimal HUNDRED_PERCENT = BigDecimal.valueOf(1000);

  /** Cent. */
  private static final int CENT = 2;

  /** Not instantiated. */
  private HarvestCalculation() {}

  /**
   * The value before any rounding to 50 €: area × yield × price or quantity × price, on cent.
   *
   * @param details the inputs of a calculated crop
   * @return the value with two decimals
   * @throws IllegalArgumentException if the crop type is not calculated
   */
  public static BigDecimal value(HarvestDetails details) {
    BigDecimal price = details.price();
    if (price == null) {
      throw new IllegalArgumentException("Only calculated crops have a value");
    }
    BigDecimal area = details.area();
    BigDecimal yieldPerHectare = details.yieldPerHectare();
    BigDecimal quantity = details.quantity();
    BigDecimal product =
        area != null && yieldPerHectare != null
            ? area.multiply(yieldPerHectare).multiply(price)
            : requiredQuantity(quantity).multiply(price);
    return product.setScale(CENT, RoundingMode.HALF_UP);
  }

  /**
   * The amount to store.
   *
   * @param details the inputs of a calculated crop
   * @param vatDeductible whether the mandate is VAT-deductible (008)
   * @return the value, rounded up to full 50 € if VAT-deductible
   */
  public static BigDecimal amount(HarvestDetails details, boolean vatDeductible) {
    BigDecimal value = value(details);
    return vatDeductible ? roundedUpToFifty(value) : value;
  }

  /**
   * Whether the amount would exceed the largest amount of a position.
   *
   * @param details the inputs of a calculated crop
   * @param vatDeductible whether the mandate is VAT-deductible (amount rounded up to 50 €)
   * @return true if the stored amount would be too large
   */
  public static boolean tooLarge(HarvestDetails details, boolean vatDeductible) {
    return amount(details, vatDeductible).compareTo(MAX_AMOUNT) > 0;
  }

  /**
   * The price without VAT: price × 1000 ÷ (1000 + rate in tenths), half up on cent.
   *
   * @param gross the price with VAT
   * @param tenths the rate in tenths of a percent
   * @return the net price with two decimals
   */
  public static BigDecimal netPrice(BigDecimal gross, BigDecimal tenths) {
    return gross
        .multiply(HUNDRED_PERCENT)
        .divide(HUNDRED_PERCENT.add(tenths), CENT, RoundingMode.HALF_UP);
  }

  /**
   * Returns the details with the price converted to the price without VAT.
   *
   * @param details the inputs of a calculated crop
   * @param tenths the rate in tenths of a percent
   * @return the converted details
   */
  public static HarvestDetails withNetPrice(HarvestDetails details, BigDecimal tenths) {
    BigDecimal price = details.price();
    if (price == null) {
      throw new IllegalArgumentException("Only calculated crops have a price");
    }
    return details.withPrice(netPrice(price, tenths));
  }

  /**
   * Rounds up to full 50 €.
   *
   * @param value the value
   * @return a multiple of 50 with two decimals
   */
  static BigDecimal roundedUpToFifty(BigDecimal value) {
    return value
        .divide(ROUNDING_STEP, 0, RoundingMode.CEILING)
        .multiply(ROUNDING_STEP)
        .setScale(CENT, RoundingMode.UNNECESSARY);
  }

  /**
   * Returns the quantity of a crop calculated by quantity.
   *
   * @param quantity the quantity, or null
   * @return the quantity
   */
  private static BigDecimal requiredQuantity(
      @org.jspecify.annotations.Nullable BigDecimal quantity) {
    if (quantity == null) {
      throw new IllegalArgumentException("Quantity or area and yield required");
    }
    return quantity;
  }
}
