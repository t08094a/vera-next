package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Entries of the period for the termination by the acquirer (042 FR-018). */
class AcquirerTerminationRulesPeriodTest {

  private static final LocalDate FIRST = LocalDate.of(1900, 1, 1);

  private static final List<AcquirerTerminationRulesPeriod> TWO =
      List.of(
          new AcquirerTerminationRulesPeriod(FIRST, 1),
          new AcquirerTerminationRulesPeriod(LocalDate.of(2027, 7, 1), 2));

  /** Without stored rule one month applies. */
  @Test
  @DisplayName("Voreinstellung: 1 Monat ab 01.01.1900")
  void defaults() {
    assertThat(AcquirerTerminationRulesPeriod.DEFAULTS)
        .containsExactly(new AcquirerTerminationRulesPeriod(FIRST, 1));
    assertThat(
            AcquirerTerminationRulesPeriod.monthsOn(
                AcquirerTerminationRulesPeriod.DEFAULTS, LocalDate.of(2026, 12, 27)))
        .isEqualTo(1);
  }

  /** An entry applies from its first day until the next one starts. */
  @Test
  @DisplayName("Ein Eintrag gilt ab seinem Tag, bis der nächste beginnt")
  void entryOnDay() {
    assertThat(AcquirerTerminationRulesPeriod.monthsOn(TWO, LocalDate.of(2027, 6, 30)))
        .isEqualTo(1);
    assertThat(AcquirerTerminationRulesPeriod.monthsOn(TWO, LocalDate.of(2027, 7, 1))).isEqualTo(2);
    assertThat(AcquirerTerminationRulesPeriod.monthsOn(TWO, LocalDate.of(2100, 1, 1))).isEqualTo(2);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> AcquirerTerminationRulesPeriod.monthsOn(TWO, FIRST.minusDays(1)));
  }

  /** The history shows the entries in German. */
  @Test
  @DisplayName("Verlauf zeigt die Einträge auf Deutsch")
  void summary() {
    assertThat(AcquirerTerminationRulesPeriod.summary(TWO))
        .isEqualTo("ab 01.01.1900: 1 Monat; ab 01.07.2027: 2 Monate");
  }
}
