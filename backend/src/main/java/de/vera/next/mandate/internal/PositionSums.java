package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The insured sums that follow from the positions (spec 010 FR-005, research R6).
 *
 * <p>A sum with at least one position is the exact total of amount times quantity of its positions;
 * a sum without positions keeps its entered value.
 */
public final class PositionSums {

  /** Largest insured sum (001 data-model.md: insuredSums). */
  public static final BigDecimal MAX_SUM = new BigDecimal("999999999.99");

  /** Utility class. */
  private PositionSums() {}

  /**
   * Replaces every sum that has positions by the total of its positions.
   *
   * @param entered the sums as entered
   * @param positions the positions
   * @return the sums
   */
  public static InsuredSums apply(InsuredSums entered, List<Position> positions) {
    Map<String, BigDecimal> sums = new LinkedHashMap<>(entered.byField());
    totals(positions).forEach(sums::put);
    return InsuredSums.of(sums);
  }

  /**
   * The total per sum that has positions.
   *
   * @param positions the positions
   * @return total per field name, only for sums with positions
   */
  public static Map<String, BigDecimal> totals(List<Position> positions) {
    Map<String, BigDecimal> totals = new LinkedHashMap<>();
    for (Position position : positions) {
      totals.merge(position.insuredSum(), position.value(), BigDecimal::add);
    }
    totals.replaceAll((field, total) -> total.setScale(2));
    return totals;
  }

  /**
   * The field names of the sums that have positions and so cannot be entered.
   *
   * @param positions the positions
   * @return the field names
   */
  public static Set<String> computed(List<Position> positions) {
    return positions.stream().map(Position::insuredSum).collect(Collectors.toSet());
  }

  /**
   * The field names whose total of positions exceeds the largest sum.
   *
   * @param positions the positions
   * @return the field names, empty if all totals are allowed
   */
  public static Set<String> exceeding(List<Position> positions) {
    return totals(positions).entrySet().stream()
        .filter(entry -> entry.getValue().compareTo(MAX_SUM) > 0)
        .map(Map.Entry::getKey)
        .collect(Collectors.toSet());
  }
}
