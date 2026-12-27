package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Entries of the rule for the handover and the days on a day (033 FR-007, FR-010). */
class HandoverRulesPeriodTest {

  private static final LocalDate FIRST = LocalDate.of(1900, 1, 1);

  private static final List<HandoverRulesPeriod> TWO =
      List.of(
          new HandoverRulesPeriod(FIRST, 20),
          new HandoverRulesPeriod(LocalDate.of(2027, 7, 1), 1));

  /** Without stored rule 20 days apply. */
  @Test
  @DisplayName("Voreinstellung: 20 Tage ab 01.01.1900")
  void defaults() {
    assertThat(HandoverRulesPeriod.DEFAULTS).containsExactly(new HandoverRulesPeriod(FIRST, 20));
    assertThat(HandoverRulesPeriod.daysOn(HandoverRulesPeriod.DEFAULTS, LocalDate.of(2026, 12, 27)))
        .isEqualTo(20);
  }

  /** An entry applies from its first day until the next one starts. */
  @Test
  @DisplayName("Ein Eintrag gilt ab seinem Tag, bis der nächste beginnt")
  void entryOnDay() {
    assertThat(HandoverRulesPeriod.daysOn(TWO, LocalDate.of(2027, 6, 30))).isEqualTo(20);
    assertThat(HandoverRulesPeriod.daysOn(TWO, LocalDate.of(2027, 7, 1))).isEqualTo(1);
    assertThat(HandoverRulesPeriod.daysOn(TWO, LocalDate.of(2100, 1, 1))).isEqualTo(1);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> HandoverRulesPeriod.daysOn(TWO, FIRST.minusDays(1)));
  }

  /** The history shows the entries in German. */
  @Test
  @DisplayName("Verlauf zeigt die Einträge auf Deutsch")
  void summary() {
    assertThat(HandoverRulesPeriod.summary(TWO))
        .isEqualTo("ab 01.01.1900: 20 Tage; ab 01.07.2027: 1 Tag");
  }
}
