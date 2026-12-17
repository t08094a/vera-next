package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.MandateContent.InsuredSums;
import de.vera.next.mandate.internal.Position;
import de.vera.next.mandate.internal.PositionKind;
import de.vera.next.mandate.internal.PositionSums;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Sums from positions (spec 010 FR-005, SC-002; tasks.md T004). */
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

  /** Summe mit Positionen = Summe aus Betrag mal Anzahl, auf den Cent. */
  @Test
  @DisplayName("Summe mit Positionen = Summe aus Betrag mal Anzahl, auf den Cent")
  void computed() {
    InsuredSums sums =
        PositionSums.apply(
            entered(),
            List.of(
                position("deadStock", "12500.50", 2),
                position("deadStock", "0.01", 3),
                position("livestock", "0", 1)));
    assertThat(sums.deadStock()).isEqualByComparingTo("25001.03");
    assertThat(sums.livestock()).isEqualByComparingTo("0.00");
    assertThat(sums.harvestValue()).isEqualByComparingTo(TEN);
    assertThat(sums.total()).isEqualByComparingTo("25071.03");
  }

  /** Ohne Positionen bleiben die eingegebenen Summen. */
  @Test
  @DisplayName("Ohne Positionen bleiben die eingegebenen Summen")
  void withoutPositions() {
    assertThat(PositionSums.apply(entered(), List.of())).isEqualTo(entered());
    assertThat(PositionSums.computed(List.of())).isEmpty();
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
