package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import de.vera.next.organisation.internal.SingleItemRulesInput.PeriodInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks of the rules for single items of an administrator (019 FR-014, FR-015; plan T-A7). */
class SingleItemRulesValidationTest {

  /**
   * A period with the default values.
   *
   * @param from the first day
   * @param until the last day, or null
   * @return the input
   */
  private static PeriodInput period(String from, @Nullable String until) {
    return new PeriodInput(from, until, "50000", "50", "10", "50000");
  }

  /**
   * The field errors of a refused input.
   *
   * @param periods the periods
   * @return the errors
   */
  private static List<FieldError> errors(List<@Nullable PeriodInput> periods) {
    try {
      SingleItemRulesValidation.forChange(new SingleItemRulesInput(0L, periods));
    } catch (ValidationFailedException failure) {
      return failure.errors();
    }
    throw new AssertionError("Input was accepted");
  }

  /** Zwei lückenlose Zeiträume ab 1900, der letzte offen, werden sortiert übernommen. */
  @Test
  @DisplayName("Lückenlose Zeiträume ab 1900, letzter offen: übernommen und sortiert")
  void accepted() {
    List<SingleItemRulesPeriod> periods =
        SingleItemRulesValidation.forChange(
            new SingleItemRulesInput(
                3L,
                List.of(
                    new PeriodInput("2030-01-01", null, "60000.50", "40", "7.5", "45000"),
                    period("1900-01-01", "2029-12-31"))));

    assertThat(periods)
        .extracting(SingleItemRulesPeriod::validFrom)
        .containsExactly(LocalDate.of(1900, 1, 1), LocalDate.of(2030, 1, 1));
    SingleItemRulesPeriod later = periods.getLast();
    assertThat(later.validUntil()).isNull();
    assertThat(later.values().valueLimit()).isEqualByComparingTo("60000.50");
    assertThat(later.values().depreciationPercent()).isEqualByComparingTo("7.5");
    assertThat(later.values().floor()).isEqualByComparingTo("45000");
  }

  /** Bereiche, Formate und Untergrenze über der Wertgrenze werden je Feld abgewiesen. */
  @Test
  @DisplayName("Bereiche, Formate, Untergrenze über Wertgrenze → Feldfehler")
  void values() {
    assertThat(errors(List.of(new PeriodInput("1900-01-01", null, "0", "100", "0", "1000000000"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("periods[0].valueLimit", "OUT_OF_RANGE"),
            tuple("periods[0].outsideSharePercent", "OUT_OF_RANGE"),
            tuple("periods[0].depreciationPercent", "OUT_OF_RANGE"),
            tuple("periods[0].floor", "INVALID_FORMAT"));
    assertThat(errors(List.of(new PeriodInput("1900-01-01", null, "50000", "5,5", "10.25", "x"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactlyInAnyOrder(
            tuple("periods[0].outsideSharePercent", "INVALID_FORMAT"),
            tuple("periods[0].depreciationPercent", "INVALID_FORMAT"),
            tuple("periods[0].floor", "INVALID_FORMAT"));
    assertThat(errors(List.of(new PeriodInput("1900-01-01", null, "50000", "50", "10", "60000"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].floor", "FLOOR_ABOVE_LIMIT"));
    assertThat(errors(List.of(new PeriodInput(null, null, null, null, null, null))))
        .extracting(FieldError::code)
        .containsOnly("REQUIRED");
  }

  /** Zeiträume müssen 1900 beginnen, lückenlos folgen und offen enden. */
  @Test
  @DisplayName("Erster ab 1900, keine Lücke, keine Überschneidung, letzter offen")
  void periods() {
    assertThat(errors(List.of(period("2000-01-01", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].validFrom", "FIRST_FROM"));
    assertThat(errors(List.of(period("1900-01-01", "2029-12-31"), period("2030-02-01", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[1].validFrom", "GAP"));
    assertThat(errors(List.of(period("1900-01-01", "2030-06-30"), period("2030-01-01", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[1].validFrom", "OVERLAP"));
    assertThat(errors(List.of(period("1900-01-01", null), period("2030-01-01", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].validUntil", "OPEN_END"));
    assertThat(errors(List.of(period("1900-01-01", "2029-12-31"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].validUntil", "OPEN_END"));
    assertThat(errors(List.of(period("1900-01-01", "1899-12-31"))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].validUntil", "INVALID_DATE"));
    assertThat(errors(List.of(period("2021-02-30", null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[0].validFrom", "INVALID_FORMAT"));
  }

  /** Höchstens 50 Zeiträume; Version Pflicht. */
  @Test
  @DisplayName("Mehr als 50 Zeiträume oder ohne Version → abgewiesen")
  void limits() {
    List<@Nullable PeriodInput> many =
        new ArrayList<>(Collections.nCopies(51, period("1900-01-01", null)));
    assertThat(errors(many))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods", "TOO_MANY"));
    assertThatThrownBy(() ->
            SingleItemRulesValidation.forChange(
                new SingleItemRulesInput(null, List.of(period("1900-01-01", null)))))
        .isInstanceOf(ValidationFailedException.class);
  }
}
