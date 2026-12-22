package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What a version of the insurance certificate changed against the state at its beginning (020
 * FR-011; data-model.md: VersionSummary). Net: only the end state counts (FR-007). {@link
 * #toString()} names no values.
 *
 * @param positions added, changed and removed positions
 * @param groups added, renamed and removed groups and rooms
 * @param buildings added, renamed and removed buildings
 * @param values changed single values and statements of the certificate
 * @param totals the total insured sum before and after
 */
public record VersionSummary(
    List<ItemChange> positions,
    List<NamedChange> groups,
    List<NamedChange> buildings,
    List<FieldChange> values,
    Totals totals) {

  /**
   * Creates the summary with unmodifiable copies.
   *
   * @param positions the position changes
   * @param groups the group changes
   * @param buildings the building changes
   * @param values the value changes
   * @param totals the totals
   */
  public VersionSummary {
    positions = List.copyOf(positions);
    groups = List.copyOf(groups);
    buildings = List.copyOf(buildings);
    values = List.copyOf(values);
  }

  /**
   * Whether nothing changed; then a version cannot be closed (FR-005).
   *
   * @return {@code true} without any entry
   */
  public boolean isEmpty() {
    return positions.isEmpty() && groups.isEmpty() && buildings.isEmpty() && values.isEmpty();
  }

  /** Kind of a change. */
  public enum Change {
    /** New in this version. */
    ADDED,
    /** Fields changed (positions). */
    CHANGED,
    /** Renamed (groups, rooms, buildings). */
    RENAMED,
    /** Removed in this version. */
    REMOVED
  }

  /**
   * The change of a position.
   *
   * @param id the ID of the position
   * @param change added, changed or removed
   * @param title the title, the new one unless removed
   * @param fields the changed fields with old and new value; for added and removed positions all
   *     fields
   */
  public record ItemChange(String id, Change change, String title, List<FieldChange> fields) {

    /**
     * Creates the change with an unmodifiable copy of the fields.
     *
     * @param id the ID
     * @param change the kind
     * @param title the title
     * @param fields the fields
     */
    public ItemChange {
      fields = List.copyOf(fields);
    }

    @Override
    public String toString() {
      return "ItemChange[id=" + id + ", change=" + change + "]";
    }
  }

  /**
   * The change of a group, room or building.
   *
   * @param id the ID
   * @param change added, renamed or removed
   * @param name the current name, the old one if removed
   * @param before the old name, if any
   * @param after the new name, if any
   */
  public record NamedChange(
      String id, Change change, String name, @Nullable String before, @Nullable String after) {

    @Override
    public String toString() {
      return "NamedChange[id=" + id + ", change=" + change + "]";
    }
  }

  /**
   * A changed field.
   *
   * @param field the field path, for example {@code amount} or {@code publicNote}
   * @param before the old value, or {@code null}
   * @param after the new value, or {@code null}
   */
  public record FieldChange(String field, @Nullable String before, @Nullable String after) {

    @Override
    public String toString() {
      return "FieldChange[" + field + "]";
    }
  }

  /**
   * The total insured sum before and after.
   *
   * @param before the total of the state at the beginning
   * @param after the total of the end state
   */
  public record Totals(BigDecimal before, BigDecimal after) {

    @Override
    public String toString() {
      return "Totals[redacted]";
    }
  }

  @Override
  public String toString() {
    return "VersionSummary[positions="
        + positions.size()
        + ", groups="
        + groups.size()
        + ", buildings="
        + buildings.size()
        + ", values="
        + values.size()
        + "]";
  }
}
