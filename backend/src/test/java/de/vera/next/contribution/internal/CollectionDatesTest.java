package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** TARGET2 business days and due dates (009 FR-019, research R5). */
class CollectionDatesTest {

  /** Ostern wird richtig berechnet. */
  @Test
  @DisplayName("Ostern wird richtig berechnet")
  void easter() {
    assertThat(CollectionDates.easterSunday(2024)).isEqualTo(LocalDate.of(2024, 3, 31));
    assertThat(CollectionDates.easterSunday(2026)).isEqualTo(LocalDate.of(2026, 4, 5));
    assertThat(CollectionDates.easterSunday(2027)).isEqualTo(LocalDate.of(2027, 3, 28));
  }

  /** Wochenenden und TARGET2-Feiertage sind keine Geschäftstage. */
  @Test
  @DisplayName("Wochenenden und TARGET2-Feiertage sind keine Geschäftstage")
  void holidays() {
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 12, 12))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 12, 25))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 4, 3))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 4, 6))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 5, 1))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2027, 1, 1))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 12, 24))).isTrue();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 10, 3))).isFalse();
    assertThat(CollectionDates.businessDay(LocalDate.of(2026, 10, 5))).isTrue();
  }

  /** frühester Tag ist der zweite Geschäftstag nach heute. */
  @Test
  @DisplayName("frühester Tag ist der zweite Geschäftstag nach heute")
  void earliest() {
    assertThat(CollectionDates.earliest(LocalDate.of(2026, 12, 10)))
        .isEqualTo(LocalDate.of(2026, 12, 14));
    assertThat(CollectionDates.earliest(LocalDate.of(2026, 12, 23)))
        .isEqualTo(LocalDate.of(2026, 12, 28));
  }

  /** zulässig nur zwischen frühestem Tag und 30 Tagen, an Geschäftstagen. */
  @Test
  @DisplayName("zulässig nur zwischen frühestem Tag und 30 Tagen, an Geschäftstagen")
  void allowed() {
    LocalDate today = LocalDate.of(2026, 12, 10);
    assertThat(CollectionDates.allowed(LocalDate.of(2026, 12, 11), today)).isFalse();
    assertThat(CollectionDates.allowed(LocalDate.of(2026, 12, 14), today)).isTrue();
    assertThat(CollectionDates.allowed(LocalDate.of(2026, 12, 25), today)).isFalse();
    assertThat(CollectionDates.allowed(LocalDate.of(2027, 1, 8), today)).isTrue();
    assertThat(CollectionDates.allowed(LocalDate.of(2027, 1, 11), today)).isFalse();
  }
}
