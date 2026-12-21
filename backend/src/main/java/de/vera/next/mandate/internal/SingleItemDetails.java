package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Details of a single item above the value limit in the dead stock (spec 019 FR-002, FR-004,
 * FR-007; data-model.md: SingleItemDetails).
 *
 * <p>Model, year of manufacture, registration plate and serial number belong only to positions of
 * kind {@code GENERAL}; vehicles and machines keep them in their own details. {@link #toString()}
 * names no values.
 *
 * @param mostlyUsedOutside used more than the share of the rules outside the insured farm
 * @param contractingCommunity belongs to a contracting co-ownership (fremdarbeitende
 *     Bruchteilsgemeinschaft)
 * @param firstDepreciationOn the 1st of January of the first depreciation, exactly in sum 2c
 * @param acquiredOn the day of acquisition, optional
 * @param price the price, optional, netto for VAT-deductible mandates (018)
 * @param model the type (Bauart/Typ), optional, only for kind {@code GENERAL}
 * @param yearOfManufacture the year of manufacture, optional, only for kind {@code GENERAL}
 * @param registrationPlate the registration plate, optional, only for kind {@code GENERAL}
 * @param serialNumber the machine or chassis number in upper case, optional, only for kind {@code
 *     GENERAL}
 */
public record SingleItemDetails(
    boolean mostlyUsedOutside,
    boolean contractingCommunity,
    @Nullable LocalDate firstDepreciationOn,
    @Nullable LocalDate acquiredOn,
    @Nullable BigDecimal price,
    @Nullable String model,
    @Nullable Integer yearOfManufacture,
    @Nullable String registrationPlate,
    @Nullable String serialNumber) {

  /**
   * Normalizes the price to two decimal places.
   *
   * @throws IllegalArgumentException if the first depreciation is not a 1st of January
   */
  public SingleItemDetails {
    if (firstDepreciationOn != null
        && (firstDepreciationOn.getDayOfMonth() != 1 || firstDepreciationOn.getMonthValue() != 1)) {
      throw new IllegalArgumentException("First depreciation on a 1st of January (019 FR-007)");
    }
    if (price != null) {
      price = price.setScale(2);
    }
  }

  /**
   * Returns the details with another price.
   *
   * @param newPrice the price
   * @return the changed details
   */
  public SingleItemDetails withPrice(BigDecimal newPrice) {
    return new SingleItemDetails(
        mostlyUsedOutside,
        contractingCommunity,
        firstDepreciationOn,
        acquiredOn,
        newPrice,
        model,
        yearOfManufacture,
        registrationPlate,
        serialNumber);
  }

  /**
   * Tells whether one of the details only positions of kind {@code GENERAL} have is present.
   *
   * @return {@code true} if model, year, plate or number is set
   */
  public boolean hasDescription() {
    return model != null
        || yearOfManufacture != null
        || registrationPlate != null
        || serialNumber != null;
  }

  /**
   * Adds the present values to a map of field paths.
   *
   * @param values the target
   * @param prefix the path of the details, ending with a dot
   */
  void putValues(Map<String, String> values, String prefix) {
    values.put(prefix + "mostlyUsedOutside", Boolean.toString(mostlyUsedOutside));
    values.put(prefix + "contractingCommunity", Boolean.toString(contractingCommunity));
    put(values, prefix + "firstDepreciationOn", text(firstDepreciationOn));
    put(values, prefix + "acquiredOn", text(acquiredOn));
    put(values, prefix + "price", price == null ? null : MandateContent.plain(price));
    put(values, prefix + "model", model);
    put(values, prefix + "yearOfManufacture", text(yearOfManufacture));
    put(values, prefix + "registrationPlate", registrationPlate);
    put(values, prefix + "serialNumber", serialNumber);
  }

  /**
   * Converts a value to text.
   *
   * @param value the value, or null
   * @return its text, or null
   */
  private static @Nullable String text(@Nullable Object value) {
    return value == null ? null : value.toString();
  }

  /**
   * Adds a value if present.
   *
   * @param values the target
   * @param field the field path
   * @param value the value, or null
   */
  private static void put(Map<String, String> values, String field, @Nullable String value) {
    if (value != null) {
      values.put(field, value);
    }
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "SingleItemDetails[redacted]";
  }
}
