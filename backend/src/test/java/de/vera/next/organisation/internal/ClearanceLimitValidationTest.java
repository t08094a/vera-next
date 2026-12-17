package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Allowlist of the highest share of the clearance costs (013 FR-010, research R10, plan T-P4). */
class ClearanceLimitValidationTest {

  /**
   * gültige Anteile werden ohne Nullen am Ende angenommen.
   *
   * @param entered the entered share
   * @param stored the expected stored share
   */
  @ParameterizedTest
  @CsvSource({"15,15", "15.0,15", "1,1", "50,50", "50.0,50", "12.5,12.5", "10,10", "1.0,1"})
  @DisplayName("gültige Anteile werden ohne Nullen am Ende angenommen")
  void acceptsValidShares(String entered, String stored) {
    assertThat(ClearanceLimitValidation.forChange(new SumLimitsInput(0L, entered)))
        .isEqualTo(stored);
  }

  /**
   * Anteile außerhalb des Formats abgewiesen.
   *
   * @param entered the refused share
   */
  @ParameterizedTest
  @ValueSource(strings = {"100", "-1", "15,0", "15.00", "015", "1e1", " 15", "abc", ".5", "<b>"})
  @DisplayName("Anteile außerhalb des Formats abgewiesen")
  void refusesBadFormat(String entered) {
    assertThat(codes(new SumLimitsInput(0L, entered)))
        .containsExactly(new FieldError("clearanceMaxPercent", "INVALID_FORMAT"));
  }

  /**
   * Anteile außerhalb von 1 bis 50 abgewiesen.
   *
   * @param entered the refused share
   */
  @ParameterizedTest
  @ValueSource(strings = {"0", "0.9", "50.1", "51", "99.9"})
  @DisplayName("Anteile außerhalb von 1 bis 50 abgewiesen")
  void refusesOutOfRange(String entered) {
    assertThat(codes(new SumLimitsInput(0L, entered)))
        .containsExactly(new FieldError("clearanceMaxPercent", "OUT_OF_RANGE"));
  }

  /** fehlende Werte und negative Version abgewiesen. */
  @Test
  @DisplayName("fehlende Werte und negative Version abgewiesen")
  void refusesMissingValues() {
    assertThat(codes(new SumLimitsInput(null, null)))
        .containsExactly(
            new FieldError("version", "REQUIRED"),
            new FieldError("clearanceMaxPercent", "REQUIRED"));
    assertThat(codes(new SumLimitsInput(-1L, "")))
        .containsExactly(
            new FieldError("version", "OUT_OF_RANGE"),
            new FieldError("clearanceMaxPercent", "REQUIRED"));
  }

  /**
   * The field errors of a refused input.
   *
   * @param input the input
   * @return the errors
   */
  private static List<FieldError> codes(SumLimitsInput input) {
    try {
      ClearanceLimitValidation.forChange(input);
      return List.of();
    } catch (ValidationFailedException e) {
      return e.errors();
    }
  }
}
