package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.PositionSums;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Sums from positions (spec 010 FR-005, SC-002; spec 017 FR-001, tasks.md T002). */
class PositionSumsTest {

  private static final BigDecimal TEN = new BigDecimal("10.00");

  /**
   * A position.
   *
   * @param sum the insured sum
   * @param amount the amount
   * @param quantity the quantity
   * @return the position
   */
  private static Position position(String sum, String amount, int quantity) {
    return new Position(
        "p" + sum + amount + quantity,
        PositionKind.GENERAL,
        sum,
        "Titel",
        new BigDecimal(amount),
        quantity,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        Instant.EPOCH);
  }

  /**
   * Nine equal sums.
   *
   * @return the sums
   */
  private static InsuredSums entered() {
    return new InsuredSums(TEN, TEN, TEN, TEN, TEN, TEN, TEN, TEN, TEN);
  }

  /** Summe mit Positionen = Summe aus Betrag mal Anzahl, auf den Cent; ohne Positionen 0,00. */
  @Test
  @DisplayName(
      "Summe mit Positionen = Summe aus Betrag mal Anzahl, auf den Cent; ohne Positionen 0,00")
  void computed() {
    InsuredSums sums =
        PositionSums.apply(
            entered(),
            List.of(
                position("deadStock", "12500.50", 2),
                position("deadStock", "0.01", 3),
                position("livestock", "0", 1)));
    assertThat(sums.deadStock()).isEqualByComparingTo("25001.03");
    assertThat(sums.deadStock().scale()).isEqualTo(2);
    assertThat(sums.livestock()).isEqualByComparingTo("0.00");
    assertThat(sums.harvestValue()).isEqualTo(new BigDecimal("0.00"));
    assertThat(sums.deadStockCommercial()).isEqualTo(new BigDecimal("0.00"));
    assertThat(sums.deadStockSingleItems()).isEqualTo(new BigDecimal("0.00"));
    assertThat(sums.householdContents()).isEqualTo(new BigDecimal("0.00"));
    assertThat(sums.total()).isEqualByComparingTo("25031.03");
  }

  /**
   * Ohne Positionen sind alle Summen 1 bis 4 0,00; die Einzelwerte 5 bis 7 bleiben (017 FR-001,
   * FR-004).
   */
  @Test
  @DisplayName("Ohne Positionen sind alle Summen 1 bis 4 0,00; die Einzelwerte 5 bis 7 bleiben")
  void withoutPositions() {
    InsuredSums sums = PositionSums.apply(entered(), List.of());
    for (String field : InsuredSums.POSITION_SUMS) {
      assertThat(sums.byField().get(field)).as(field).isEqualTo(new BigDecimal("0.00"));
    }
    assertThat(sums.precautionaryCover()).isEqualTo(TEN);
    assertThat(sums.fireBrigadeCosts()).isEqualTo(TEN);
    assertThat(sums.clearanceAndSalvageCosts()).isEqualTo(TEN);
  }

  /** Positionen unter 4 in mehreren Gebäuden und Räumen zählen alle (015, 016). */
  @Test
  @DisplayName("Positionen unter 4 in mehreren Gebäuden und Räumen zählen alle")
  void householdContentsAcrossBuildings() {
    InsuredSums sums =
        PositionSums.apply(
            entered(),
            List.of(
                position("householdContents", "1000", 1).withGroup("room-1"),
                position("householdContents", "250.50", 2).withGroup("misc-building-2")));
    assertThat(sums.householdContents()).isEqualByComparingTo("1501.00");
  }

  /** Positionssummen und Einzelwerte teilen die neun Felder ohne Überschneidung. */
  @Test
  @DisplayName("Positionssummen und Einzelwerte teilen die neun Felder ohne Überschneidung")
  void fieldPartition() {
    Set<String> union = new HashSet<>(InsuredSums.POSITION_SUMS);
    union.addAll(InsuredSums.SINGLE_VALUES);
    assertThat(union).containsExactlyInAnyOrderElementsOf(InsuredSums.FIELDS);
    assertThat(InsuredSums.POSITION_SUMS).doesNotContainAnyElementsOf(InsuredSums.SINGLE_VALUES);
    assertThat(InsuredSums.POSITION_SUMS).hasSize(6);
  }

  /** Summen über dem Höchstbetrag werden erkannt. */
  @Test
  @DisplayName("Summen über dem Höchstbetrag werden erkannt")
  void exceeding() {
    assertThat(
            PositionSums.exceeding(
                List.of(
                    position("deadStock", "999999999.99", 1), position("deadStock", "0.01", 1))))
        .containsExactly("deadStock");
    assertThat(PositionSums.exceeding(List.of(position("deadStock", "999999999.99", 1)))).isEmpty();
    assertThat(PositionSums.exceeding(List.of(position("deadStock", "100000000", 10))))
        .containsExactly("deadStock");
  }
}
