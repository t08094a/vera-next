package de.vera.next.mandate.internal;

import java.util.List;

/**
 * The checked new order of the household contents (spec 016 FR-006a, FR-006b; research R13): all
 * buildings in their new order, each with all its rooms in their new order. Whether the IDs are
 * exactly those of the mandate is checked when applied, in {@link MandateHouseholdOrder}.
 *
 * @param buildings the buildings in the new order
 */
public record HouseholdOrder(List<BuildingRooms> buildings) {

  /**
   * Keeps the lists unmodifiable.
   *
   * @param buildings the buildings
   */
  public HouseholdOrder {
    buildings = List.copyOf(buildings);
  }

  /**
   * One building with its rooms.
   *
   * @param buildingId the building
   * @param roomIds its rooms in the new order
   */
  public record BuildingRooms(String buildingId, List<String> roomIds) {

    /**
     * Keeps the list unmodifiable.
     *
     * @param buildingId the building
     * @param roomIds the rooms
     */
    public BuildingRooms {
      roomIds = List.copyOf(roomIds);
    }
  }
}
