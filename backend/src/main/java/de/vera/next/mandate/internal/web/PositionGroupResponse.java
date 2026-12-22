package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.DisplayOrder;
import de.vera.next.mandate.internal.PositionGroup;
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
   * Converts the groups in display order: those of the other sums by {@link DisplayOrder#GROUPS},
   * then those of the household contents in their stored order, which is per building its rooms in
   * their order and its two standard groups (016 FR-006b, FR-010).
   *
   * @param groups the stored groups
   * @return the answers
   */
  static List<PositionGroupResponse> of(List<PositionGroup> groups) {
    return DisplayOrder.sortedGroups(groups).stream()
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
