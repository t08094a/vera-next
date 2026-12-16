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
   * Converts like the browser.
   *
   * @param gross the amount with VAT
   * @param rate the rate
   * @return the amount without VAT as text
   */
  private static String net(String gross, String rate) {
    return PositionVatConversion.net(new BigDecimal(gross), PositionVatConversion.tenths(rate))
        .toPlainString();
  }

  /** 19 % and 7 % are taken out exactly. */
  @Test
  @DisplayName("19 % und 7 % werden herausgerechnet")
  void wholeRates() {
    assertThat(net("119000.00", "19")).isEqualTo("100000.00");
    assertThat(net("10700.00", "7")).isEqualTo("10000.00");
    assertThat(net("0.00", "19")).isEqualTo("0.00");
  }

  /** Rounding to the cent is half up. */
  @Test
  @DisplayName("Rundung kaufmännisch auf Cent")
  void rounding() {
    assertThat(net("1.00", "19")).isEqualTo("0.84");
    assertThat(net("0.01", "7")).isEqualTo("0.01");
    assertThat(net("0.01", "19")).isEqualTo("0.01");
    assertThat(net("2.38", "19")).isEqualTo("2.00");
    assertThat(net("0.06", "19")).isEqualTo("0.05");
    assertThat(net("0.03", "19")).isEqualTo("0.03");
    assertThat(net("0.08", "7")).isEqualTo("0.07");
    assertThat(net("16.05", "7")).isEqualTo("15.00");
    assertThat(net("999999999.99", "19")).isEqualTo("840336134.45");
    assertThat(net("999999999.99", "7")).isEqualTo("934579439.24");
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
