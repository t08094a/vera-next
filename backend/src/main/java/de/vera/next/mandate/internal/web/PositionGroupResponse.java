package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.PositionGroup;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A position group of a mandate (contracts/openapi.yaml: PositionGroup, spec 015). {@link
 * #toString()} names no values.
 *
 * @param id the group ID
 * @param insuredSum the field name of the insured sum
 * @param kind the kind
 * @param name the name
 * @param sortOrder the sort order, integer text
 * @param buildingId the building of a group under the household contents (016)
 */
public record PositionGroupResponse(
    String id,
    String insuredSum,
    String kind,
    String name,
    @Nullable String sortOrder,
    @Nullable String buildingId) {

  /**
   * Order of 015 FR-005 for the groups of the other sums: with sort order first, ascending; then by
   * name; then by creation.
   */
  private static final Comparator<PositionGroup> ORDER =
      Comparator.comparingInt(
              (PositionGroup g) -> g.sortOrder() == null ? Integer.MAX_VALUE : g.sortOrder())
          .thenComparing(PositionGroup::name, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(PositionGroup::createdAt);

  /**
   * Converts the groups in display order: those of the other sums by {@link #ORDER}, then those of
   * the household contents in their stored order, which is per building its rooms in their order
   * and its two standard groups (016 FR-006b, FR-010).
   *
   * @param groups the stored groups
   * @return the answers
   */
  static List<PositionGroupResponse> of(List<PositionGroup> groups) {
    Stream<PositionGroup> others =
        groups.stream()
            .filter(g -> !InsuredSums.HOUSEHOLD_CONTENTS.equals(g.insuredSum()))
            .sorted(ORDER);
    Stream<PositionGroup> household =
        groups.stream().filter(g -> InsuredSums.HOUSEHOLD_CONTENTS.equals(g.insuredSum()));
    return Stream.concat(others, household)
        .map(g ->
            new PositionGroupResponse(
                g.id(),
                g.insuredSum(),
                g.kind().name(),
                g.name(),
                g.sortOrder() == null ? null : g.sortOrder().toString(),
                g.buildingId()))
        .toList();
  }

  /**
   * Hides all values.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "PositionGroupResponse[id=" + id + "]";
  }
}
