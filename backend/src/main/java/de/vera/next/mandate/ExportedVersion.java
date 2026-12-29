package de.vera.next.mandate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A closed version of the insurance certificate in an export (020 FR-015; contracts/api.md:
 * Export). The summary is flat: one entry per changed field, or one per element without field.
 *
 * @param number the number
 * @param validFrom from when it applies
 * @param closedAt when it was closed
 * @param kind {@code NEW}, {@code INCREASE}, {@code DECREASE} or {@code DATA_CHANGE}
 * @param totalSumNew the total of this version, plain with two decimals
 * @param totalSumPrevious the total of the previous version
 * @param summary the entries of the summary, only fields of the kind of export
 * @param liftedAt when the version was lifted, so it no longer counts (045 FR-019), {@code null}
 *     for a version that counts
 * @param liftedReason {@code REVOKED} or {@code RECORDED_IN_ERROR}, with {@code liftedAt}
 */
public record ExportedVersion(
    int number,
    LocalDate validFrom,
    Instant closedAt,
    String kind,
    String totalSumNew,
    String totalSumPrevious,
    List<Entry> summary,
    @Nullable Instant liftedAt,
    @Nullable String liftedReason) {

  /**
   * Copies the summary.
   *
   * @param number number
   * @param validFrom valid from
   * @param closedAt closed at
   * @param kind kind
   * @param totalSumNew total
   * @param totalSumPrevious previous total
   * @param summary entries
   * @param liftedAt lifted at
   * @param liftedReason reason
   */
  public ExportedVersion {
    summary = List.copyOf(summary);
  }

  /**
   * One entry of the summary.
   *
   * @param element {@code POSITION}, {@code GROUP}, {@code BUILDING} or {@code VALUE}
   * @param id the ID of the element, {@code null} for values
   * @param change {@code ADDED}, {@code CHANGED}, {@code RENAMED} or {@code REMOVED}
   * @param name title or name of the element, {@code null} for values
   * @param field the changed field, {@code null} for an element without field
   * @param before the old value
   * @param after the new value
   */
  public record Entry(
      String element,
      @Nullable String id,
      String change,
      @Nullable String name,
      @Nullable String field,
      @Nullable String before,
      @Nullable String after) {

    @Override
    public String toString() {
      return "Entry[" + element + ", " + change + "]";
    }
  }
}
