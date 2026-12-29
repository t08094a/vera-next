package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import de.vera.next.organisation.SumReviewRule;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Entries of the rule for the review of the insured sums and the rule on a day (040 FR-010). */
class SumReviewRulesPeriodTest {

  private static final LocalDate FIRST = LocalDate.of(1900, 1, 1);

  private static final List<SumReviewRulesPeriod> TWO =
      List.of(
          new SumReviewRulesPeriod(FIRST, new SumReviewRule(5, 1, 20)),
          new SumReviewRulesPeriod(LocalDate.of(2027, 7, 1), new SumReviewRule(1, 2, 10)));

  /** Without stored rule 5 years, 1 year after a review and 20 percent apply. */
  @Test
  @DisplayName("Voreinstellung: 5 Jahre, nach Überprüfung 1 Jahr und 20 % ab 01.01.1900")
  void defaults() {
    assertThat(SumReviewRulesPeriod.DEFAULTS)
        .containsExactly(new SumReviewRulesPeriod(FIRST, new SumReviewRule(5, 1, 20)));
  }

  /** An entry applies from its first day until the next one starts. */
  @Test
  @DisplayName("Ein Eintrag gilt ab seinem Tag, bis der nächste beginnt")
  void entryOnDay() {
    assertThat(SumReviewRulesPeriod.ruleOn(TWO, LocalDate.of(2027, 6, 30)))
        .isEqualTo(new SumReviewRule(5, 1, 20));
    assertThat(SumReviewRulesPeriod.ruleOn(TWO, LocalDate.of(2027, 7, 1)))
        .isEqualTo(new SumReviewRule(1, 2, 10));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> SumReviewRulesPeriod.ruleOn(TWO, FIRST.minusDays(1)));
  }

  /** The history shows the entries in German. */
  @Test
  @DisplayName("Verlauf zeigt die Einträge auf Deutsch")
  void summary() {
    assertThat(SumReviewRulesPeriod.summary(TWO))
        .isEqualTo(
            "ab 01.01.1900: 5 Jahre, nach Überprüfung 1 Jahr, 20 %; "
                + "ab 01.07.2027: 1 Jahr, nach Überprüfung 2 Jahre, 10 %");
  }
}
