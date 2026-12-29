package de.vera.next.mandate.internal.review;

import static de.vera.next.mandate.internal.review.ReviewTestData.harvest;
import static de.vera.next.mandate.internal.review.ReviewTestData.issue;
import static de.vera.next.mandate.internal.review.ReviewTestData.position;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.CropType;
import de.vera.next.mandate.internal.MandateContent;
import de.vera.next.reference.Grain;
import de.vera.next.reference.GrainPriceIssue;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Deviation of the harvest value by changed prices for grain (040 FR-003, research R4). */
class HarvestDeviationTest {

  /** The day of the last review. */
  private static final LocalDate REVIEWED = LocalDate.of(2024, 1, 15);

  /** The month of the prices known on that day. */
  private static final YearMonth BEFORE = YearMonth.of(2023, 12);

  /** The month of the newest prices. */
  private static final YearMonth NOW = YearMonth.of(2026, 10);

  /**
   * The change of the prices from 2023-12 to 2026-10.
   *
   * @param before the prices at the last review
   * @param now the newest prices
   * @return the change
   */
  private static PriceChange change(Map<Grain, BigDecimal> before, Map<Grain, BigDecimal> now) {
    return PriceChange.since(
            List.of(issue("2026-10", "2026-11-03", now), issue("2023-12", "2024-01-15", before)),
            REVIEWED)
        .orElseThrow();
  }

  /**
   * The change if all prices change alike.
   *
   * @param before the price at the last review
   * @param now the newest price
   * @return the change
   */
  private static PriceChange change(String before, String now) {
    return PriceChange.since(
            List.of(issue("2026-10", "2026-11-03", now), issue("2023-12", "2024-01-15", before)),
            REVIEWED)
        .orElseThrow();
  }

  /**
   * Up and down, exactly at the threshold, and its share of the whole insured sum 1.
   *
   * @param before the price at the last review
   * @param now the newest price
   * @param grain the amount of the grain
   * @param other the amount of a crop without a price
   * @param percent the expected deviation, empty below 20 percent
   */
  @ParameterizedTest
  @CsvSource({
    "20,25,1000.00,0.00,25",
    "20,24,1000.00,0.00,20",
    "20,23.99,1000.00,0.00,",
    "20,16,1000.00,0.00,-20",
    "20,16.01,1000.00,0.00,",
    "20,25,1000.00,1000.00,",
    "20,28,1000.00,1000.00,20",
    "18.6,22.32,1000.00,0.00,20",
    "0.3,0.36,333.33,0.00,20",
    "20,24.1,1000.00,0.00,21"
  })
  @DisplayName("steigend, fallend, genau an der Schwelle, Anteil an der Versicherungssumme 1")
  void threshold(String before, String now, String grain, String other, Integer percent) {
    MandateContent content =
        harvest(position(CropType.GRAIN, grain), position(CropType.SPECIAL_CROP, other));

    assertThat(HarvestDeviation.of(content, change(before, now), 20))
        .isEqualTo(
            Optional.ofNullable(percent).map(value -> new HarvestDeviation(value, BEFORE, NOW)));
  }

  /** Purchased feed follows the price of feed barley, grain the mean of the ratios. */
  @Test
  @DisplayName("Getreide: Mittelwert der vier Verhältnisse; Futterzukauf: nur Futtergerste")
  void factors() {
    PriceChange change =
        change(
            Map.of(
                Grain.WHEAT_BREAD, new BigDecimal("20"),
                Grain.MALTING_BARLEY, new BigDecimal("40"),
                Grain.FEED_BARLEY, new BigDecimal("10"),
                Grain.GRAIN_MAIZE, new BigDecimal("10")),
            Map.of(
                Grain.WHEAT_BREAD, new BigDecimal("20"),
                Grain.MALTING_BARLEY, new BigDecimal("40"),
                Grain.FEED_BARLEY, new BigDecimal("15"),
                Grain.GRAIN_MAIZE, new BigDecimal("15")));

    assertThat(change.grainFactor()).isEqualByComparingTo("1.25");
    assertThat(change.feedFactor()).isEqualByComparingTo("1.5");
    assertThat(
            HarvestDeviation.of(
                harvest(
                    position(CropType.GRAIN, "600.00"),
                    position(CropType.PURCHASED_FEED, "400.00")),
                change,
                20))
        .contains(new HarvestDeviation(35, BEFORE, NOW));
  }

  /** Only kinds of grain in both issues are compared; without any nothing changes. */
  @Test
  @DisplayName("fehlende Arten: nur gemeinsame zählen, ohne gemeinsame keine Veränderung")
  void missingGrain() {
    PriceChange some =
        change(
            Map.of(
                Grain.WHEAT_BREAD, new BigDecimal("20"),
                Grain.FEED_BARLEY, new BigDecimal("10")),
            Map.of(
                Grain.WHEAT_BREAD, new BigDecimal("30"),
                Grain.GRAIN_MAIZE, new BigDecimal("99")));
    PriceChange none =
        change(
            Map.of(Grain.WHEAT_BREAD, new BigDecimal("20")),
            Map.of(Grain.GRAIN_MAIZE, new BigDecimal("99")));

    assertThat(some.grainFactor()).isEqualByComparingTo("1.5");
    assertThat(some.feedFactor()).isEqualByComparingTo("1");
    assertThat(some.canReach(50)).isTrue();
    assertThat(some.canReach(51)).isFalse();
    assertThat(none.canReach(5)).isFalse();
  }

  /** Without a harvest value there is nothing to deviate. */
  @Test
  @DisplayName("Erntewert 0 oder ohne Getreide: keine Abweichung")
  void withoutHarvest() {
    PriceChange doubled = change("20", "40");

    assertThat(HarvestDeviation.of(harvest(), doubled, 5)).isEmpty();
    assertThat(
            HarvestDeviation.of(
                harvest(position(CropType.OLD_HARVEST_STOCKS, "5000.00")), doubled, 5))
        .isEmpty();
  }

  /** Without prices known at the last review, or without newer ones, nothing is compared. */
  @Test
  @DisplayName("ohne älteren oder ohne neueren Preisstand kein Vergleich")
  void nothingToCompare() {
    GrainPriceIssue newer = issue("2026-10", "2026-11-03", "40");
    GrainPriceIssue known = issue("2023-12", "2024-01-15", "20");

    assertThat(PriceChange.since(List.of(), REVIEWED)).isEmpty();
    assertThat(PriceChange.since(List.of(newer), REVIEWED)).isEmpty();
    assertThat(PriceChange.since(List.of(known), REVIEWED)).isEmpty();
    assertThat(PriceChange.since(List.of(newer, known), LocalDate.of(2024, 1, 14))).isEmpty();
    assertThat(PriceChange.since(List.of(newer, known), LocalDate.of(2026, 11, 3))).isEmpty();
  }
}
