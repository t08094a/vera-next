package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The conversion of position amounts (010 FR-030) with the same cases as the conversion of the sums
 * in the browser ({@code vatConversion.test.ts}, 008).
 */
class PositionVatConversionTest {

  /**
   * Converts like {@code positionNetAmount} in the browser.
   *
   * @param gross the amount per piece with VAT
   * @param rate the rate
   * @return the amount without VAT as text
   */
  private static String net(String gross, String rate) {
    return PositionVatConversion.roundedNet(
            new BigDecimal(gross), PositionVatConversion.tenths(rate))
        .toPlainString();
  }

  /** Exact results stay, all others are rounded up to full 50 € (Jochen 2026-12-16). */
  @Test
  @DisplayName("Netto je Stück, aufgerundet auf volle 50 €")
  void roundsUpToFifty() {
    assertThat(net("119.00", "19")).isEqualTo("100.00");
    assertThat(net("10700.00", "7")).isEqualTo("10000.00");
    assertThat(net("0.00", "19")).isEqualTo("0.00");
    assertThat(net("1.00", "19")).isEqualTo("50.00");
    assertThat(net("100.00", "19")).isEqualTo("100.00");
    assertThat(net("119.01", "19")).isEqualTo("150.00");
    assertThat(net("10701.00", "7")).isEqualTo("10050.00");
    assertThat(net("59.50", "19")).isEqualTo("50.00");
    assertThat(net("999999999.99", "19")).isEqualTo("840336150.00");
  }

  /** Rates with one decimal, and rates not in API format. */
  @Test
  @DisplayName("Sätze mit einer Nachkommastelle; andere Formate abgewiesen")
  void rates() {
    assertThat(PositionVatConversion.tenths("5.5")).isEqualByComparingTo("55");
    assertThatThrownBy(() -> PositionVatConversion.tenths("19,0"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> PositionVatConversion.tenths("100"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * A position under Erntewerte.
   *
   * @param harvest the inputs
   * @param amount the stored amount
   * @return the position
   */
  private static Position harvestPosition(HarvestDetails harvest, String amount) {
    return new Position(
        "h",
        PositionKind.HARVEST,
        "harvestValue",
        "Getreide",
        new java.math.BigDecimal(amount),
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        harvest,
        java.time.Instant.EPOCH);
  }

  /** Calculated harvest values convert their price; amount-only ones like other positions. */
  @Test
  @DisplayName("Erntewerte: Preis netto, Betrag neu und auf 50 € aufgerundet (014 FR-010)")
  void harvestValues() {
    HarvestDetails grain =
        new HarvestDetails(
            CropType.GRAIN,
            new BigDecimal("12.5"),
            new BigDecimal("65.5"),
            null,
            null,
            new BigDecimal("18.40"));
    HarvestDetails stocks =
        new HarvestDetails(CropType.OLD_HARVEST_STOCKS, null, null, null, null, null);
    var converted =
        PositionVatConversion.convert(
            java.util.List.of(
                harvestPosition(grain, "15065.00"), harvestPosition(stocks, "10700.00")),
            "7");
    Position grainConverted = converted.get(0);
    assertThat(grainConverted.amount().toPlainString()).isEqualTo("14100.00");
    assertThat(java.util.Objects.requireNonNull(grainConverted.harvest()).price())
        .isEqualByComparingTo("17.20");
    assertThat(converted.get(1).amount().toPlainString()).isEqualTo("10000.00");
  }

  /** Der Preis eines Einzelstücks wird wie der Betrag netto, auf volle Cent (019 FR-004). */
  @Test
  @DisplayName("Einzelstück: Preis netto auf Cent, Betrag auf 50 € aufgerundet (019)")
  void singleItemPrice() {
    SingleItemDetails item =
        new SingleItemDetails(
            false,
            true,
            java.time.LocalDate.of(2022, 1, 1),
            null,
            new BigDecimal("59500"),
            null,
            null,
            null,
            null);
    Position position =
        new Position(
            "s",
            PositionKind.GENERAL,
            "deadStockSingleItems",
            "Mähdrescher",
            new BigDecimal("59500"),
            1,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            java.time.Instant.EPOCH,
            null,
            item);

    Position converted =
        PositionVatConversion.convert(java.util.List.of(position), "19").getFirst();

    assertThat(converted.amount()).isEqualByComparingTo("50000.00");
    assertThat(converted.singleItem()).isNotNull();
    assertThat(converted.singleItem().price()).isEqualByComparingTo("50000.00");
    assertThat(converted.singleItem().firstDepreciationOn()).isEqualTo(item.firstDepreciationOn());
  }
}
