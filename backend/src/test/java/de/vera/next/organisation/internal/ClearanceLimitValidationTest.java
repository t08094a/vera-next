package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.List;
import org.jspecify.annotations.Nullable;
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
    assertThat(ClearanceLimitValidation.forChange(input(0L, entered)).clearanceMaxPercent())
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
    assertThat(codes(input(0L, entered)))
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
    assertThat(codes(input(0L, entered)))
        .containsExactly(new FieldError("clearanceMaxPercent", "OUT_OF_RANGE"));
  }

  /** fehlende Werte und negative Version abgewiesen. */
  @Test
  @DisplayName("fehlende Werte und negative Version abgewiesen")
  void refusesMissingValues() {
    assertThat(codes(new SumLimitsInput(null, null, "7.5", "30", null, null, null, null)))
        .containsExactly(
            new FieldError("version", "REQUIRED"),
            new FieldError("clearanceMaxPercent", "REQUIRED"));
    assertThat(codes(input(-1L, "")))
        .containsExactly(
            new FieldError("version", "OUT_OF_RANGE"),
            new FieldError("clearanceMaxPercent", "REQUIRED"));
  }

  /**
   * gültige Spannen ohne Nullen am Ende angenommen (014).
   *
   * @param low the lower bound
   * @param high the upper bound
   * @param storedLow the expected lower bound
   * @param storedHigh the expected upper bound
   */
  @ParameterizedTest
  @CsvSource({"7.5,30,7.5,30", "0,100,0,100", "10.0,25.0,10,25", "0,0.1,0,0.1"})
  @DisplayName("gültige Spannen der Aufräumarbeiten angenommen")
  void acceptsValidRanges(String low, String high, String storedLow, String storedHigh) {
    ClearanceLimitValidation.SumLimits limits =
        ClearanceLimitValidation.forChange(
            new SumLimitsInput(0L, "15", low, high, null, null, null, null));
    assertThat(limits.harvestClearanceMinPercent()).isEqualTo(storedLow);
    assertThat(limits.harvestClearanceMaxPercent()).isEqualTo(storedHigh);
  }

  /** ungültige Spannen abgewiesen (014). */
  @Test
  @DisplayName("ungültige Spannen der Aufräumarbeiten abgewiesen")
  void refusesBadRanges() {
    assertThat(codes(new SumLimitsInput(0L, "15", "30", "30", null, null, null, null)))
        .containsExactly(new FieldError("harvestClearanceMinPercent", "OUT_OF_RANGE"));
    assertThat(codes(new SumLimitsInput(0L, "15", "31", "30", null, null, null, null)))
        .containsExactly(new FieldError("harvestClearanceMinPercent", "OUT_OF_RANGE"));
    assertThat(codes(new SumLimitsInput(0L, "15", "7.5", "100.1", null, null, null, null)))
        .containsExactly(new FieldError("harvestClearanceMaxPercent", "OUT_OF_RANGE"));
    assertThat(codes(new SumLimitsInput(0L, "15", "7,5", "1000", null, null, null, null)))
        .containsExactly(
            new FieldError("harvestClearanceMinPercent", "INVALID_FORMAT"),
            new FieldError("harvestClearanceMaxPercent", "INVALID_FORMAT"));
    assertThat(codes(new SumLimitsInput(0L, "15", null, "", null, null, null, null)))
        .containsExactly(
            new FieldError("harvestClearanceMinPercent", "REQUIRED"),
            new FieldError("harvestClearanceMaxPercent", "REQUIRED"));
  }

  /**
   * An input with the default range.
   *
   * @param version the version
   * @param percent the highest share
   * @return the input
   */
  private static SumLimitsInput input(@Nullable Long version, @Nullable String percent) {
    return new SumLimitsInput(version, percent, "7.5", "30", null, null, null, null);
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

  /** Most positions and the first mandate number are checked against their ranges (024). */
  @Test
  @DisplayName("Höchstzahl Positionen 100 bis 10000, erste Mandatsnummer 10000 bis 99999")
  void mandateLimits() {
    SumLimitsInput valid = new SumLimitsInput(0L, "15", "7.5", "30", null, null, 5000, 30000);
    assertThat(ClearanceLimitValidation.forChange(valid).maxPositions()).isEqualTo(5000);
    assertThat(ClearanceLimitValidation.forChange(valid).firstMandateNumber()).isEqualTo(30000);
    assertThat(codes(new SumLimitsInput(0L, "15", "7.5", "30", null, null, 99, 9999)))
        .containsExactlyInAnyOrder(
            new FieldError("maxPositions", "OUT_OF_RANGE"),
            new FieldError("firstMandateNumber", "OUT_OF_RANGE"));
    assertThat(codes(new SumLimitsInput(0L, "15", "7.5", "30", null, null, 10_001, 100_000)))
        .containsExactlyInAnyOrder(
            new FieldError("maxPositions", "OUT_OF_RANGE"),
            new FieldError("firstMandateNumber", "OUT_OF_RANGE"));
  }
}
