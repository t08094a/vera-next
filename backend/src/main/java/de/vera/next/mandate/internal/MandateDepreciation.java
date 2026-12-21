package de.vera.next.mandate.internal;

import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.SingleItemRules;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The depreciation plans of the single items of a mandate and the sums 2c and 5 on today (019
 * FR-006, FR-010, FR-013, FR-019; research R4, R5). Computed for every answer, never stored: the
 * stored sums, the totals and the change log stay as they are (FR-012).
 */
@Component
public class MandateDepreciation {

  /** Sum 2c, dead stock single items. */
  static final String SINGLE_ITEMS = "deadStockSingleItems";

  /** Time zone of the reference day. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final SingleItemRules rules;
  private final Clock clock;

  /**
   * Creates the computation.
   *
   * @param rules the rules for single items with their periods
   * @param clock the clock for today
   */
  MandateDepreciation(SingleItemRules rules, Clock clock) {
    this.rules = rules;
    this.clock = clock;
  }

  /**
   * Computes the plans and the values of today.
   *
   * @param content the content
   * @return the result, or empty if no single item is written off
   */
  public Optional<Result> of(MandateContent content) {
    List<ItemPlan> plans = new ArrayList<>();
    for (Position position : content.positions()) {
      ItemPlan plan = plan(position, content.isCommercial());
      if (plan != null) {
        plans.add(plan);
      }
    }
    if (plans.isEmpty()) {
      return Optional.empty();
    }
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    BigDecimal written = BigDecimal.ZERO.setScale(2);
    for (ItemPlan plan : plans) {
      written = written.add(plan.plan().cumulatedOn(today));
    }
    MandateContent.InsuredSums sums = content.insuredSums();
    return Optional.of(
        new Result(
            today,
            sums.deadStockSingleItems().subtract(written),
            sums.precautionaryCover().add(written),
            List.copyOf(plans)));
  }

  /**
   * The plan of a position: in sum 2c, with single item details and the first depreciation, above
   * the value limit and with one condition met (FR-006); the rules of the first depreciation
   * (FR-011).
   *
   * @param position the position
   * @param commercial whether the farm is commercial
   * @return the plan, or null if the item is not written off or the plan has no rows
   */
  private @Nullable ItemPlan plan(Position position, boolean commercial) {
    SingleItemDetails item = position.singleItem();
    if (!SINGLE_ITEMS.equals(position.insuredSum()) || item == null) {
      return null;
    }
    LocalDate first = item.firstDepreciationOn();
    if (first == null || !(item.mostlyUsedOutside() || item.contractingCommunity() || commercial)) {
      return null;
    }
    SingleItemRuleValues values = rules.validOn(first).orElse(null);
    if (values == null || position.value().compareTo(values.valueLimit()) <= 0) {
      return null;
    }
    DepreciationPlan plan = DepreciationPlan.of(position.value(), first, values);
    return plan.rows().isEmpty() ? null : new ItemPlan(position.id(), first, values, plan);
  }

  /**
   * The plan of one single item.
   *
   * @param positionId the ID of the position
   * @param firstDepreciationOn the 1st of January of the first depreciation
   * @param rules the rules of the plan
   * @param plan the rows
   */
  public record ItemPlan(
      String positionId,
      LocalDate firstDepreciationOn,
      SingleItemRuleValues rules,
      DepreciationPlan plan) {}

  /**
   * The plans with the sums 2c and 5 on today; the total stays the same.
   *
   * @param date today in Europe/Berlin
   * @param deadStockSingleItems sum 2c on today
   * @param precautionaryCover the precautionary cover on today
   * @param plans the plans in the order of the positions
   */
  public record Result(
      LocalDate date,
      BigDecimal deadStockSingleItems,
      BigDecimal precautionaryCover,
      List<ItemPlan> plans) {}
}
