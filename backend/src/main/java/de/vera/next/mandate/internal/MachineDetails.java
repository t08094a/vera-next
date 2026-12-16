package de.vera.next.mandate.internal;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Details of a machine position (spec 011 FR-002).
 *
 * <p>The manufacturer is always present. {@link #toString()} names no values.
 *
 * @param manufacturer the manufacturer (Fabrikat)
 * @param model the type
 * @param serialNumber chassis or serial number in upper case
 * @param yearOfManufacture year of manufacture (Baujahr)
 * @param variant the design or version (Ausführung)
 * @param machineType the type of machine
 */
public record MachineDetails(
    String manufacturer,
    @Nullable String model,
    @Nullable String serialNumber,
    @Nullable Integer yearOfManufacture,
    @Nullable String variant,
    @Nullable MachineType machineType) {

  /**
   * Adds the present values to a map of field paths.
   *
   * @param values the target
   * @param prefix the path of the details, ending with a dot
   */
  void putValues(Map<String, String> values, String prefix) {
    values.put(prefix + "manufacturer", manufacturer);
    put(values, prefix + "model", model);
    put(values, prefix + "serialNumber", serialNumber);
    put(
        values,
        prefix + "yearOfManufacture",
        yearOfManufacture == null ? null : yearOfManufacture.toString());
    put(values, prefix + "variant", variant);
    put(values, prefix + "machineType", machineType == null ? null : machineType.name());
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
    return "MachineDetails[redacted]";
  }
}
