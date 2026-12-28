package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.VersionSummary.Change;
import de.vera.next.mandate.internal.VersionSummary.FieldChange;
import de.vera.next.mandate.internal.VersionSummary.ItemChange;
import de.vera.next.mandate.internal.VersionSummary.NamedChange;
import de.vera.next.mandate.internal.VersionSummary.Totals;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Compares two states of the insurance certificate (020 FR-007, FR-011; research R4): the state at
 * the beginning of a version and its end state. Only the two states count, so a position created
 * and removed again, or changed back, does not appear. The one place for preview, stored summary
 * and history.
 */
public final class VersionChanges {

  /** Fields of a position that are no content of the certificate. */
  private static final Set<String> IGNORED_POSITION_FIELDS =
      Set.of("photo", "sortOrder", "templateId");

  /** Fields that say that the policyholder changed in a version (042 FR-007). */
  private static final List<String> POLICYHOLDER_CHANGE_FIELDS =
      List.of(
          "policyholderChange.reason",
          "policyholderChange.effectiveOn",
          "policyholderChange.knownOn");

  /** Utility class. */
  private VersionChanges() {}

  /**
   * Compares the state at the beginning of a version with its end state.
   *
   * @param base the state at the beginning, or {@code null} for version 1 (empty certificate)
   * @param draft the end state
   * @return the net changes
   */
  public static VersionSummary between(@Nullable MandateContent base, MandateContent draft) {
    List<Position> basePositions = base == null ? List.of() : base.positions();
    List<PositionGroup> baseGroups = base == null ? List.of() : base.groups();
    List<Building> baseBuildings = base == null ? List.of() : base.buildings();
    Map<String, String> baseGroupNames = names(baseGroups, PositionGroup::id, PositionGroup::name);
    Map<String, String> draftGroupNames =
        names(draft.groups(), PositionGroup::id, PositionGroup::name);
    return new VersionSummary(
        positions(basePositions, draft.positions(), baseGroupNames, draftGroupNames),
        named(baseGroups, draft.groups(), PositionGroup::id, PositionGroup::name),
        named(baseBuildings, draft.buildings(), Building::id, Building::name),
        valuesWithPolicyholderChange(base, draft),
        new Totals(
            base == null ? BigDecimal.ZERO.setScale(2) : base.insuredSums().total(),
            draft.insuredSums().total()));
  }

  /**
   * The changes of the positions.
   *
   * @param before the positions at the beginning
   * @param after the positions at the end
   * @param beforeGroups names of the groups at the beginning
   * @param afterGroups names of the groups at the end
   * @return the changes in the order of the end state, then removed ones
   */
  private static List<ItemChange> positions(
      List<Position> before,
      List<Position> after,
      Map<String, String> beforeGroups,
      Map<String, String> afterGroups) {
    Map<String, Position> old = new LinkedHashMap<>();
    before.forEach(position -> old.put(position.id(), position));
    List<ItemChange> changes = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (Position position : after) {
      seen.add(position.id());
      Map<String, String> now = fieldsOf(position, afterGroups);
      Position previous = old.get(position.id());
      if (previous == null) {
        changes.add(
            new ItemChange(position.id(), Change.ADDED, position.title(), diff(Map.of(), now)));
        continue;
      }
      List<FieldChange> fields = diff(fieldsOf(previous, beforeGroups), now);
      if (!fields.isEmpty()) {
        changes.add(new ItemChange(position.id(), Change.CHANGED, position.title(), fields));
      }
    }
    for (Position position : before) {
      if (!seen.contains(position.id())) {
        changes.add(
            new ItemChange(
                position.id(),
                Change.REMOVED,
                position.title(),
                diff(fieldsOf(position, beforeGroups), Map.of())));
      }
    }
    return changes;
  }

