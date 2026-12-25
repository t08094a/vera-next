package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Closed version that applies on a day (020 FR-018, 027 FR-004). */
class ApplyingVersionTest {

  private static final LocalDate CUTOFF = LocalDate.of(2026, 2, 28);

  /** Am Tag selbst gilt die Version schon, am Tag davor noch nicht. */
  @Test
  @DisplayName("„gültig ab“ am Tag selbst zählt, am Tag danach nicht")
  void appliesFromItsDay() {
    List<MandateVersion> versions =
        List.of(version(1, LocalDate.of(2026, 1, 1)), version(2, CUTOFF));

    assertThat(ApplyingVersion.on(versions, CUTOFF.minusDays(1)))
        .map(MandateVersion::number)
        .hasValue(1);
    assertThat(ApplyingVersion.on(versions, CUTOFF)).map(MandateVersion::number).hasValue(2);
    assertThat(ApplyingVersion.on(versions, CUTOFF.plusDays(1)))
        .map(MandateVersion::number)
        .hasValue(2);
  }

  /**
   * Gleiches „gültig ab“: die zuletzt abgeschlossene Version zählt, unabhängig von der Reihenfolge.
   */
  @Test
  @DisplayName("bei gleichem „gültig ab“ zählt die zuletzt abgeschlossene Version")
  void lastClosedWins() {
    MandateVersion second = version(2, CUTOFF);
    MandateVersion third = version(3, CUTOFF);

    assertThat(ApplyingVersion.on(List.of(second, third), CUTOFF)).contains(third);
    assertThat(ApplyingVersion.on(List.of(third, second), CUTOFF)).contains(third);
  }

  /** Vor der ersten Version und ohne Version gilt nichts. */
  @Test
  @DisplayName("ohne Version an diesem Tag kein Stand")
  void noneApplies() {
    assertThat(ApplyingVersion.on(List.of(), CUTOFF)).isEmpty();
    assertThat(ApplyingVersion.on(List.of(version(1, CUTOFF.plusDays(1))), CUTOFF)).isEmpty();
  }

  /**
   * Builds a closed version without content.
   *
   * @param number the number
   * @param validFrom from when it applies
   * @return the version
   */
  private static MandateVersion version(int number, LocalDate validFrom) {
    return new MandateVersion(
        "v" + number,
        "m",
        number,
        Instant.EPOCH,
        Instant.ofEpochSecond(number),
        validFrom,
        VersionKind.DATA_CHANGE,
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        new byte[0],
        new byte[0],
        null);
  }
}
