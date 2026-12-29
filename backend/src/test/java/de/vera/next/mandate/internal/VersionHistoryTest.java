package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateVersions.ClosedVersion;
import de.vera.next.mandate.internal.VersionSummary.Change;
import de.vera.next.mandate.internal.VersionSummary.ItemChange;
import de.vera.next.mandate.internal.VersionSummary.NamedChange;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** History derived from the summaries (020 FR-008, research R5; tasks.md T022). */
class VersionHistoryTest {

  private static final BigDecimal ZERO = new BigDecimal("0.00");

  /** Example of #54 and a renamed room: events per element in version order. */
  @Test
  @DisplayName("Beispiel aus #54 und umbenannter Raum: Ereignisse je Element")
  void example54() {
    List<ClosedVersion> versions =
        List.of(
            closed(
                1,
                List.of(item("pos1", Change.ADDED), item("pos2", Change.ADDED)),
                List.of(new NamedChange("r1", Change.ADDED, "Küche", null, "Küche"))),
            closed(
                2,
                List.of(item("pos1", Change.REMOVED), item("pos5", Change.ADDED)),
                List.of(new NamedChange("r1", Change.RENAMED, "Wohnküche", "Küche", "Wohnküche"))),
            closed(
                3, List.of(item("pos5", Change.REMOVED), item("pos2", Change.CHANGED)), List.of()));

    List<VersionHistory.Item> history = VersionHistory.of(versions);

    assertThat(events(history, "pos1")).containsExactly("1:ADDED", "2:REMOVED");
    assertThat(events(history, "pos2")).containsExactly("1:ADDED", "3:CHANGED");
    assertThat(events(history, "pos5")).containsExactly("2:ADDED", "3:REMOVED");
    assertThat(events(history, "r1")).containsExactly("1:ADDED", "2:RENAMED");
    assertThat(history)
        .filteredOn(item -> item.id().equals("r1"))
        .extracting(VersionHistory.Item::name)
        .containsExactly("Wohnküche");
  }

  /**
   * The events of an element as „number:change“.
   *
   * @param history the history
   * @param id the element
   * @return the events
   */
  private static List<String> events(List<VersionHistory.Item> history, String id) {
    return history.stream()
        .filter(item -> item.id().equals(id))
        .flatMap(item -> item.events().stream())
        .map(event -> event.versionNumber() + ":" + event.change())
        .toList();
  }

  /**
   * A position change without fields.
   *
   * @param id the position
   * @param change the change
   * @return the entry
   */
  private static ItemChange item(String id, Change change) {
    return new ItemChange(id, change, "Titel " + id, List.of());
  }

  /**
   * A closed version with a summary.
   *
   * @param number the number
   * @param positions the position changes
   * @param groups the group changes
   * @return the version
   */
  private static ClosedVersion closed(
      int number, List<ItemChange> positions, List<NamedChange> groups) {
    VersionSummary summary =
        new VersionSummary(
            positions, groups, List.of(), List.of(), new VersionSummary.Totals(ZERO, ZERO));
    MandateVersion version =
        new MandateVersion(
            "v" + number,
            "m",
            number,
            Instant.EPOCH,
            Instant.ofEpochSecond(number),
            LocalDate.of(2026, 1, number),
            VersionKind.DATA_CHANGE,
            ZERO,
            ZERO,
            new byte[0],
            new byte[0],
            null);
    return new ClosedVersion(12345, version, summary, null, null);
  }
}
