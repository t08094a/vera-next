package de.vera.next.mandate.internal.web;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The new order of the household contents as sent over HTTP (contracts/openapi.yaml:
 * HouseholdOrderInput, spec 016 FR-006a, FR-006b; research R13): all buildings in their new order,
 * each with all its rooms in their new order, without the standard groups. Every value is
 * unchecked. {@link #toString()} names no values.
 *
 * @param buildings the buildings in the new order
 */
public record HouseholdOrderInput(@Nullable List<BuildingRooms> buildings) {

  /**
   * One building with its rooms.
   *
   * @param buildingId the building
   * @param roomIds its rooms in the new order
   */
  public record BuildingRooms(@Nullable String buildingId, @Nullable List<String> roomIds) {}

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "HouseholdOrderInput[redacted]";
  }
}
