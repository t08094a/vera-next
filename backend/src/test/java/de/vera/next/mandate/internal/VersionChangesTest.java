package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import de.vera.next.mandate.internal.VersionSummary.Change;
import de.vera.next.mandate.internal.VersionSummary.FieldChange;
import de.vera.next.mandate.internal.VersionSummary.ItemChange;
import de.vera.next.mandate.internal.VersionSummary.NamedChange;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Net comparison of two states of the insurance certificate (020 FR-007, FR-011; research R4). */
class VersionChangesTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  /** Example of issue #54 step by step: V1, V2, V3. */
  @Test
  @DisplayName("Beispiel aus #54: V1 neu Pos1–4; V2 entfernt Pos1, ändert Pos3, neu Pos5; V3 …")
  void example54() {
    MandateContent v1 =
        content(
            List.of(
                position("pos1", "Pos1", "100"),
                position("pos2", "Pos2", "200"),
                position("pos3", "Pos3", "300"),
                position("pos4", "Pos4", "400")));
    MandateContent v2 =
        v1.withPositions(
            List.of(
                position("pos2", "Pos2", "200"),
                position("pos3", "Pos3", "350"),
                position("pos4", "Pos4", "400"),
                position("pos5", "Pos5", "500")));
    MandateContent v3 =
        v2.withPositions(
            List.of(
                position("pos2", "Pos2 neu", "200"),
                position("pos3", "Pos3", "350"),
                position("pos4", "Pos4", "400")));

    assertThat(VersionChanges.between(null, v1).positions())
        .extracting(ItemChange::id, ItemChange::change)
        .containsExactly(
            tuple("pos1", Change.ADDED),
            tuple("pos2", Change.ADDED),
            tuple("pos3", Change.ADDED),
            tuple("pos4", Change.ADDED));
    assertThat(VersionChanges.between(v1, v2).positions())
        .extracting(ItemChange::id, ItemChange::change)
        .containsExactlyInAnyOrder(
            tuple("pos1", Change.REMOVED),
            tuple("pos3", Change.CHANGED),
            tuple("pos5", Change.ADDED));
    assertThat(VersionChanges.between(v2, v3).positions())
        .extracting(ItemChange::id, ItemChange::change)
        .containsExactlyInAnyOrder(tuple("pos5", Change.REMOVED), tuple("pos2", Change.CHANGED));
  }

  /** A changed field appears with old and new value; untouched fields do not. */
  @Test
  @DisplayName("Geänderte Felder mit alt und neu, unveränderte nicht")
  void changedFields() {
    MandateContent base = content(List.of(position("pos3", "Pos3", "300")));
    MandateContent draft = base.withPositions(List.of(position("pos3", "Pos3", "350")));

    ItemChange change = VersionChanges.between(base, draft).positions().getFirst();
    assertThat(change.title()).isEqualTo("Pos3");
    assertThat(change.fields())
        .extracting(FieldChange::field, FieldChange::before, FieldChange::after)
        .containsExactly(tuple("amount", "300.00", "350.00"));
    VersionSummary summary = VersionChanges.between(base, draft);
    assertThat(summary.totals().before()).isEqualByComparingTo("300");
    assertThat(summary.totals().after()).isEqualByComparingTo("350");
  }

  /** Created and removed again, or changed back: nothing appears (FR-007). */
  @Test
  @DisplayName("Angelegt und entfernt oder zurückgeändert: kein Eintrag")
  void net() {
    MandateContent base = content(List.of(position("pos1", "Pos1", "100")));
    // Between the two states the user changed pos1 and created pos9; only the end state counts.
    MandateContent draft = base.withPositions(List.of(position("pos1", "Pos1", "100")));

    VersionSummary summary = VersionChanges.between(base, draft);
    assertThat(summary.positions()).isEmpty();
    assertThat(summary.isEmpty()).isTrue();
  }

  /** Photo and sort order are no content of the certificate; the group is shown by name. */
  @Test
  @DisplayName("Foto und Sortierung zählen nicht; Gruppenwechsel mit Namen")
  void groupByName() {
    PositionGroup stable = group("g1", "Kuhstall");
    PositionGroup barn = group("g2", "Scheune");
    MandateContent base =
        content(List.of(position("pos1", "Pos1", "100").withGroup("g1")), List.of(stable, barn));
    MandateContent draft =
        base.withGroups(
            List.of(stable, barn),
            List.of(position("pos1", "Pos1", "100").withGroup("g2").withPhoto("photo")));

    assertThat(VersionChanges.between(base, draft).positions().getFirst().fields())
        .extracting(FieldChange::field, FieldChange::before, FieldChange::after)
        .containsExactly(tuple("group", "Kuhstall", "Scheune"));
  }

  /**
   * 037: the template is no content of the certificate, neither when it appears nor when it goes.
   */
  @Test
  @DisplayName("037: die Vorlage einer Position zählt nicht als Änderung")
  void templateIsNoChange() {
    Position free = position("pos1", "Pflug", "100");
    MandateContent base = content(List.of(free));
    MandateContent draft =
        base.withPositions(List.of(free.withTemplate("t".repeat(22)).withAmount(free.amount())));

    assertThat(draft.positions().getFirst().templateId()).isEqualTo("t".repeat(22));
    assertThat(VersionChanges.between(base, draft).isEmpty()).isTrue();
    assertThat(VersionChanges.between(draft, base).isEmpty()).isTrue();
  }

  /** 037: the reduction after the retention period removes the template, but not the position. */
  @Test
  @DisplayName("037: die Kürzung entfernt die Vorlage einer Position")
  void reductionRemovesTheTemplate() {
    MandateContent stored =
        content(List.of(position("pos1", "Pflug", "100").withTemplate("t".repeat(22))));

    Position reduced = MandateRetentionService.withoutNotMandatory(stored).positions().getFirst();

    assertThat(reduced.title()).isEqualTo("Pflug");
    assertThat(reduced.templateId()).isNull();
  }

  /** Groups, rooms and buildings are entries of their own: added, renamed, removed (FR-011). */
  @Test
  @DisplayName("Gruppen, Räume, Gebäude neu, umbenannt, entfernt")
  void groupsAndBuildings() {
    PositionGroup stable = group("g1", "Kuhstall");
    PositionGroup barn = group("g2", "Scheune");
    MandateContent base = content(List.of(), List.of(stable, barn));
    Building second = new Building("b".repeat(22), "Altenteil", Instant.EPOCH);
    List<Building> buildings = new ArrayList<>(base.buildings());
    buildings.add(second);
    List<PositionGroup> groups = new ArrayList<>(base.groups());
    groups.remove(barn);
    groups.remove(stable);
    groups.add(group("g1", "Rinderstall"));
    groups.add(group("g3", "Maschinenhalle"));
    MandateContent draft = base.withBuildings(buildings, groups, List.of());

    VersionSummary summary = VersionChanges.between(base, draft);
    assertThat(summary.groups())
        .filteredOn(g -> g.id().startsWith("g"))
        .extracting(NamedChange::id, NamedChange::change, NamedChange::before, NamedChange::after)
        .containsExactlyInAnyOrder(
            tuple("g1", Change.RENAMED, "Kuhstall", "Rinderstall"),
            tuple("g2", Change.REMOVED, "Scheune", null),
            tuple("g3", Change.ADDED, null, "Maschinenhalle"));
    assertThat(summary.buildings())
        .extracting(NamedChange::id, NamedChange::change, NamedChange::name)
        .containsExactly(tuple("b".repeat(22), Change.ADDED, "Altenteil"));
  }

  /** Single values, statements, name and public remark are part of the certificate. */
  @Test
  @DisplayName("Einzelwerte, optierend, gewerblich, Name, öffentliche Bemerkung")
  void values() {
    MandateContent base = content(List.of());
    MandateContent draft =
        new MandateContent(
            new MandateContent.Policyholder("Huber GbR", "Hans", "Huber", null),
            base.address(),
            base.directDebit(),
            base.bankAccount(),
            base.validFrom(),
            base.memberSince(),
            "neue Bemerkung",
            "intern geändert",
            Boolean.TRUE,
            new MandateContent.InsuredSums(
                ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, new BigDecimal("1000"), ZERO, ZERO),
            base.positions(),
            base.groups(),
            base.buildings(),
            Boolean.TRUE);

    assertThat(VersionChanges.between(base, draft).values())
        .extracting(FieldChange::field, FieldChange::before, FieldChange::after)
        .containsExactlyInAnyOrder(
            tuple("policyholder.company", null, "Huber GbR"),
            tuple("policyholder.firstName", null, "Hans"),
            tuple("policyholder.lastName", "Hof Alt", "Huber"),
            tuple("publicNote", null, "neue Bemerkung"),
            tuple("vatDeductible", null, "true"),
            tuple("commercialOperation", null, "true"),
            tuple("insuredSums.precautionaryCover", "0.00", "1000.00"));
  }

  /**
   * A position under Totes Inventar.
   *
   * @param id the ID
   * @param title the title
   * @param amount the amount
   * @return the position
   */
  private static Position position(String id, String title, String amount) {
    return new Position(
        id,
        PositionKind.GENERAL,
        "deadStock",
        title,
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
        null);
  }

  /**
   * A free group under Totes Inventar.
   *
   * @param id the ID
   * @param name the name
   * @return the group
   */
  private static PositionGroup group(String id, String name) {
    return new PositionGroup(id, "deadStock", GroupKind.GENERAL, name, null, Instant.EPOCH, null);
  }

  /**
   * Content with positions and without free groups.
   *
   * @param positions the positions
   * @return the content
   */
  private static MandateContent content(List<Position> positions) {
    return content(positions, List.of());
  }

  /**
   * Content with positions and groups; the sums follow the positions.
   *
   * @param positions the positions
   * @param groups the groups
   * @return the content
   */
  private static MandateContent content(List<Position> positions, List<PositionGroup> groups) {
    MandateContent empty =
        new MandateContent(
            new MandateContent.Policyholder(null, null, "Hof Alt", null),
            new MandateContent.Address("Musterweg", "1", "80331", "München"),
            false,
            null,
            LocalDate.of(2026, 1, 1),
            null,
            null,
            null,
            null,
            new MandateContent.InsuredSums(ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO, ZERO));
    return empty.withGroups(groups, positions);
  }
}
