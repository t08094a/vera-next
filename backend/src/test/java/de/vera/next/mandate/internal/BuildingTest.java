package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of buildings (spec 016 FR-006; data-model.md: Building). */
class BuildingTest {

  /** ID of the test building. */
  private static final String ID = "B".repeat(22);

  /** Values for the change log: name and place in the order of the buildings. */
  @Test
  @DisplayName("Werte fürs Änderungsprotokoll: Bezeichnung und Platz in der Reihenfolge")
  void values() {
    Map<String, String> values = new LinkedHashMap<>();

    new Building(ID, "Altenteil Oma", Instant.EPOCH).putValues(values, 2);

    assertThat(values)
        .containsEntry("buildings." + ID + ".name", "Altenteil Oma")
        .containsEntry("buildings." + ID + ".position", "2")
        .hasSize(2);
  }

  /** The name is mandate content and does not show in {@code toString}. */
  @Test
  @DisplayName("toString ohne Bezeichnung")
  void toStringHidesName() {
    assertThat(new Building(ID, "Altenteil Oma", Instant.EPOCH).toString())
        .doesNotContain("Altenteil")
        .contains(ID);
  }

  /** The first building of content without buildings has a fixed ID and the name „Wohnhaus“. */
  @Test
  @DisplayName("Erstes Gebäude: feste ID und „Wohnhaus“")
  void firstBuilding() {
    Building first = Building.first();

    assertThat(first.id()).isEqualTo(Building.FIRST_BUILDING_ID).hasSize(22);
    assertThat(first.name()).isEqualTo("Wohnhaus");
    assertThat(first).isEqualTo(Building.first());
  }
}
