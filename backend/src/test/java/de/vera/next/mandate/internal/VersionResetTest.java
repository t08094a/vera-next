package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.VersionReset.Kind;
import de.vera.next.shared.ValidationFailedException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reset of one element of an open version (020 FR-010, #55; tasks.md T026). */
class VersionResetTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  /** A changed position gets its old values; a new one is removed; a removed one comes back. */
  @Test
  @DisplayName("Position: geändert → alt, neu → entfernt, entfernt → wieder da")
  void positions() {
    MandateContent base = content(List.of(group("g1", "Kuhstall")), position("p1", "g1", "100"));
    MandateContent draft =
        base.withGroups(
            base.groups(), List.of(position("p1", "g1", "150"), position("p2", "g1", "5")));

    MandateContent changedBack = VersionReset.apply(base, draft, Kind.POSITION, "p1");
    assertThat(changedBack.positions())
        .extracting(Position::id, p -> p.amount().toPlainString())
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("p1", "100.00"),
            org.assertj.core.groups.Tuple.tuple("p2", "5.00"));
    MandateContent withoutNew = VersionReset.apply(base, changedBack, Kind.POSITION, "p2");
    assertThat(VersionChanges.between(base, withoutNew).isEmpty()).isTrue();

    MandateContent removed = base.withGroups(base.groups(), List.of());
    assertThat(VersionReset.apply(base, removed, Kind.POSITION, "p1").positions())
        .extracting(Position::id)
        .containsExactly("p1");
  }

  /** Unknown or unchanged elements are rejected with a field error. */
  @Test
  @DisplayName("unbekannt oder unverändert: NOT_CHANGED")
  void notChanged() {
    MandateContent base = content(List.of(group("g1", "Kuhstall")), position("p1", "g1", "100"));
    assertThatThrownBy(() -> VersionReset.apply(base, base, Kind.POSITION, "p1"))
        .isInstanceOf(ValidationFailedException.class);
    assertThatThrownBy(() -> VersionReset.apply(base, base, Kind.GROUP, "unknown"))
        .isInstanceOf(ValidationFailedException.class);
  }

  /** A removed group comes back with its positions; a new group goes with its new positions. */
  @Test
  @DisplayName(
      "Gruppe: entfernt mit Positionen zurück, neu mit neuen Positionen entfernt, umbenannt")
  void groups() {
    MandateContent base = content(List.of(group("g1", "Kuhstall")), position("p1", "g1", "100"));
    MandateContent removed = base.withGroups(List.of(), List.of());
    MandateContent restored = VersionReset.apply(base, removed, Kind.GROUP, "g1");
    assertThat(VersionChanges.between(base, restored).isEmpty()).isTrue();

    List<PositionGroup> groups = new ArrayList<>(base.groups());
    groups.add(group("g2", "Scheune"));
    List<Position> positions = new ArrayList<>(base.positions());
    positions.add(position("p2", "g2", "5"));
    MandateContent added = base.withGroups(groups, positions);
    MandateContent withoutGroup = VersionReset.apply(base, added, Kind.GROUP, "g2");
    assertThat(VersionChanges.between(base, withoutGroup).isEmpty()).isTrue();

    MandateContent renamed = base.withGroups(List.of(group("g1", "Rinderstall")), base.positions());
    assertThat(VersionReset.apply(base, renamed, Kind.GROUP, "g1").groups())
        .filteredOn(g -> g.id().equals("g1"))
        .extracting(PositionGroup::name)
        .containsExactly("Kuhstall");
  }

  /** A new building is removed, a renamed one gets its old name. */
  @Test
  @DisplayName("Gebäude: neu entfernt, umbenannt zurück")
  void buildings() {
    MandateContent base = content(List.of(), null);
    List<Building> buildings = new ArrayList<>(base.buildings());
    buildings.add(new Building("b".repeat(22), "Altenteil", Instant.EPOCH));
    MandateContent added = base.withBuildings(buildings, base.groups(), base.positions());
    assertThat(VersionReset.apply(base, added, Kind.BUILDING, "b".repeat(22)).buildings())
        .extracting(Building::id)
        .doesNotContain("b".repeat(22));

    List<Building> renamed = new ArrayList<>();
    for (Building building : base.buildings()) {
      renamed.add(new Building(building.id(), "Neues Haus", building.createdAt()));
    }
    MandateContent draft = base.withBuildings(renamed, base.groups(), base.positions());
    assertThat(
            VersionReset.apply(base, draft, Kind.BUILDING, Building.FIRST_BUILDING_ID).buildings())
        .extracting(Building::name)
        .containsExactly(Building.FIRST_NAME);
  }

  /**
   * A position in a group of the dead stock.
   *
   * @param id the ID
   * @param groupId the group
   * @param amount the amount
   * @return the position
   */
  private static Position position(String id, String groupId, String amount) {
    return new Position(
            id,
            PositionKind.GENERAL,
            "deadStock",
            "Titel " + id,
            new BigDecimal(amount),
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
            null)
        .withGroup(groupId);
  }

  /**
   * A free group of the dead stock.
   *
   * @param id the ID
   * @param name the name
   * @return the group
   */
  private static PositionGroup group(String id, String name) {
    return new PositionGroup(id, "deadStock", GroupKind.GENERAL, name, null, Instant.EPOCH, null);
  }

  /**
   * Content with groups and at most one position.
   *
   * @param groups the groups
   * @param position the position, or null
   * @return the content
   */
  private static MandateContent content(List<PositionGroup> groups, Position position) {
    MandateContent empty =
        new MandateContent(
            new MandateContent.Policyholder(null, null, "Hof", null),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2026, 1, 1),
            null,
            null,
            null,
            null,
            new MandateContent.InsuredSums(ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO));
    return empty.withGroups(groups, position == null ? List.of() : List.of(position));
  }
}
