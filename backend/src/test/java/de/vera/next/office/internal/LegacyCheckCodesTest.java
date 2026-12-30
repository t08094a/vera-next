package de.vera.next.office.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.shared.StateConflictException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Codes of the old system (047 FR-013). The expected values come from Python's {@code
 * hashlib.pbkdf2_hmac} with an invented secret, so they do not depend on this implementation.
 */
class LegacyCheckCodesTest {

  private final LegacyCheckCodes codes = new LegacyCheckCodes("Testgeheimnis");

  /**
   * The method of the old system.
   *
   * @param totalSum the total
   * @param positions the number of positions
   * @param code the code
   */
  @ParameterizedTest
  @DisplayName("Sollwerte des Altverfahrens, Groß- und Kleinschreibung gleich")
  @CsvSource({
    "417000, 37, 829FE84539F586069D62",
    "417000, 37, 829fe84539f586069d62",
    "0, 1, 8A06A4A015559A9CE54F",
    "999999999, 250, 9FE1F8EFDCCA9300C316",
  })
  void matches(int totalSum, int positions, String code) {
    assertThat(codes.matches(totalSum, positions, code)).isTrue();
  }

  /**
   * Every deviation is noticed.
   *
   * @param totalSum the total
   * @param positions the number of positions
   * @param code the code
   */
  @ParameterizedTest
  @DisplayName("Andere Summe, Anzahl oder anderer Code passt nicht")
  @CsvSource({
    "417001, 37, 829FE84539F586069D62",
    "417000, 38, 829FE84539F586069D62",
    "417000, 37, 829FE84539F586069D63",
  })
  void deviations(int totalSum, int positions, String code) {
    assertThat(codes.matches(totalSum, positions, code)).isFalse();
    assertThat(new LegacyCheckCodes("Anderes").matches(417000, 37, "829FE84539F586069D62"))
        .isFalse();
  }

  /** Without the secret nothing is checked. */
  @Test
  @DisplayName("Ohne Geheimnis: Prüfung nicht verfügbar")
  void withoutSecret() {
    LegacyCheckCodes none = new LegacyCheckCodes("");

    assertThatThrownBy(none::requireAvailable)
        .isInstanceOf(StateConflictException.class)
        .extracting("code")
        .isEqualTo("LEGACY_CHECK_UNAVAILABLE");
    assertThatThrownBy(() -> none.matches(1, 1, "829FE84539F586069D62"))
        .isInstanceOf(StateConflictException.class);
  }
}
