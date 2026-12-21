package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.organisation.SingleItemRuleValues;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Periods of the rules for single items and the version on a day (019 FR-011, FR-014). */
class SingleItemRulesPeriodTest {

  private static final SingleItemRuleValues FIVE_PERCENT =
      new SingleItemRuleValues(
          new BigDecimal("50000"),
          new BigDecimal("50"),
          new BigDecimal("5"),
          new BigDecimal("50000"));

  /** Without stored rules the default applies from 01.01.1900 with open end. */
  @Test
  @DisplayName("Voreinstellung 50.000 € / 50 % / 10 % / 50.000 € ab 01.01.1900 offen")
  void defaults() {
    assertThat(SingleItemRulesPeriod.DEFAULTS).hasSize(1);
    SingleItemRulesPeriod only = SingleItemRulesPeriod.DEFAULTS.getFirst();
    assertThat(only.validFrom()).isEqualTo(SingleItemRulesPeriod.FIRST_FROM);
    assertThat(only.validFrom()).isEqualTo(LocalDate.of(1900, 1, 1));
    assertThat(only.validUntil()).isNull();
    assertThat(only.values().valueLimit()).isEqualByComparingTo("50000");
    assertThat(only.values().outsideSharePercent()).isEqualByComparingTo("50");
    assertThat(only.values().depreciationPercent()).isEqualByComparingTo("10");
    assertThat(only.values().floor()).isEqualByComparingTo("50000");
  }

  /** The version on a day is the one whose period contains the day, both ends included. */
  @Test
  @DisplayName("Fassung an einem Tag: Zeitraum enthält den Tag, Grenzen eingeschlossen")
  void versionOnDay() {
    SingleItemRulesPeriod first =
        new SingleItemRulesPeriod(
            SingleItemRulesPeriod.FIRST_FROM,
            LocalDate.of(2029, 12, 31),
            SingleItemRulesPeriod.DEFAULTS.getFirst().values());
    SingleItemRulesPeriod second =
        new SingleItemRulesPeriod(LocalDate.of(2030, 1, 1), null, FIVE_PERCENT);
    List<SingleItemRulesPeriod> periods = List.of(first, second);

    assertThat(SingleItemRulesPeriod.on(periods, LocalDate.of(2022, 1, 1)))
        .contains(first.values());
    assertThat(SingleItemRulesPeriod.on(periods, LocalDate.of(2029, 12, 31)))
        .contains(first.values());
    assertThat(SingleItemRulesPeriod.on(periods, LocalDate.of(2030, 1, 1))).contains(FIVE_PERCENT);
    assertThat(SingleItemRulesPeriod.on(periods, LocalDate.of(1899, 12, 31))).isEmpty();
  }

  /** The history shows a period in German. */
  @Test
  @DisplayName("Verlauf zeigt einen Zeitraum auf Deutsch")
  void summary() {
    assertThat(new SingleItemRulesPeriod(LocalDate.of(2030, 1, 1), null, FIVE_PERCENT).summary())
        .isEqualTo(
            "ab 01.01.2030: Wertgrenze 50.000 €, außerhalb 50 %, Satz 5 %, Untergrenze 50.000 €");
  }
}
