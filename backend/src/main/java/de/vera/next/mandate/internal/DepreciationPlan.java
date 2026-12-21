package de.vera.next.mandate.internal;

import de.vera.next.organisation.SingleItemRuleValues;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The depreciation plan of a single item above the value limit (019 FR-008, FR-010; data-model.md:
 * Abschreibungsplan). Computed from the stored amount and the rules, never stored (research R4, ADR
 * 0019).
 *
 * <p>Each calendar year from the first depreciation the insured sum of the item falls by the rate
 * of the initial sum, rounded half up to cents, but not below the floor; the last depreciation is
 * capped at the floor and ends the plan. Every depreciation goes to the precautionary cover, so the
 * total stays the same (FR-009).
 *
 * @param rows the rows by date, empty if the amount is not above the floor
 */
public record DepreciationPlan(List<Row> rows) {

  /** Scale of amounts in euro. */
  private static final int CENTS = 2;

  private static final BigDecimal HUNDRED = new BigDecimal("100");

  /**
   * Creates the plan with an unmodifiable copy of the rows.
   *
   * @param rows the rows by date
   */
  public DepreciationPlan {
    rows = List.copyOf(rows);
  }

  /**
   * One depreciation.
   *
   * @param from the 1st of January from which it applies
   * @param amount the depreciation in euro
   * @param capped whether it is smaller than the full rate because of the floor
   * @param insuredSum the insured sum of the item from this day
   * @param precautionaryTotal all depreciations up to this day, added to the precautionary cover
   */
  public record Row(
      LocalDate from,
      BigDecimal amount,
      boolean capped,
      BigDecimal insuredSum,
      BigDecimal precautionaryTotal) {}

  /**
   * Computes the plan.
   *
   * @param amount the initial insured sum of the item
   * @param firstDepreciationOn the 1st of January of the first depreciation
   * @param rules the rules valid on the first depreciation (FR-011)
   * @return the plan
   */
  public static DepreciationPlan of(
      BigDecimal amount, LocalDate firstDepreciationOn, SingleItemRuleValues rules) {
    BigDecimal floor = rules.floor().setScale(CENTS, RoundingMode.UNNECESSARY);
    BigDecimal full =
        amount.multiply(rules.depreciationPercent()).divide(HUNDRED, CENTS, RoundingMode.HALF_UP);
    List<Row> rows = new ArrayList<>();
    if (full.signum() <= 0) {
      return new DepreciationPlan(rows);
    }
    BigDecimal sum = amount.setScale(CENTS, RoundingMode.UNNECESSARY);
    BigDecimal total = BigDecimal.ZERO.setScale(CENTS);
    LocalDate from = firstDepreciationOn;
    while (sum.compareTo(floor) > 0) {
      BigDecimal depreciation = full.min(sum.subtract(floor));
      sum = sum.subtract(depreciation);
      total = total.add(depreciation);
      rows.add(new Row(from, depreciation, depreciation.compareTo(full) < 0, sum, total));
      from = from.plusYears(1);
    }
    return new DepreciationPlan(rows);
  }

  /**
   * Returns all depreciations up to a day.
   *
   * @param day the day
   * @return the precautionary total of the last row from on or before the day, else zero
   */
  public BigDecimal cumulatedOn(LocalDate day) {
    BigDecimal total = BigDecimal.ZERO.setScale(CENTS);
    for (Row row : rows) {
      if (row.from().isAfter(day)) {
        break;
      }
      total = row.precautionaryTotal();
    }
    return total;
  }
}
