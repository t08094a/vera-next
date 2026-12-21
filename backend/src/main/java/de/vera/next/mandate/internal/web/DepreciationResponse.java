package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.DepreciationPlan;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.organisation.SingleItemRuleValues;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * The depreciation plans and the values of today in the answer (contracts/openapi.yaml:
 * Depreciation, 019 FR-010, FR-013).
 *
 * @param today the sums 2c and 5 on today
 * @param plans the plans of the single items
 */
public record DepreciationResponse(Today today, List<Plan> plans) {

  /**
   * Converts the computed result.
   *
   * @param result the result
   * @return the answer
   */
  static DepreciationResponse of(MandateDepreciation.Result result) {
    return new DepreciationResponse(
        new Today(
            result.date().toString(),
            MandateContent.plain(result.deadStockSingleItems()),
            MandateContent.plain(result.precautionaryCover())),
        result.plans().stream().map(DepreciationResponse::plan).toList());
  }

  /**
   * Converts the plan of one single item.
   *
   * @param plan the plan
   * @return the answer
   */
  private static Plan plan(MandateDepreciation.ItemPlan plan) {
    SingleItemRuleValues rules = plan.rules();
    return new Plan(
        plan.positionId(),
        plan.firstDepreciationOn().toString(),
        new Rules(
            amount(rules.valueLimit()),
            rules.outsideSharePercent().stripTrailingZeros().toPlainString(),
            rules.depreciationPercent().stripTrailingZeros().toPlainString(),
            amount(rules.floor())),
        plan.plan().rows().stream().map(DepreciationResponse::row).toList());
  }

  /**
   * Converts a row.
   *
   * @param row the row
   * @return the answer
   */
  private static Row row(DepreciationPlan.Row row) {
    return new Row(
        row.from().toString(),
        MandateContent.plain(row.amount()),
        row.capped(),
        MandateContent.plain(row.insuredSum()),
        MandateContent.plain(row.precautionaryTotal()));
  }

  /**
   * Formats an amount with two decimal places.
   *
   * @param amount the amount
   * @return the text
   */
  private static String amount(BigDecimal amount) {
    return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }

  /**
   * The sums 2c and 5 on today.
   *
   * @param date today, ISO date
   * @param deadStockSingleItems sum 2c on today
   * @param precautionaryCover the precautionary cover on today
   */
  public record Today(String date, String deadStockSingleItems, String precautionaryCover) {}

  /**
   * The plan of one single item.
   *
   * @param positionId the ID of the position
   * @param firstDepreciationOn the first depreciation, ISO date
   * @param rules the rules of the plan
   * @param rows the rows by date
   */
  public record Plan(String positionId, String firstDepreciationOn, Rules rules, List<Row> rows) {}

  /**
   * The rules of a plan (contracts/openapi.yaml: SingleItemRules).
   *
   * @param valueLimit the value limit
   * @param outsideSharePercent the share outside the farm in percent
   * @param depreciationPercent the depreciation per year in percent
   * @param floor the floor
   */
  public record Rules(
      String valueLimit, String outsideSharePercent, String depreciationPercent, String floor) {}

  /**
   * One depreciation.
   *
   * @param from the 1st of January, ISO date
   * @param amount the depreciation
   * @param capped whether it was capped at the floor
   * @param insuredSum the insured sum of the item from this day
   * @param precautionaryTotal the depreciations up to this day
   */
  public record Row(
      String from, String amount, boolean capped, String insuredSum, String precautionaryTotal) {}
}
