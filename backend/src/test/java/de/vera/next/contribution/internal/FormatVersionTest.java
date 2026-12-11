package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Offered format versions (009 FR-010 to FR-012). */
class FormatVersionTest {

  private static final FiscalYear YEAR_2026 = new FiscalYear(LocalDate.of(2026, 1, 1));

  /** ausgelieferte Gültigkeit: im Dezember 2026 nur noch .08. */
  @Test
  @DisplayName("ausgelieferte Gültigkeit: im Dezember 2026 nur noch .08")
  void shipped() {
    assertThat(FormatVersion.offered(shippedValidity(), YEAR_2026, LocalDate.of(2026, 12, 10)))
        .containsExactly(FormatVersion.PAIN_008_001_08);
    assertThat(FormatVersion.offered(shippedValidity(), YEAR_2026, LocalDate.of(2026, 11, 10)))
        .containsExactly(FormatVersion.PAIN_008_001_08, FormatVersion.PAIN_008_001_02);
  }

  /** nicht im Wirtschaftsjahr gültige Versionen fehlen. */
  @Test
  @DisplayName("nicht im Wirtschaftsjahr gültige Versionen fehlen")
  void outsideYear() {
    Map<FormatVersion, DatedPeriod> validity = shippedValidity();
    validity.put(FormatVersion.PAIN_008_001_08, new DatedPeriod(LocalDate.of(2027, 1, 1), null));
    assertThat(FormatVersion.offered(validity, YEAR_2026, LocalDate.of(2027, 1, 2))).isEmpty();
  }

  /** Name und Namensraum. */
  @Test
  @DisplayName("Name und Namensraum")
  void names() {
    assertThat(FormatVersion.byCode("pain.008.001.08")).contains(FormatVersion.PAIN_008_001_08);
    assertThat(FormatVersion.byCode("pain.008.001.09")).isEmpty();
    assertThat(FormatVersion.PAIN_008_001_02.namespace())
        .isEqualTo("urn:iso:std:iso:20022:tech:xsd:pain.008.001.02");
  }

  /**
   * The validity VERA ships with.
   *
   * @return per version its period
   */
  private static Map<FormatVersion, DatedPeriod> shippedValidity() {
    Map<FormatVersion, DatedPeriod> validity = new EnumMap<>(FormatVersion.class);
    for (FormatVersion version : FormatVersion.values()) {
      validity.put(version, version.shipped());
    }
    return validity;
  }
}
