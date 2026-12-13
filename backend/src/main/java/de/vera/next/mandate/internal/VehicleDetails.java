package de.vera.next.mandate.internal;

import java.time.LocalDate;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Details of a vehicle position (spec 010 FR-011, data-model.md: details bei VEHICLE).
 *
 * <p>At least the registration plate or the vehicle identification number is present. {@link
 * #toString()} names no values, because plate and VIN are personal data.
 *
 * @param registrationPlate the registration plate in upper case
 * @param manufacturer the manufacturer
 * @param model model or type
 * @param vehicleType the type of vehicle
 * @param firstRegistration date of the first registration
 * @param vin the vehicle identification number
 */
public record VehicleDetails(
    @Nullable String registrationPlate,
    @Nullable String manufacturer,
    @Nullable String model,
    @Nullable VehicleType vehicleType,
    @Nullable LocalDate firstRegistration,
    @Nullable String vin) {

  /**
   * Checks that the vehicle can be identified.
   *
   * @throws IllegalArgumentException if neither plate nor VIN is present
   */
  public VehicleDetails {
    if (registrationPlate == null && vin == null) {
      throw new IllegalArgumentException("Registration plate or VIN required (010 FR-011)");
    }
  }

  /**
   * Adds the present values to a map of field paths.
   *
   * @param values the target
   * @param prefix the path of the details, ending with a dot
   */
  void putValues(Map<String, String> values, String prefix) {
    put(values, prefix + "registrationPlate", registrationPlate);
    put(values, prefix + "manufacturer", manufacturer);
    put(values, prefix + "model", model);
    put(values, prefix + "vehicleType", vehicleType == null ? null : vehicleType.name());
    put(
        values,
        prefix + "firstRegistration",
        firstRegistration == null ? null : firstRegistration.toString());
    put(values, prefix + "vin", vin);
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
    return "VehicleDetails[redacted]";
  }
}
