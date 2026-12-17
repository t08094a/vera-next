package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The inputs of a harvest value position (014 FR-002 to FR-004; data-model.md: HarvestDetails).
 * Which inputs exist depends on the crop type; the record checks that rule.
 *
 * @param cropType the crop type
 * @param area the area in ha, exactly for crops calculated by area
 * @param yieldPerHectare the yield per ha, exactly for crops calculated by area
 * @param yieldUnit the unit of yield and price, exactly for Sonderkultur
 * @param quantity the quantity in dt or m³, exactly for crops calculated by quantity
 * @param price the price per unit, exactly for calculated crops; without VAT for VAT-deductible
 *     mandates
 */
public record HarvestDetails(
    CropType cropType,
    @Nullable BigDecimal area,
    @Nullable BigDecimal yieldPerHectare,
    @Nullable HarvestYieldUnit yieldUnit,
    @Nullable BigDecimal quantity,
    @Nullable BigDecimal price) {

  /**
   * Checks the inputs against the crop type and removes trailing zeros.
   *
   * @throws IllegalArgumentException if an input is missing, not allowed or negative
   */
  public HarvestDetails {
    if ((area != null) != cropType.byArea() || (yieldPerHectare != null) != cropType.byArea()) {
      throw new IllegalArgumentException("Area and yield exactly for crops by area");
    }
    if ((quantity != null) != cropType.byQuantity()) {
      throw new IllegalArgumentException("Quantity exactly for crops by quantity");
    }
    if ((price != null) != cropType.calculated()) {
      throw new IllegalArgumentException("Price exactly for calculated crops");
    }
    if ((yieldUnit != null) != (cropType == CropType.SPECIAL_CROP)) {
      throw new IllegalArgumentException("Unit exactly for Sonderkultur");
    }
    area = normalized(area);
    yieldPerHectare = normalized(yieldPerHectare);
    quantity = normalized(quantity);
    price = normalized(price);
  }

  /**
   * Removes trailing zeros and rejects negative values.
   *
   * @param value the value, or null
   * @return the value without trailing zeros, or null
   */
  private static @Nullable BigDecimal normalized(@Nullable BigDecimal value) {
    if (value == null) {
      return null;
    }
    if (value.signum() < 0) {
      throw new IllegalArgumentException("Not negative (FR-004)");
    }
    BigDecimal stripped = value.stripTrailingZeros();
    return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
  }

  /**
   * Returns the details with another price.
   *
   * @param newPrice the price
   * @return the changed details
   */
  public HarvestDetails withPrice(BigDecimal newPrice) {
    return new HarvestDetails(cropType, area, yieldPerHectare, yieldUnit, quantity, newPrice);
  }

  /**
   * Adds the values to a map of field paths (change log).
   *
   * @param values the target
   * @param prefix the path of the details, ending with a dot
   */
  void putValues(Map<String, String> values, String prefix) {
    values.put(prefix + "cropType", cropType.name());
    put(values, prefix + "area", area);
    put(values, prefix + "yieldPerHectare", yieldPerHectare);
    if (yieldUnit != null) {
      values.put(prefix + "yieldUnit", yieldUnit.name());
    }
    put(values, prefix + "quantity", quantity);
    put(values, prefix + "price", price);
  }

  /**
   * Adds a value if present.
   *
   * @param values the target
   * @param path the field path
   * @param value the value, or null
   */
  private static void put(Map<String, String> values, String path, @Nullable BigDecimal value) {
    if (value != null) {
      values.put(path, value.toPlainString());
    }
  }

  /**
   * Hides the values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "HarvestDetails[redacted]";
  }
}
