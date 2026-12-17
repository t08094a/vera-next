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
