package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The insured sums that follow from the positions (spec 010 FR-005, spec 017 FR-001, research R1).
 *
 * <p>Each of the sums 1 to 4 ({@link InsuredSums#POSITION_SUMS}) is the exact total of amount times
 * quantity of its positions, and 0.00 without positions. The single values 5 to 7 are entered by
 * hand and never touched here.
 */
public final class PositionSums {

  /** Largest insured sum (001 data-model.md: insuredSums). */
  public static final BigDecimal MAX_SUM = new BigDecimal("999999999.99");

  /** Value of a sum 1 to 4 without positions (017 FR-001). */
  private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

  /** Utility class. */
  private PositionSums() {}

  /**
   * Sets every sum 1 to 4 to the total of its positions, or 0.00 without positions; keeps the
   * single values 5 to 7.
   *
   * @param entered the sums; only the single values are taken over
   * @param positions the positions
   * @return the sums
   */
  public static InsuredSums apply(InsuredSums entered, List<Position> positions) {
    Map<String, BigDecimal> sums = new LinkedHashMap<>(entered.byField());
    InsuredSums.POSITION_SUMS.forEach(field -> sums.put(field, ZERO));
    totals(positions).forEach(sums::put);
    return InsuredSums.of(sums);
  }

  /**
   * The total per sum that has positions; a sum without positions is missing (its value is 0.00).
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
