package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.VersionSummary;
import java.util.List;

/**
 * The summary of a version (020 FR-011; contracts/api.md: VersionSummary); totals as plain amounts
 * with two decimal places like all amounts of the API.
 *
 * @param positions added, changed and removed positions with fields old and new
 * @param groups added, renamed and removed groups and rooms
 * @param buildings added, renamed and removed buildings
 * @param values changed single values and statements
 * @param totals the total insured sum before and after
 */
public record VersionSummaryResponse(
    List<VersionSummary.ItemChange> positions,
    List<VersionSummary.NamedChange> groups,
    List<VersionSummary.NamedChange> buildings,
    List<VersionSummary.FieldChange> values,
    Totals totals) {

  /**
   * The totals.
   *
   * @param before the total at the beginning
   * @param after the total at the end
   */
  public record Totals(String before, String after) {}

  /**
   * Converts a summary.
   *
   * @param summary the summary
   * @return the answer
   */
  static VersionSummaryResponse of(VersionSummary summary) {
    return new VersionSummaryResponse(
        summary.positions(),
        summary.groups(),
        summary.buildings(),
        summary.values(),
        new Totals(
            MandateContent.plain(summary.totals().before()),
            MandateContent.plain(summary.totals().after())));
  }
}
