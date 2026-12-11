package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Creditor identifier (009 FR-002). */
class CreditorIdTest {

  /**
   * gültige Gläubiger-IDs werden angenommen.
   *
   * @param id the identifier
   */
  @ParameterizedTest
  @DisplayName("gültige Gläubiger-IDs werden angenommen")
  @ValueSource(strings = {"DE98ZZZ09999999999", "DE98ABC09999999999", "AT61ZZZ01234567890"})
  void accepts(String id) {
    assertThat(CreditorId.valid(id)).isTrue();
  }

  /**
   * falsche Prüfziffer, Form oder Schreibweise wird abgewiesen.
   *
   * @param id the identifier
   */
  @ParameterizedTest
  @DisplayName("falsche Prüfziffer, Form oder Schreibweise wird abgewiesen")
  @ValueSource(
      strings = {
        "DE97ZZZ09999999999",
        "DE98ZZZ0999999999",
        "de98ZZZ09999999999",
        "DE98 ZZZ 09999999999",
        "DE98ZZZ0999999999A",
        ""
      })
  void refuses(String id) {
    assertThat(CreditorId.valid(id)).isFalse();
  }
}
