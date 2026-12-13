package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * A position as sent over HTTP (contracts/openapi.yaml: PositionInput, spec 010 FR-002).
 *
 * <p>Every value is unchecked text or {@code null}, so that a wrong value becomes a field error.
 * ID, photo and creation time are kept by the system and cannot be passed in. {@link #toString()}
 * names no values.
 *
 * @param kind {@code GENERAL} or {@code VEHICLE}
 * @param insuredSum the field name of the insured sum
 * @param title the title
 * @param amount the amount per piece, decimal text
 * @param quantity the number of pieces, integer text; missing means 1
 * @param sortOrder the sort order, integer text
 * @param description the description
 * @param internalNote the internal remark
 * @param publicNote the remark for the policyholder
 * @param vehicle the vehicle details, only for {@code VEHICLE}
 */
public record PositionInput(
    @Nullable String kind,
    @Nullable String insuredSum,
    @Nullable String title,
    @Nullable String amount,
    @Nullable String quantity,
    @Nullable String sortOrder,
    @Nullable String description,
    @Nullable String internalNote,
    @Nullable String publicNote,
    @Nullable VehicleInput vehicle) {

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "PositionInput[redacted]";
  }

  /**
   * Vehicle details as sent over HTTP.
   *
   * @param registrationPlate the registration plate
   * @param manufacturer the manufacturer
   * @param model model or type
   * @param vehicleType the type of vehicle
   * @param firstRegistration date of the first registration, ISO date
   * @param vin the vehicle identification number
   */
  public record VehicleInput(
      @Nullable String registrationPlate,
      @Nullable String manufacturer,
      @Nullable String model,
      @Nullable String vehicleType,
      @Nullable String firstRegistration,
      @Nullable String vin) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "VehicleInput[redacted]";
    }
  }
}
