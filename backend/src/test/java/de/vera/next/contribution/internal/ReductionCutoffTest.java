package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Cutoff for reductions (027 FR-006, FR-007; data-model.md: ReductionCutoff). */
class ReductionCutoffTest {

  /**
   * Der Stichtag liegt immer im Wirtschaftsjahr.
   *
   * @param start first day of the fiscal year
   * @param month the month
   * @param day the day, or empty for the last day of the month
   * @param expected the cutoff
   */
  @ParameterizedTest(name = "Jahr ab {0}, Monat {1}, Tag {2}: {3}")
  @DisplayName("der Stichtag liegt im Wirtschaftsjahr, auch im Schaltjahr und ab 01.07.")
  @CsvSource({
    "2026-01-01, 2, , 2026-02-28",
    "2028-01-01, 2, , 2028-02-29",
    "2028-01-01, 2, 28, 2028-02-28",
    "2026-07-01, 2, , 2027-02-28",
    "2027-07-01, 2, , 2028-02-29",
    "2026-07-01, 9, 30, 2026-09-30",
    "2026-07-01, 7, 1, 2026-07-01",
    "2026-07-01, 6, , 2027-06-30",
    "2026-01-01, 12, 31, 2026-12-31"
  })
  void liesInTheFiscalYear(LocalDate start, int month, @Nullable Integer day, LocalDate expected) {
    ReductionCutoff cutoff = cutoff(month, day, "2000-01-01", null);
    FiscalYear year = new FiscalYear(start);

    assertThat(cutoff.dateIn(year)).isEqualTo(expected);
    assertThat(year.contains(cutoff.dateIn(year))).isTrue();
  }

  /** Es gilt der Eintrag, dessen Zeitraum den ersten Tag des Wirtschaftsjahres enthält. */
  @Test
  @DisplayName("es gilt der Eintrag am ersten Tag des Jahres; ein Beginn mittendrin zählt später")
  void appliesByFirstDay() {
    ContributionSettings settings =
        settings(
            List.of(
                cutoff(2, null, "2000-01-01", "2027-05-31"),
                cutoff(3, 31, "2027-06-01", "2028-12-31")));

    assertThat(settings.cutoffIn(year(2027))).contains(LocalDate.of(2027, 2, 28));
    assertThat(settings.cutoffIn(year(2028))).contains(LocalDate.of(2028, 3, 31));
    assertThat(settings.cutoffIn(year(2029))).isEmpty();
    assertThat(settings.cutoffIn(year(1999))).isEmpty();
  }

  /** Ohne Eingabe gilt der letzte Tag im Februar. */
  @Test
  @DisplayName("Voreinstellung: letzter Tag im Februar für jedes Jahr")
  void defaultsToEndOfFebruary() {
    ContributionSettings settings = ContributionSettings.defaults();

    assertThat(settings.cutoffIn(year(2026))).contains(LocalDate.of(2026, 2, 28));
    assertThat(settings.cutoffIn(year(2028))).contains(LocalDate.of(2028, 2, 29));
  }

  /**
   * Tage, die es nicht in jedem Jahr gibt, sind nicht möglich.
   *
   * @param month the month
   * @param day the day
   */
  @ParameterizedTest(name = "{1}.{0}.")
  @DisplayName("ein fester Tag muss in jedem Jahr vorkommen")
  @CsvSource({"2, 29", "2, 30", "4, 31", "1, 0", "1, 32", "0, 1", "13, 1"})
  void refusesDaysThatDoNotExistEveryYear(int month, int day) {
    assertThat(ReductionCutoff.existsEveryYear(month, day)).isFalse();
    assertThatThrownBy(() -> cutoff(month, day, "2000-01-01", null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * Builds a fiscal year from 1 January.
   *
   * @param year the calendar year
   * @return the fiscal year
   */
  private static FiscalYear year(int year) {
    return new FiscalYear(LocalDate.of(year, 1, 1));
  }

  /**
   * Builds a cutoff without note.
   *
   * @param month the month
   * @param day the day, or {@code null} for the last day
   * @param from first day of the period
   * @param until last day, or {@code null}
   * @return the cutoff
   */
  private static ReductionCutoff cutoff(
      int month, @Nullable Integer day, String from, @Nullable String until) {
    return new ReductionCutoff(
        month,
        day,
        new DatedPeriod(LocalDate.parse(from), until == null ? null : LocalDate.parse(until)),
        null);
  }

  /**
   * Builds settings with cutoffs.
   *
   * @param cutoffs the cutoffs
   * @return the settings
   */
  private static ContributionSettings settings(List<ReductionCutoff> cutoffs) {
    ContributionSettings defaults = ContributionSettings.defaults();
    return new ContributionSettings(
        null,
        MonthDay.of(1, 1),
        defaults.remittance(),
        List.of(),
        defaults.formatValidity(),
        cutoffs);
  }
}
