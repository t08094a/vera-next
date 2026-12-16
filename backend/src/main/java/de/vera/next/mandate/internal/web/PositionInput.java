package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * A position as sent over HTTP (contracts/openapi.yaml: PositionInput, spec 010 FR-002).
 *
 * <p>Every value is unchecked text or {@code null}, so that a wrong value becomes a field error.
 * ID, photo and creation time are kept by the system and cannot be passed in. {@link #toString()}
 * names no values.
 *
 * @param kind {@code GENERAL}, {@code VEHICLE} or {@code MACHINE}
 * @param insuredSum the field name of the insured sum
 * @param title the title
 * @param amount the amount per piece, decimal text
 * @param quantity the number of pieces, integer text; missing means 1
 * @param sortOrder the sort order, integer text
 * @param description the description
 * @param internalNote the internal remark
 * @param publicNote the remark for the policyholder
 * @param vehicle the vehicle details, only for {@code VEHICLE}
 * @param machine the machine details, only for {@code MACHINE}
 * @param measure the measure with unit, only for {@code GENERAL} and {@code MACHINE}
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
    @Nullable VehicleInput vehicle,
    @Nullable MachineInput machine,
    @Nullable MeasureInput measure) {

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

  /**
   * Machine details as sent over HTTP (spec 011 FR-002).
   *
   * @param manufacturer the manufacturer
   * @param model the type
   * @param serialNumber chassis or serial number
   * @param yearOfManufacture year of manufacture, integer text
   * @param variant design or version
   * @param machineType the type of machine
   */
  public record MachineInput(
      @Nullable String manufacturer,
      @Nullable String model,
      @Nullable String serialNumber,
      @Nullable String yearOfManufacture,
      @Nullable String variant,
      @Nullable String machineType) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "MachineInput[redacted]";
    }
  }

  /**
   * Measure with unit as sent over HTTP (spec 011 FR-020 to FR-022).
   *
   * @param value the value, decimal text
   * @param unit the unit
   */
  public record MeasureInput(@Nullable String value, @Nullable String unit) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "MeasureInput[redacted]";
    }
  }
}
