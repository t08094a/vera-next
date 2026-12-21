package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import de.vera.next.mandate.internal.DepreciationPlan.Row;
import de.vera.next.organisation.SingleItemRuleValues;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Depreciation plan of a single item above the value limit (019 FR-008, FR-010; issue #92). */
class DepreciationPlanTest {

  private static final SingleItemRuleValues DEFAULTS = rules("10");

  /** Example 1 of issue #92: 140,000 €, insured from 01.01.2021. */
  @Test
  @DisplayName("Beispiel 1: 140.000 € ab 01.01.2022 je 14.000 €, zuletzt 6.000 € gekappt")
  void example1() {
    DepreciationPlan plan =
        DepreciationPlan.of(new BigDecimal("140000.00"), LocalDate.of(2022, 1, 1), DEFAULTS);

    assertThat(plan.rows())
        .extracting(Row::from, Row::amount, Row::capped, Row::insuredSum, Row::precautionaryTotal)
        .containsExactly(
            tuple(day(2022), eur("14000.00"), false, eur("126000.00"), eur("14000.00")),
            tuple(day(2023), eur("14000.00"), false, eur("112000.00"), eur("28000.00")),
            tuple(day(2024), eur("14000.00"), false, eur("98000.00"), eur("42000.00")),
            tuple(day(2025), eur("14000.00"), false, eur("84000.00"), eur("56000.00")),
            tuple(day(2026), eur("14000.00"), false, eur("70000.00"), eur("70000.00")),
            tuple(day(2027), eur("14000.00"), false, eur("56000.00"), eur("84000.00")),
            tuple(day(2028), eur("6000.00"), true, eur("50000.00"), eur("90000.00")));
  }

  /** Example 2 of issue #92: 60,000 €, insured from 01.01.2021. */
  @Test
  @DisplayName("Beispiel 2: 60.000 € auf 54.000 €, dann 4.000 € gekappt auf 50.000 €")
  void example2() {
    DepreciationPlan plan =
        DepreciationPlan.of(new BigDecimal("60000.00"), LocalDate.of(2022, 1, 1), DEFAULTS);

    assertThat(plan.rows())
        .extracting(Row::from, Row::amount, Row::capped, Row::insuredSum, Row::precautionaryTotal)
        .containsExactly(
            tuple(day(2022), eur("6000.00"), false, eur("54000.00"), eur("6000.00")),
            tuple(day(2023), eur("4000.00"), true, eur("50000.00"), eur("10000.00")));
  }

  /** At or below the floor nothing is written off. */
  @Test
  @DisplayName("Betrag auf oder unter der Untergrenze: keine Zeilen")
  void atFloor() {
    assertThat(DepreciationPlan.of(eur("50000.00"), day(2022), DEFAULTS).rows()).isEmpty();
    assertThat(DepreciationPlan.of(eur("40000.00"), day(2022), DEFAULTS).rows()).isEmpty();
  }

  /** Each depreciation is rounded half up to cents, without floating point errors. */
  @Test
  @DisplayName("Abschreibung kaufmännisch auf Cent gerundet")
  void rounding() {
    DepreciationPlan plan = DepreciationPlan.of(eur("123456.78"), day(2022), rules("7.5"));

    // 7.5 % of 123,456.78 = 9,259.2585 → 9,259.26
    assertThat(plan.rows().getFirst().amount()).isEqualTo(eur("9259.26"));
    assertThat(plan.rows().getFirst().insuredSum()).isEqualTo(eur("114197.52"));
    assertThat(plan.rows().getLast().insuredSum()).isEqualTo(eur("50000.00"));
    assertThat(plan.rows().getLast().precautionaryTotal()).isEqualTo(eur("73456.78"));
  }

  /** A rate of 100 % writes off to the floor in the first year. */
  @Test
  @DisplayName("Satz 100 %: im ersten Jahr auf die Untergrenze")
  void fullRate() {
    DepreciationPlan plan = DepreciationPlan.of(eur("80000.00"), day(2022), rules("100"));

    assertThat(plan.rows())
        .extracting(Row::amount, Row::capped, Row::insuredSum)
        .containsExactly(tuple(eur("30000.00"), true, eur("50000.00")));
  }

  /** The cumulated depreciation on a day counts the rows from that day on, not later ones. */
  @Test
  @DisplayName("Kumuliert zum Stichtag: vor, an und nach einem 1. Januar")
  void cumulatedOn() {
    DepreciationPlan plan = DepreciationPlan.of(eur("140000.00"), day(2022), DEFAULTS);

    assertThat(plan.cumulatedOn(LocalDate.of(2021, 12, 31))).isEqualTo(eur("0.00"));
    assertThat(plan.cumulatedOn(day(2022))).isEqualTo(eur("14000.00"));
    assertThat(plan.cumulatedOn(LocalDate.of(2023, 12, 31))).isEqualTo(eur("28000.00"));
    assertThat(plan.cumulatedOn(LocalDate.of(2040, 6, 1))).isEqualTo(eur("90000.00"));
  }

  /**
   * Rules with the default limits and another rate.
   *
   * @param percent the depreciation per year
   * @return the rules
   */
  private static SingleItemRuleValues rules(String percent) {
    return new SingleItemRuleValues(
        new BigDecimal("50000"),
        new BigDecimal("50"),
        new BigDecimal(percent),
        new BigDecimal("50000"));
  }

  /**
   * The 1st of January of a year.
   *
   * @param year the year
   * @return the day
   */
  private static LocalDate day(int year) {
    return LocalDate.of(year, 1, 1);
  }

  /**
   * An amount in euro.
   *
   * @param value the value with two decimals
   * @return the amount
   */
  private static BigDecimal eur(String value) {
    return new BigDecimal(value);
  }
}