  /**
   * The fields of a position without its prefix; the group by name.
   *
   * @param position the position
   * @param groupNames names of the groups of the same state
   * @return field to value
   */
  public static Map<String, String> fieldsOf(Position position, Map<String, String> groupNames) {
    Map<String, String> values = new LinkedHashMap<>();
    position.putValues(values);
    String prefix = "positions." + position.id() + ".";
    Map<String, String> fields = new LinkedHashMap<>();
    values.forEach((key, value) -> {
      String field = key.substring(prefix.length());
      if (IGNORED_POSITION_FIELDS.contains(field)) {
        return;
      }
      if ("groupId".equals(field)) {
        fields.put("group", groupNames.getOrDefault(value, value));
      } else {
        fields.put(field, value);
      }
    });
    return fields;
  }

  /**
   * The changes of named elements: added, renamed, removed.
   *
   * @param <T> the element type
   * @param before the elements at the beginning
   * @param after the elements at the end
   * @param id the ID of an element
   * @param name the name of an element
   * @return the changes in the order of the end state, then removed ones
   */
  private static <T> List<NamedChange> named(
      List<T> before, List<T> after, Function<T, String> id, Function<T, String> name) {
    Map<String, String> old = names(before, id, name);
    List<NamedChange> changes = new ArrayList<>();
    Set<String> seen = new LinkedHashSet<>();
    for (T element : after) {
      String key = id.apply(element);
      String now = name.apply(element);
      seen.add(key);
      String previous = old.get(key);
      if (previous == null) {
        changes.add(new NamedChange(key, Change.ADDED, now, null, now));
      } else if (!previous.equals(now)) {
        changes.add(new NamedChange(key, Change.RENAMED, now, previous, now));
      }
    }
    old.forEach((key, previous) -> {
      if (!seen.contains(key)) {
        changes.add(new NamedChange(key, Change.REMOVED, previous, previous, null));
      }
    });
    return changes;
  }

  /**
   * The changed values of the certificate and, if the policyholder changed in this version, reason
   * and days of the change (042 FR-007). So the version is not empty even if the new policyholder
   * has the same name.
   *
   * @param base the state at the beginning, or {@code null} for version 1
   * @param draft the end state
   * @return the changes
   */
  private static List<FieldChange> valuesWithPolicyholderChange(
      @Nullable MandateContent base, MandateContent draft) {
    Map<String, String> after = draft.values();
    List<FieldChange> changes =
        new ArrayList<>(values(base == null ? Map.of() : base.values(), after));
    int before = base == null ? 0 : base.policyholderChanges().size();
    if (draft.policyholderChanges().size() > before) {
      for (String field : POLICYHOLDER_CHANGE_FIELDS) {
        String value = after.get(field);
        if (value != null) {
          changes.add(new FieldChange(field, null, value));
        }
      }
    }
    return changes;
  }

  /**
   * The changed values of the certificate outside positions and structure.
   *
   * @param before the values at the beginning
   * @param after the values at the end
   * @return the changes
   */
  private static List<FieldChange> values(Map<String, String> before, Map<String, String> after) {
    List<FieldChange> changes = new ArrayList<>();
    for (String field : MandateContent.CERTIFICATE_FIELDS) {
      String old = before.get(field);
      String now = after.get(field);
      if (!Objects.equals(old, now)) {
        changes.add(new FieldChange(field, old, now));
      }
    }
    return changes;
  }

  /**
   * The fields that differ between two maps, in the order of the new, then of the old map.
   *
   * @param before the old fields
   * @param after the new fields
   * @return the changes
   */
  private static List<FieldChange> diff(Map<String, String> before, Map<String, String> after) {
    Set<String> keys = new LinkedHashSet<>(after.keySet());
    keys.addAll(before.keySet());
    List<FieldChange> changes = new ArrayList<>();
    for (String key : keys) {
      String old = before.get(key);
      String now = after.get(key);
      if (!Objects.equals(old, now)) {
        changes.add(new FieldChange(key, old, now));
      }
    }
    return changes;
  }

  /**
   * Names by ID.
   *
   * @param <T> the element type
   * @param elements the elements
   * @param id the ID of an element
   * @param name the name of an element
   * @return ID to name in the order of the elements
   */
  private static <T> Map<String, String> names(
      List<T> elements, Function<T, String> id, Function<T, String> name) {
    Map<String, String> names = new LinkedHashMap<>();
    elements.forEach(element -> names.put(id.apply(element), name.apply(element)));
    return names;
  }
}
