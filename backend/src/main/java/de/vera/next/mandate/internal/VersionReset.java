package de.vera.next.mandate.internal;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Resets one position, group, room or building of an open version to its state at the beginning of
 * the version (020 FR-010, #55; research R7): a changed element gets its old values, a new one is
 * removed, a removed one comes back. Positions of a group that comes back come back with it;
 * positions of a new group that is removed go back to their old state or are removed with it.
 */
final class VersionReset {

  /** Kind of the element to reset. */
  enum Kind {
    /** A position. */
    POSITION,
    /** A group or room. */
    GROUP,
    /** A building. */
    BUILDING
  }

  /** Utility class. */
  private VersionReset() {}

  /**
   * Resets one element.
   *
   * @param base the state at the beginning of the version, or {@code null} for version 1
   * @param draft the current state
   * @param kind the kind of the element
   * @param id the ID of the element
   * @return the draft with the element reset
   * @throws ValidationFailedException field {@code itemId} with {@code NOT_CHANGED} if the element
   *     is unknown or unchanged
   */
  static MandateContent apply(
      @Nullable MandateContent base, MandateContent draft, Kind kind, String id) {
    State state = new State(base, draft);
    boolean changed =
        switch (kind) {
          case POSITION -> state.resetPosition(id);
          case GROUP -> state.resetGroup(id);
          case BUILDING -> state.resetBuilding(id);
        };
    if (!changed) {
      throw new ValidationFailedException(List.of(new FieldError("itemId", "NOT_CHANGED")));
    }
    return state.result(draft);
  }

  /** The lists of the draft while one element is reset. */
  private static final class State {

    private final Map<String, Position> basePositions;
    private final Map<String, PositionGroup> baseGroups;
    private final Map<String, Building> baseBuildings;
    private final Map<String, Position> positions;
    private final Map<String, PositionGroup> groups;
    private final Map<String, Building> buildings;
    private final Map<String, String> baseGroupNames;
    private final Map<String, String> draftGroupNames;

    /**
     * Copies the lists.
     *
     * @param base the state at the beginning
     * @param draft the current state
     */
    State(@Nullable MandateContent base, MandateContent draft) {
      basePositions = byId(base == null ? List.of() : base.positions(), Position::id);
      baseGroups = byId(base == null ? List.of() : base.groups(), PositionGroup::id);
      baseBuildings = byId(base == null ? List.of() : base.buildings(), Building::id);
      positions = byId(draft.positions(), Position::id);
      groups = byId(draft.groups(), PositionGroup::id);
      buildings = byId(draft.buildings(), Building::id);
      baseGroupNames = names(baseGroups.values());
      draftGroupNames = names(groups.values());
    }

    /**
     * Resets a position.
     *
     * @param id the position
     * @return false if unknown or unchanged
     */
    boolean resetPosition(String id) {
      Position old = basePositions.get(id);
      Position now = positions.get(id);
      if (old == null && now == null) {
        return false;
      }
      if (old != null && now != null && sameContent(old, now)) {
        return false;
      }
      restorePosition(id);
      return true;
    }

    /**
     * Resets a group or room.
     *
     * @param id the group
     * @return false if unknown or unchanged
     */
    boolean resetGroup(String id) {
      PositionGroup old = baseGroups.get(id);
      PositionGroup now = groups.get(id);
      if (old == null && now == null) {
        return false;
      }
      if (old != null && now != null) {
        if (old.name().equals(now.name()) && Objects.equals(old.buildingId(), now.buildingId())) {
          return false;
        }
        ensureBuilding(old.buildingId());
        groups.put(id, old);
        return true;
      }
      if (old == null) {
        removeGroup(id);
      } else {
        restoreGroup(old);
      }
      return true;
    }

    /**
     * Resets a building.
     *
     * @param id the building
     * @return false if unknown or unchanged
     */
    boolean resetBuilding(String id) {
      Building old = baseBuildings.get(id);
      Building now = buildings.get(id);
      if (old == null && now == null) {
        return false;
      }
      if (old != null && now != null) {
        if (old.name().equals(now.name())) {
          return false;
        }
        buildings.put(id, old);
        return true;
      }
      if (old == null) {
        buildings.remove(id);
        for (PositionGroup room : List.copyOf(groups.values())) {
          if (id.equals(room.buildingId())) {
            PositionGroup oldRoom = baseGroups.get(room.id());
            if (oldRoom != null && !id.equals(oldRoom.buildingId())) {
              ensureBuilding(oldRoom.buildingId());
              groups.put(room.id(), oldRoom);
            } else {
              removeGroup(room.id());
            }
          }
        }
      } else {
        buildings.put(id, old);
        baseGroups.values().stream()
            .filter(room -> id.equals(room.buildingId()) && !groups.containsKey(room.id()))
            .forEach(this::restoreGroup);
      }
      return true;
    }

    /**
     * The draft with the reset lists; positions without their group are dropped.
     *
     * @param draft the current state
     * @return the content
     */
    MandateContent result(MandateContent draft) {
      List<Position> kept = new ArrayList<>();
      for (Position position : positions.values()) {
        String groupId = position.groupId();
        if (groupId == null || groups.containsKey(groupId)) {
          kept.add(position);
        }
      }
      return draft.withBuildings(
          List.copyOf(buildings.values()), List.copyOf(groups.values()), kept);
    }

    /**
     * Brings a position to its old state, or removes it if it is new; its old group comes back.
     *
     * @param id the position
     */
    private void restorePosition(String id) {
      Position old = basePositions.get(id);
      if (old == null) {
        positions.remove(id);
        return;
      }
      String groupId = old.groupId();
      if (groupId != null && !groups.containsKey(groupId)) {
        PositionGroup oldGroup = baseGroups.get(groupId);
        if (oldGroup != null) {
          ensureBuilding(oldGroup.buildingId());
          groups.put(groupId, oldGroup);
        }
      }
      positions.put(id, old);
    }

    /**
     * Removes a new group; its positions go back to their old state or are removed.
     *
     * @param id the group
     */
    private void removeGroup(String id) {
      groups.remove(id);
      for (Position position : List.copyOf(positions.values())) {
        if (id.equals(position.groupId())) {
          Position old = basePositions.get(position.id());
          if (old != null && !id.equals(old.groupId())) {
            restorePosition(position.id());
          } else {
            positions.remove(position.id());
          }
        }
      }
    }

    /**
     * Brings a removed group back with its positions that are no longer there.
     *
     * @param old the group at the beginning of the version
     */
    private void restoreGroup(PositionGroup old) {
      ensureBuilding(old.buildingId());
      groups.put(old.id(), old);
      basePositions.values().stream()
          .filter(position -> old.id().equals(position.groupId()))
          .filter(position -> !positions.containsKey(position.id()))
          .forEach(position -> positions.put(position.id(), position));
    }

    /**
     * Brings a building back if a room needs it.
     *
     * @param buildingId the building, or {@code null}
     */
    private void ensureBuilding(@Nullable String buildingId) {
      if (buildingId != null && !buildings.containsKey(buildingId)) {
        Building old = baseBuildings.get(buildingId);
        if (old != null) {
          buildings.put(buildingId, old);
        }
      }
    }

    /**
     * Whether two states of a position are the same for the certificate (photo and order do not
     * count, research R4).
     *
     * @param old the old state
     * @param now the current state
     * @return true if unchanged
     */
    private boolean sameContent(Position old, Position now) {
      return VersionChanges.fieldsOf(old, baseGroupNames)
          .equals(VersionChanges.fieldsOf(now, draftGroupNames));
    }
  }

  /**
   * Elements by ID in their order.
   *
   * @param <T> the element type
   * @param elements the elements
   * @param id the ID of an element
   * @return the map
   */
  private static <T> Map<String, T> byId(List<T> elements, Function<T, String> id) {
    Map<String, T> map = new LinkedHashMap<>();
    elements.forEach(element -> map.put(id.apply(element), element));
    return map;
  }

  /**
   * Names of groups by ID.
   *
   * @param groups the groups
   * @return ID to name
   */
  private static Map<String, String> names(java.util.Collection<PositionGroup> groups) {
    return groups.stream()
        .collect(
            Collectors.toMap(
                PositionGroup::id, PositionGroup::name, (a, b) -> a, LinkedHashMap::new));
  }

  /** Kinds accepted by the API, for the check of the input. */
  static final Set<String> KINDS = Set.of("POSITION", "GROUP", "BUILDING");
}
