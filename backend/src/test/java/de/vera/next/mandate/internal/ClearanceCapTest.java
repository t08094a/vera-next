package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.ValidationFailedException;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The cap of the clearance costs (013 FR-005, FR-008, FR-012; same cases as sumLimits.test.ts). */
class ClearanceCapTest {

  /**
   * Höchstbetrag = übrige × p ÷ (100 − p), auf Cent abgerundet.
   *
   * @param others the other sums
   * @param percent the share
   * @param expected the highest amount
   */
  @ParameterizedTest
  @CsvSource({
    "850000, 15, 150000.00",
    "850100, 15, 150017.64",
    "880000, 12, 120000.00",
    "100, 12.5, 14.28",
    "0, 15, 0.00",
    "0.01, 50, 0.01"
  })
  @DisplayName("Höchstbetrag = übrige × p ÷ (100 − p), auf Cent abgerundet")
  void highestAmount(String others, String percent, String expected) {
    assertThat(ClearanceCap.highestAmount(new BigDecimal(others), new BigDecimal(percent)))
        .isEqualTo(new BigDecimal(expected));
  }

  /** genau am Höchstbetrag angenommen, einen Cent darüber abgewiesen. */
  @Test
  @DisplayName("genau am Höchstbetrag angenommen, einen Cent darüber abgewiesen")
  void requireAtTheLimit() {
    ClearanceCap.require(sums("150000.00"), new BigDecimal(15));

    assertThatThrownBy(() -> ClearanceCap.require(sums("150000.01"), new BigDecimal(15)))
        .isInstanceOf(ValidationFailedException.class)
        .extracting(e -> ((ValidationFailedException) e).errors().getFirst().code())
        .isEqualTo("ABOVE_LIMIT");
  }

  /**
   * Sums of 850,000 € besides the clearance costs, spread over several fields.
   *
   * @param clearance the clearance costs
   * @return the sums
   */
  private static MandateContent.InsuredSums sums(String clearance) {
    return new MandateContent.InsuredSums(
        new BigDecimal("500000"),
        new BigDecimal("200000"),
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        new BigDecimal("50000"),
        new BigDecimal("30000"),
        new BigDecimal("65000"),
        new BigDecimal("5000"),
        new BigDecimal(clearance));
  }
}
