package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests of groups of positions (spec 015 FR-001, FR-002; data-model.md: PositionGroup). */
class PositionGroupTest {

  /** ID of the test group. */
  private static final String ID = "G".repeat(22);

  /** Rooms only under 4, stables only under 2a, „Gruppe“ under every sum with positions. */
  @Test
  @DisplayName("Räume nur unter 4, Ställe nur unter 2a, Gruppe unter jeder Summe mit Positionen")
  void kindsPerSum() {
    assertThat(GroupKind.KITCHEN.allowedFor("householdContents")).isTrue();
    assertThat(GroupKind.KITCHEN.allowedFor("deadStock")).isFalse();
    assertThat(GroupKind.CATTLE_STABLE.allowedFor("deadStock")).isTrue();
    assertThat(GroupKind.CATTLE_STABLE.allowedFor("deadStockCommercial")).isFalse();
    assertThat(GroupKind.GENERAL.allowedFor("livestock")).isTrue();
    assertThat(GroupKind.GENERAL.allowedFor("harvestValue")).isTrue();
    assertThat(GroupKind.GENERAL.allowedFor("fireBrigadeCosts")).isFalse();
    assertThat(GroupKind.groupsAllowed("unknown")).isFalse();
  }

  /** The standard kinds exist only under 4 and only they are standard (016 FR-001). */
  @Test
  @DisplayName("Standardarten nur unter 4; nur sie sind Standardgruppen")
  void standardKinds() {
    assertThat(GroupKind.HOUSEHOLD_MISC.isStandard()).isTrue();
    assertThat(GroupKind.HOUSEHOLD_NON_OWNER.isStandard()).isTrue();
    assertThat(GroupKind.KITCHEN.isStandard()).isFalse();
    assertThat(GroupKind.GENERAL.isStandard()).isFalse();
    assertThat(GroupKind.HOUSEHOLD_MISC.allowedFor("householdContents")).isTrue();
    assertThat(GroupKind.HOUSEHOLD_MISC.allowedFor("deadStock")).isFalse();
    assertThat(GroupKind.HOUSEHOLD_NON_OWNER.allowedFor("livestock")).isFalse();
    assertThat(GroupKind.HOUSEHOLD_MISC.standardName()).isEqualTo("Sonstiges häusliches Inventar");
    assertThat(GroupKind.HOUSEHOLD_NON_OWNER.standardName())
        .isEqualTo("Nicht Hauseigent. o. häusliches Inventar");
  }

  /** The ID of a standard group follows from building and kind (016 research R3). */
  @Test
  @DisplayName("ID einer Standardgruppe: aus Gebäude-ID und Art abgeleitet, immer gleich")
  void standardGroupId() {
    String building = "B".repeat(22);
    String misc = PositionGroup.standardGroupId(building, GroupKind.HOUSEHOLD_MISC);

    assertThat(misc).matches("[A-Za-z0-9_-]{22}");
    assertThat(PositionGroup.standardGroupId(building, GroupKind.HOUSEHOLD_MISC)).isEqualTo(misc);
    assertThat(PositionGroup.standardGroupId(building, GroupKind.HOUSEHOLD_NON_OWNER))
        .isNotEqualTo(misc);
    assertThat(PositionGroup.standardGroupId("C".repeat(22), GroupKind.HOUSEHOLD_MISC))
        .isNotEqualTo(misc);
  }

  /** A standard group of a building carries its fixed name and no sort order. */
  @Test
  @DisplayName("Standardgruppe eines Gebäudes: feste Bezeichnung, keine Sortierreihenfolge")
  void standardGroup() {
    String building = "B".repeat(22);

    PositionGroup group = PositionGroup.standard(building, GroupKind.HOUSEHOLD_NON_OWNER);

    assertThat(group.id())
        .isEqualTo(PositionGroup.standardGroupId(building, GroupKind.HOUSEHOLD_NON_OWNER));
    assertThat(group.insuredSum()).isEqualTo("householdContents");
    assertThat(group.name()).isEqualTo("Nicht Hauseigent. o. häusliches Inventar");
    assertThat(group.sortOrder()).isNull();
    assertThat(group.buildingId()).isEqualTo(building);
  }

  /** The building of a room is part of the change log. */
  @Test
  @DisplayName("Gebäude eines Raums im Änderungsprotokoll")
  void buildingInValues() {
    Map<String, String> values = new LinkedHashMap<>();
    new PositionGroup(
            ID,
            "householdContents",
            GroupKind.KITCHEN,
            "Küche",
            null,
            Instant.EPOCH,
            "B".repeat(22))
        .putValues(values);

    assertThat(values).containsEntry("groups." + ID + ".buildingId", "B".repeat(22));
  }

  /** A kind that does not fit the sum is refused. */
  @Test
  @DisplayName("Art passend zur Summe, sonst abgelehnt")
  void kindMustFit() {
    assertThatThrownBy(() ->
            new PositionGroup(ID, "deadStock", GroupKind.KITCHEN, "Küche", null, Instant.EPOCH))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Values for the change log; no values in {@code toString}. */
  @Test
  @DisplayName("Werte fürs Änderungsprotokoll, toString ohne Werte")
  void values() {
    Map<String, String> values = new LinkedHashMap<>();
    new PositionGroup(
            ID, "deadStock", GroupKind.CATTLE_STABLE, "Rinderstall Nord", 3, Instant.EPOCH)
        .putValues(values);
    new PositionGroup(
            ID.replace('G', 'H'), "livestock", GroupKind.GENERAL, "Milchvieh", null, Instant.EPOCH)
        .putValues(values);

    assertThat(values)
        .containsEntry("groups." + ID + ".insuredSum", "deadStock")
        .containsEntry("groups." + ID + ".kind", "CATTLE_STABLE")
        .containsEntry("groups." + ID + ".name", "Rinderstall Nord")
        .containsEntry("groups." + ID + ".sortOrder", "3")
        .doesNotContainKey("groups." + "H".repeat(22) + ".sortOrder");
    assertThat(
            new PositionGroup(ID, "livestock", GroupKind.GENERAL, "Milchvieh", null, Instant.EPOCH)
                .toString())
        .doesNotContain("Milchvieh");
  }
}
