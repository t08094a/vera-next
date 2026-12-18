package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Normalizes the structure of the household contents of a mandate: buildings, rooms and standard
 * groups (spec 016; data-model.md: MandateContent invariants 1 to 7; research R3).
 *
 * <p>Content stored before 016 is not migrated. Every content, new or old, passes through {@link
 * #of} when it is built, so old and new content look the same and the change log shows no false
 * entries. Nothing is removed; parts are only added or assigned.
 *
 * @param buildings the buildings in their order, at least one
 * @param groups all groups: those of the other sums in their stored order, then per building its
 *     rooms in their order and its two standard groups
 * @param positions the positions in their stored order; under the household contents each with a
 *     group
 */
record HouseholdStructure(
    List<Building> buildings, List<PositionGroup> groups, List<Position> positions) {

  /** Order of 015 FR-005 for rooms of content stored before 016 (invariant 7). */
  private static final Comparator<PositionGroup> ORDER_015 =
      Comparator.comparingInt(
              (PositionGroup g) -> g.sortOrder() == null ? Integer.MAX_VALUE : g.sortOrder())
          .thenComparing(PositionGroup::name, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(PositionGroup::createdAt);

  /** The two standard kinds in their fixed order (016 FR-003). */
  private static final List<GroupKind> STANDARD_KINDS =
      List.of(GroupKind.HOUSEHOLD_MISC, GroupKind.HOUSEHOLD_NON_OWNER);

  /**
   * Normalizes the parts of a content.
   *
   * @param buildings the stored buildings; null or empty in content stored before 016
   * @param groups the stored groups
   * @param positions the stored positions
   * @return the normalized structure
   * @throws IllegalArgumentException if a group refers to a building that does not exist, or a
   *     building has a standard kind twice
   */
  static HouseholdStructure of(
      @Nullable List<Building> buildings, List<PositionGroup> groups, List<Position> positions) {
    boolean storedBefore016 = buildings == null || buildings.isEmpty();
    List<Building> ordered = storedBefore016 ? List.of(Building.first()) : List.copyOf(buildings);
    String firstId = ordered.get(0).id();
    Set<String> buildingIds = new HashSet<>();
    ordered.forEach(building -> buildingIds.add(building.id()));

    List<PositionGroup> result = new ArrayList<>();
    List<PositionGroup> stored = new ArrayList<>();
    for (PositionGroup group : groups) {
      if (InsuredSums.HOUSEHOLD_CONTENTS.equals(group.insuredSum())) {
        stored.add(group);
      } else {
        result.add(group);
      }
    }
    if (storedBefore016) {
      // Before the sort order is cleared, so rooms keep the order they had in 015.
      stored.sort(ORDER_015);
    }
    List<PositionGroup> household =
        stored.stream().map(group -> inKnownBuilding(group, firstId, buildingIds)).toList();
    for (Building building : ordered) {
      household.stream()
          .filter(group -> !group.kind().isStandard() && building.id().equals(group.buildingId()))
          .map(group -> group.inBuilding(building.id()))
          .forEach(result::add);
      for (GroupKind kind : STANDARD_KINDS) {
        result.add(standardGroup(household, building.id(), kind));
      }
    }

    String fallback = PositionGroup.standardGroupId(firstId, GroupKind.HOUSEHOLD_MISC);
    List<Position> assigned =
        positions.stream()
            .map(position ->
                InsuredSums.HOUSEHOLD_CONTENTS.equals(position.insuredSum())
                        && position.groupId() == null
                    ? position.withGroup(fallback)
                    : position)
            .toList();
    return new HouseholdStructure(ordered, List.copyOf(result), assigned);
  }

  /**
   * Adds the values of buildings and of the places of rooms for the change log (data-model.md:
   * Building, MandateContent).
   *
   * @param values the target
   */
  void putValues(Map<String, String> values) {
    for (int i = 0; i < buildings.size(); i++) {
      Building building = buildings.get(i);
      building.putValues(values, i + 1);
      int place = 0;
      for (PositionGroup group : groups) {
        if (group.isRoom() && building.id().equals(group.buildingId())) {
          place++;
          values.put("groups." + group.id() + ".position", Integer.toString(place));
        }
      }
    }
  }

  /**
   * The group with a building: a room of 015 without building belongs to the first one.
   *
   * @param group a group under the household contents
   * @param firstId the first building
   * @param buildingIds all buildings
   * @return the group with an existing building
   * @throws IllegalArgumentException if the building does not exist
   */
  private static PositionGroup inKnownBuilding(
      PositionGroup group, String firstId, Set<String> buildingIds) {
    String buildingId = group.buildingId();
    if (buildingId == null) {
      return group.inBuilding(firstId);
    }
    if (!buildingIds.contains(buildingId)) {
      throw new IllegalArgumentException("Group refers to a building that does not exist");
    }
    return group;
  }

  /**
   * The stored standard group of a kind for a building, or a new one with the derived ID (research
   * R3).
   *
   * @param household the groups under the household contents
   * @param buildingId the building
   * @param kind the standard kind
   * @return the group
   * @throws IllegalArgumentException if the building has the kind twice
   */
  private static PositionGroup standardGroup(
      List<PositionGroup> household, String buildingId, GroupKind kind) {
    List<PositionGroup> stored =
        household.stream()
            .filter(group -> group.kind() == kind && buildingId.equals(group.buildingId()))
            .toList();
    if (stored.size() > 1) {
      throw new IllegalArgumentException("Standard group twice in one building");
    }
    return stored.isEmpty() ? PositionGroup.standard(buildingId, kind) : stored.get(0);
  }
}
