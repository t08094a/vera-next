package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import de.vera.next.organisation.internal.AcquirerTerminationRulesInput.PeriodInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks of the period for the termination by the acquirer of an administrator (042 FR-018; plan
 * T-W9).
 */
class AcquirerTerminationRulesValidationTest {

  private static final String FIRST = "1900-01-01";

  /**
   * The field errors of a refused input.
   *
   * @param version the version
   * @param periods the entries
   * @return the errors
   */
  private static List<FieldError> errors(
      @Nullable Long version, @Nullable List<@Nullable PeriodInput> periods) {
    try {
      AcquirerTerminationRulesValidation.forChange(
          new AcquirerTerminationRulesInput(version, periods));
    } catch (ValidationFailedException failure) {
      return failure.errors();
    }
    throw new AssertionError("Input was accepted");
  }

  /** Entries are taken over in the order of their first day; the limits are included. */
  @Test
  @DisplayName("Gültige Einträge werden nach dem ersten Tag sortiert übernommen, 1 bis 12 Monate")
  void accepted() {
    assertThat(
            AcquirerTerminationRulesValidation.forChange(
                new AcquirerTerminationRulesInput(
                    3L, List.of(new PeriodInput("2027-07-01", 12), new PeriodInput(FIRST, 1)))))
        .containsExactly(
            new AcquirerTerminationRulesPeriod(LocalDate.of(1900, 1, 1), 1),
            new AcquirerTerminationRulesPeriod(LocalDate.of(2027, 7, 1), 12));
  }

  /** Missing parts are named one by one. */
  @Test
  @DisplayName("Fehlende Angaben → REQUIRED je Feld")
  void missing() {
    assertThat(errors(null, null))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("version", "REQUIRED"), tuple("periods", "REQUIRED"));
    assertThat(errors(-1L, List.of()))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("version", "OUT_OF_RANGE"), tuple("periods", "REQUIRED"));
    assertThat(errors(0L, Arrays.asList(null, new PeriodInput(null, null))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(
            tuple("periods[0]", "REQUIRED"),
            tuple("periods[1].validFrom", "REQUIRED"),
            tuple("periods[1].months", "REQUIRED"));
  }

  /** Months and dates outside their limits are refused. */
  @Test
  @DisplayName("0 und 13 Monate, falsche Datumsform und Tage außerhalb des Bereichs → Feldfehler")
  void values() {
    assertThat(
            errors(
                0L,
                List.of(
                    new PeriodInput(FIRST, 0),
                    new PeriodInput("2027-02-30", 13),
                    new PeriodInput("01.07.2027", 2),
                    new PeriodInput("2200-01-01", 2))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(
            tuple("periods[0].months", "OUT_OF_RANGE"),
            tuple("periods[1].validFrom", "INVALID_FORMAT"),
            tuple("periods[1].months", "OUT_OF_RANGE"),
            tuple("periods[2].validFrom", "INVALID_FORMAT"),
            tuple("periods[3].validFrom", "INVALID_DATE"));
  }

  /** The first entry covers all days, no day starts two entries, and their number is limited. */
  @Test
  @DisplayName("Erster Eintrag nicht ab 1900, Tag doppelt, mehr als 50 Einträge → abgewiesen")
  void sequence() {
    assertThat(
            errors(0L, List.of(new PeriodInput("2028-01-01", 5), new PeriodInput("2027-01-01", 2))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[1].validFrom", "FIRST_FROM"));
    assertThat(errors(0L, List.of(new PeriodInput(FIRST, 5), new PeriodInput(FIRST, 2))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods[1].validFrom", "OVERLAP"));
    assertThat(errors(0L, Collections.nCopies(51, new PeriodInput(FIRST, 2))))
        .extracting(FieldError::field, FieldError::code)
        .containsExactly(tuple("periods", "TOO_MANY"));
  }
}
