package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Tests of the normalization of stored content (spec 016 FR-001, FR-002, FR-004, FR-006a, FR-006b;
 * data-model.md: MandateContent invariants 1 to 7; research R3).
 */
class MandateContentNormalizationTest {

  private static final String HOUSEHOLD = "householdContents";
  private static final String DEAD_STOCK = "deadStock";
  private static final String KITCHEN = "K".repeat(22);
  private static final String LIVING = "L".repeat(22);
  private static final String STABLE = "S".repeat(22);
  private static final String SECOND = "Z".repeat(22);
  private static final BigDecimal SUM = new BigDecimal("100.00");
  private static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * A general position.
   *
   * @param id the ID, one letter
   * @param sum the insured sum
   * @param groupId the group, or null
   * @return the position
   */
  private static Position position(char id, String sum, @Nullable String groupId) {
    return new Position(
        String.valueOf(id).repeat(22),
        PositionKind.GENERAL,
        sum,
        "Titel " + id,
        new BigDecimal("10.00"),
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH,
        groupId);
  }

  /**
   * A group as stored by feature 015, without building.
   *
   * @param id the ID
   * @param sum the insured sum
   * @param kind the kind
   * @param name the name
   * @param sortOrder the sort order, or null
   * @return the group
   */
  private static PositionGroup group015(
      String id, String sum, GroupKind kind, String name, @Nullable Integer sortOrder) {
    return new PositionGroup(id, sum, kind, name, sortOrder, Instant.EPOCH);
  }

  /**
   * Content as stored before feature 016: positions and groups, no buildings.
   *
   * @param positions the positions
   * @param groups the groups
   * @return the content
   */
  private static MandateContent stored015(List<Position> positions, List<PositionGroup> groups) {
    return new MandateContent(
        new MandateContent.Policyholder(null, null, "Erika Muster", null),
        new MandateContent.Address("Musterweg", "1", "80331", "München"),
        false,
        null,
        LocalDate.of(2020, 1, 1),
        null,
        null,
        null,
        null,
        new MandateContent.InsuredSums(SUM, SUM, SUM, SUM, SUM, SUM, SUM, SUM, SUM),
        positions,
        groups);
  }

  /**
   * The same content built again from its own parts, as after a second read.
   *
   * @param content the content
   * @return the content built again
   */
  private static MandateContent again(MandateContent content) {
    return new MandateContent(
        content.policyholder(),
        content.address(),
        content.directDebit(),
        content.bankAccount(),
        content.validFrom(),
        content.memberSince(),
        content.publicNote(),
        content.internalNote(),
        content.vatDeductible(),
        content.insuredSums(),
        content.positions(),
        content.groups(),
        content.buildings());
  }

  /**
   * The household groups of a building in list order.
   *
   * @param content the content
   * @param buildingId the building
   * @return the groups
   */
  private static List<PositionGroup> householdOf(MandateContent content, String buildingId) {
    return content.groups().stream()
        .filter(group -> HOUSEHOLD.equals(group.insuredSum()))
        .filter(group -> buildingId.equals(group.buildingId()))
        .toList();
  }

