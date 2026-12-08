package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.DueDates;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Due dates of the retention rules at the boundary days in Europe/Berlin (tasks.md T009, spec 004
 * FR-001 to FR-004, FR-012, research R3, plan T-L5).
 */
class DueDatesTest {

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Kündigung zum 31.12.2030: vollständige Löschung ab 1.1.2041, nicht am 31.12.2040. */
  @Test
  @DisplayName("Kündigung zum 31.12.2030: vollständige Löschung ab 1.1.2041, nicht am 31.12.2040")
  void eraseAtTheStartOfXPlus11() {
    LocalDate endsOn = LocalDate.of(2030, 12, 31);

    assertThat(DueDates.eraseDue(endsOn, LocalDate.of(2040, 12, 31))).isFalse();
    assertThat(DueDates.eraseDue(endsOn, LocalDate.of(2041, 1, 1))).isTrue();
  }

  /** Ausschluss am 15.06.2030 wird wie eine Kündigung zum 31.12.2030 behandelt. */
  @Test
  @DisplayName("Ausschluss am 15.06.2030 wird wie eine Kündigung zum 31.12.2030 behandelt")
  void exclusionDuringTheYear() {
    LocalDate endsOn = LocalDate.of(2030, 6, 15);

    assertThat(DueDates.eraseDue(endsOn, LocalDate.of(2040, 12, 31))).isFalse();
    assertThat(DueDates.eraseDue(endsOn, LocalDate.of(2041, 1, 1))).isTrue();
    assertThat(DueDates.reduceDue(endsOn, LocalDate.of(2033, 12, 31))).isFalse();
    assertThat(DueDates.reduceDue(endsOn, LocalDate.of(2034, 1, 1))).isTrue();
  }

  /** Nicht pflichtige Angaben ab 1.1. X+4, nicht am 31.12. X+3. */
  @Test
  @DisplayName("nicht pflichtige Angaben ab 1.1. X+4, nicht am 31.12. X+3")
  void reduceAtTheStartOfXPlus4() {
    LocalDate endsOn = LocalDate.of(2030, 12, 31);

    assertThat(DueDates.reduceDue(endsOn, LocalDate.of(2033, 12, 31))).isFalse();
    assertThat(DueDates.reduceDue(endsOn, LocalDate.of(2034, 1, 1))).isTrue();
  }

  /** Grenzwerte für Abfragen: Vertragsende vor dem 1.1. J−3 bzw. J−10. */
  @Test
  @DisplayName("Grenzwerte für Abfragen: Vertragsende vor dem 1.1. J−3 bzw. J−10")
  void cutoffsForQueries() {
    LocalDate today = LocalDate.of(2041, 3, 1);

    assertThat(DueDates.reduceCutoff(today)).isEqualTo(LocalDate.of(2038, 1, 1));
    assertThat(DueDates.eraseCutoff(today)).isEqualTo(LocalDate.of(2031, 1, 1));
  }

  /** Der 1.1. beginnt um 00:00 in Europe/Berlin, nicht in UTC. */
  @Test
  @DisplayName("der 1.1. beginnt um 00:00 in Europe/Berlin, nicht in UTC")
  void todayInBerlin() {
    Instant newYearInBerlin = LocalDateTime.of(2041, 1, 1, 0, 30).atZone(BERLIN).toInstant();
    Instant beforeInBerlin = LocalDateTime.of(2040, 12, 31, 23, 59).atZone(BERLIN).toInstant();

    assertThat(DueDates.today(newYearInBerlin)).isEqualTo(LocalDate.of(2041, 1, 1));
    assertThat(DueDates.today(beforeInBerlin)).isEqualTo(LocalDate.of(2040, 12, 31));
    assertThat(newYearInBerlin.toString()).startsWith("2040-12-31T23:30");
  }

  /** Reste von Fehlanlage und Widerspruch ab 1.1. des 4. Folgejahres in Europe/Berlin. */
  @Test
  @DisplayName("Reste von Fehlanlage und Widerspruch ab 1.1. des 4. Folgejahres in Europe/Berlin")
  void residueAfterThreeFullYears() {
    Instant deletedIn2030 = LocalDateTime.of(2030, 6, 1, 12, 0).atZone(BERLIN).toInstant();
    Instant deletedOnNewYear2031 = LocalDateTime.of(2031, 1, 1, 0, 30).atZone(BERLIN).toInstant();

    assertThat(DueDates.residueDue(deletedIn2030, LocalDate.of(2033, 12, 31))).isFalse();
    assertThat(DueDates.residueDue(deletedIn2030, LocalDate.of(2034, 1, 1))).isTrue();
    assertThat(DueDates.residueDue(deletedOnNewYear2031, LocalDate.of(2034, 1, 1))).isFalse();
    assertThat(DueDates.residueDue(deletedOnNewYear2031, LocalDate.of(2035, 1, 1))).isTrue();
    assertThat(DueDates.residueCutoff(LocalDate.of(2034, 1, 1)))
        .isEqualTo(LocalDateTime.of(2031, 1, 1, 0, 0).atZone(BERLIN).toInstant());
  }

  /** Ein aktives Mandat ohne Vertragsende ist nie fällig. */
  @Test
  @DisplayName("ein aktives Mandat ohne Vertragsende ist nie fällig")
  void activeWithoutEndIsNeverDue() {
    assertThat(DueDates.reduceDue(null, LocalDate.of(2099, 1, 1))).isFalse();
    assertThat(DueDates.eraseDue(null, LocalDate.of(2099, 1, 1))).isFalse();
  }
}
