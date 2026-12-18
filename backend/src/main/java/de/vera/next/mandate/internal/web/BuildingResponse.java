package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.Building;
import java.util.List;

/**
 * A building of a mandate (contracts/openapi.yaml: Building, spec 016). {@link #toString()} names
 * no values.
 *
 * @param id the building ID
 * @param name the name
 */
public record BuildingResponse(String id, String name) {

  /**
   * Converts the buildings in their order (016 FR-006a).
   *
   * @param buildings the stored buildings, the first one first
   * @return the answers in the same order
   */
  static List<BuildingResponse> of(List<Building> buildings) {
    return buildings.stream().map(b -> new BuildingResponse(b.id(), b.name())).toList();
  }

  /**
   * Hides the name.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "BuildingResponse[id=" + id + "]";
  }
}
