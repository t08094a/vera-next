package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.MonthDay;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Fiscal year (009 FR-003, FR-013). */
class FiscalYearTest {

  /** Kalenderjahr als Wirtschaftsjahr. */
  @Test
  @DisplayName("Kalenderjahr als Wirtschaftsjahr")
  void calendarYear() {
    FiscalYear year = FiscalYear.containing(MonthDay.of(1, 1), LocalDate.of(2026, 12, 10));
    assertThat(year.start()).isEqualTo(LocalDate.of(2026, 1, 1));
    assertThat(year.end()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(year.label()).isEqualTo("2026");
    assertThat(year.previous().label()).isEqualTo("2025");
  }

  /** abweichendes Wirtschaftsjahr wird nach dem Beginn benannt. */
  @Test
  @DisplayName("abweichendes Wirtschaftsjahr wird nach dem Beginn benannt")
  void shiftedYear() {
    FiscalYear year = FiscalYear.containing(MonthDay.of(7, 1), LocalDate.of(2026, 3, 1));
    assertThat(year.start()).isEqualTo(LocalDate.of(2025, 7, 1));
    assertThat(year.end()).isEqualTo(LocalDate.of(2026, 6, 30));
    assertThat(year.label()).isEqualTo("2025/26");
    assertThat(year.contains(LocalDate.of(2026, 6, 30))).isTrue();
    assertThat(year.contains(LocalDate.of(2026, 7, 1))).isFalse();
    assertThat(FiscalYear.containing(MonthDay.of(10, 1), LocalDate.of(2099, 10, 1)).label())
        .isEqualTo("2099/00");
  }
}
