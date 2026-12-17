package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.PositionGroup;
import java.util.Comparator;
import java.util.List;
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
 */
public record PositionGroupResponse(
    String id, String insuredSum, String kind, String name, @Nullable String sortOrder) {

  /** Order of FR-005: with sort order first, ascending; then by name; then by creation. */
  private static final Comparator<PositionGroup> ORDER =
      Comparator.comparingInt(
              (PositionGroup g) -> g.sortOrder() == null ? Integer.MAX_VALUE : g.sortOrder())
          .thenComparing(PositionGroup::name, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(PositionGroup::createdAt);

  /**
   * Converts the groups in display order.
   *
   * @param groups the stored groups
   * @return the answers
   */
  static List<PositionGroupResponse> of(List<PositionGroup> groups) {
    return groups.stream()
        .sorted(ORDER)
        .map(g ->
            new PositionGroupResponse(
                g.id(),
                g.insuredSum(),
                g.kind().name(),
                g.name(),
                g.sortOrder() == null ? null : g.sortOrder().toString()))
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
