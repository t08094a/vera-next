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
}
