package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Contribution per mandate (009 FR-015, research R4, SC-002). */
class ContributionAmountTest {

  /**
   * Aufrunden auf volle Tausender, Satz in Promille, kaufmännisch auf Cent.
   *
   * @param sum the total sum
   * @param milli the rate in thousandths of per mille
   * @param cents the expected contribution in cents
   */
  @ParameterizedTest(name = "{0} € × {1} (milli) = {2} Cent")
  @DisplayName("Aufrunden auf volle Tausender, Satz in Promille, kaufmännisch auf Cent")
  @CsvSource({
    "123456.78, 600, 7440",
    "50000.00, 600, 3000",
    "50000.01, 600, 3060",
    "0.00, 600, 0",
    "0.01, 600, 60",
    "1000.00, 1, 0",
    "5000.00, 1, 1",
    "4000.00, 1, 0",
    "1000.00, 5, 1",
    "999999999.99, 99999, 9999900000",
    "123456.78, 0, 0"
  })
  void computes(String sum, int milli, long cents) {
    assertThat(ContributionAmount.cents(new BigDecimal(sum), milli)).isEqualTo(cents);
  }

  /** negative Werte werden abgewiesen. */
  @Test
  @DisplayName("negative Werte werden abgewiesen")
  void refusesNegative() {
    assertThatThrownBy(() -> ContributionAmount.cents(new BigDecimal("-0.01"), 600))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Betrag als Text mit zwei Nachkommastellen. */
  @Test
  @DisplayName("Betrag als Text mit zwei Nachkommastellen")
  void plain() {
    assertThat(ContributionAmount.plain(7440)).isEqualTo("74.40");
    assertThat(ContributionAmount.plain(5)).isEqualTo("0.05");
  }
}
