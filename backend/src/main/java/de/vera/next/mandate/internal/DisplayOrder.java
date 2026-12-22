package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Display order of positions and groups, the same on the mandate page and in the insurance
 * certificate (010 FR-006, 015 FR-005, 016 FR-006b; 021 FR-005).
 */
public final class DisplayOrder {

  /** Positions: with sort order first, ascending; then by title; then by creation. */
  public static final Comparator<Position> POSITIONS =
      Comparator.comparingInt(
              (Position p) -> p.sortOrder() == null ? Integer.MAX_VALUE : p.sortOrder())
          .thenComparing(Position::title, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Position::createdAt);

  /** Groups of the other sums: with sort order first, ascending; then by name; then by creation. */
  public static final Comparator<PositionGroup> GROUPS =
      Comparator.comparingInt(
              (PositionGroup g) -> g.sortOrder() == null ? Integer.MAX_VALUE : g.sortOrder())
          .thenComparing(PositionGroup::name, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(PositionGroup::createdAt);

  /** Utility class. */
  private DisplayOrder() {}

  /**
   * The groups in display order: those of the other sums by {@link #GROUPS}, then those of the
   * household contents in their stored order (per building its rooms, then its standard groups).
   *
   * @param groups the stored groups
   * @return the groups in display order
   */
  public static List<PositionGroup> sortedGroups(List<PositionGroup> groups) {
    Stream<PositionGroup> others =
        groups.stream()
            .filter(g -> !InsuredSums.HOUSEHOLD_CONTENTS.equals(g.insuredSum()))
            .sorted(GROUPS);
    Stream<PositionGroup> household =
        groups.stream().filter(g -> InsuredSums.HOUSEHOLD_CONTENTS.equals(g.insuredSum()));
    return Stream.concat(others, household).toList();
  }
}