  /** Content before 010 gets the first building with its two standard groups (US1, FR-002). */
  @Test
  @DisplayName("Inhalt vor 010: erstes Gebäude „Wohnhaus“ mit zwei Standardgruppen")
  void contentWithoutPositions() {
    MandateContent content = stored015(List.of(), List.of());

    assertThat(content.buildings()).containsExactly(Building.first());
    assertThat(householdOf(content, Building.FIRST_BUILDING_ID))
        .extracting(PositionGroup::id, PositionGroup::kind, PositionGroup::name)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                PositionGroup.standardGroupId(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC),
                GroupKind.HOUSEHOLD_MISC,
                "Sonstiges häusliches Inventar"),
            org.assertj.core.groups.Tuple.tuple(
                PositionGroup.standardGroupId(
                    Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_NON_OWNER),
                GroupKind.HOUSEHOLD_NON_OWNER,
                "Nicht Hauseigent. o. häusliches Inventar"));
  }

  /**
   * Content of 015: rooms belong to the first building in their former order without sort order,
   * positions without room go to „Sonstiges häusliches Inventar“, nothing is lost (SC-002).
   */
  @Test
  @DisplayName("Inhalt aus 015: Räume ins erste Gebäude, alte Reihenfolge, Positionen ohne Raum")
  void contentOf015() {
    MandateContent content =
        stored015(
            List.of(
                position('a', HOUSEHOLD, null),
                position('b', HOUSEHOLD, KITCHEN),
                position('c', DEAD_STOCK, STABLE),
                position('d', DEAD_STOCK, null)),
            List.of(
                group015(KITCHEN, HOUSEHOLD, GroupKind.KITCHEN, "Küche", null),
                group015(STABLE, DEAD_STOCK, GroupKind.CATTLE_STABLE, "Rinderstall", 4),
                group015(LIVING, HOUSEHOLD, GroupKind.LIVING_ROOM, "Wohnzimmer", 1)));

    String misc =
        PositionGroup.standardGroupId(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC);
    assertThat(householdOf(content, Building.FIRST_BUILDING_ID))
        .extracting(PositionGroup::id)
        .containsExactly(
            LIVING,
            KITCHEN,
            misc,
            PositionGroup.standardGroupId(
                Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_NON_OWNER));
    assertThat(householdOf(content, Building.FIRST_BUILDING_ID))
        .allMatch(group -> group.sortOrder() == null);
    assertThat(content.groups())
        .filteredOn(group -> group.id().equals(STABLE))
        .singleElement()
        .satisfies(stable -> {
          assertThat(stable.sortOrder()).isEqualTo(4);
          assertThat(stable.buildingId()).isNull();
        });
    assertThat(content.positions())
        .extracting(Position::groupId)
        .containsExactly(misc, KITCHEN, STABLE, null);
    assertThat(content.insuredSums()).isEqualTo(stored015(List.of(), List.of()).insuredSums());
  }

  /** Normalizing twice changes nothing, also not the order; no false change log entries (T-B9). */
  @Test
  @DisplayName("Zweimal normalisieren ändert nichts; keine Scheineinträge im Protokoll")
  void idempotent() {
    MandateContent content =
        stored015(
            List.of(position('a', HOUSEHOLD, null), position('b', HOUSEHOLD, KITCHEN)),
            List.of(
                group015(KITCHEN, HOUSEHOLD, GroupKind.KITCHEN, "Küche", null),
                group015(LIVING, HOUSEHOLD, GroupKind.LIVING_ROOM, "Wohnzimmer", 1)));

    MandateContent read = again(content);

    assertThat(read).isEqualTo(content);
    assertThat(again(read)).isEqualTo(content);
    assertThat(read.values()).isEqualTo(content.values());
  }

  /** The change log knows the buildings and the place of every room (FR-006a, FR-006b). */
  @Test
  @DisplayName("Protokollwerte: Gebäude mit Platz, Räume mit Gebäude und Platz")
  void values() {
    MandateContent content =
        stored015(
            List.of(),
            List.of(
                group015(KITCHEN, HOUSEHOLD, GroupKind.KITCHEN, "Küche", null),
                group015(LIVING, HOUSEHOLD, GroupKind.LIVING_ROOM, "Wohnzimmer", 1)));

    Map<String, String> values = content.values();

    String first = Building.FIRST_BUILDING_ID;
    assertThat(values)
        .containsEntry("buildings." + first + ".name", "Wohnhaus")
        .containsEntry("buildings." + first + ".position", "1")
        .containsEntry("groups." + LIVING + ".position", "1")
        .containsEntry("groups." + KITCHEN + ".position", "2")
        .containsEntry("groups." + KITCHEN + ".buildingId", first)
        .doesNotContainKey(
            "groups."
                + PositionGroup.standardGroupId(first, GroupKind.HOUSEHOLD_MISC)
                + ".position");
  }

  /**
   * A missing standard group of a further building is added with the same ID on every read
   * (research R3).
   */
  @Test
  @DisplayName(
      "Fehlende Standardgruppe eines weiteren Gebäudes: ergänzt, bei jedem Lesen gleiche ID")
  void missingStandardGroup() {
    MandateContent first = stored015(List.of(), List.of());
    List<Building> buildings =
        List.of(first.buildings().get(0), new Building(SECOND, "Altenteil", Instant.EPOCH));
    List<PositionGroup> onlyFirst = householdOf(first, Building.FIRST_BUILDING_ID);

    MandateContent withSecond = first.withBuildings(buildings, onlyFirst, List.of());

    assertThat(householdOf(withSecond, SECOND))
        .extracting(PositionGroup::id)
        .containsExactly(
            PositionGroup.standardGroupId(SECOND, GroupKind.HOUSEHOLD_MISC),
            PositionGroup.standardGroupId(SECOND, GroupKind.HOUSEHOLD_NON_OWNER));
    assertThat(again(withSecond)).isEqualTo(withSecond);
  }

  /** The first building is the first entry of the list; positions without room go there. */
  @Test
  @DisplayName("Erstes Gebäude = erster Eintrag der Liste; Position ohne Raum kommt dorthin")
  void firstBuildingIsFirstInList() {
    MandateContent base = stored015(List.of(), List.of());
    List<Building> buildings =
        List.of(new Building(SECOND, "Altenteil", Instant.EPOCH), base.buildings().get(0));

    MandateContent content =
        base.withBuildings(buildings, base.groups(), List.of(position('a', HOUSEHOLD, null)));

    assertThat(content.buildings().get(0).id()).isEqualTo(SECOND);
    assertThat(content.positions().get(0).groupId())
        .isEqualTo(PositionGroup.standardGroupId(SECOND, GroupKind.HOUSEHOLD_MISC));
  }

  /** JSON stored before 016 has no buildings and no building of a group; it still reads. */
  @Test
  @DisplayName("JSON ohne Gebäude (vor 016) wird gelesen und ergänzt")
  void readsOldJson() {
    MandateContent content =
        stored015(
            List.of(position('a', HOUSEHOLD, null)),
            List.of(group015(KITCHEN, HOUSEHOLD, GroupKind.KITCHEN, "Küche", null)));
    ObjectNode json = JSON.valueToTree(content);
    json.remove("buildings");
    ArrayNode groups = (ArrayNode) json.get("groups");
    for (int i = groups.size() - 1; i >= 0; i--) {
      ObjectNode group = (ObjectNode) groups.get(i);
      if (group.get("kind").asString().startsWith("HOUSEHOLD_")) {
        groups.remove(i);
      } else {
        group.remove("buildingId");
      }
    }
    ((ObjectNode) json.get("positions").get(0)).putNull("groupId");

    MandateContent read = JSON.treeToValue(json, MandateContent.class);

    assertThat(read).isEqualTo(content);
  }
}
