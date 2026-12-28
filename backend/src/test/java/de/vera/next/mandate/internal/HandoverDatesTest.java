package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The one rule for the handover at the closing and at a correction (033 FR-007, 039 FR-002). */
class HandoverDatesTest {

  /** The day version 1 was closed in these tests. */
  private static final LocalDate CLOSING_DAY = LocalDate.of(2026, 11, 29);

  /** 20 days until the end of November 2026, from December on 5 days. */
  private final HandoverDates dates =
      new HandoverDates(day -> day.isBefore(LocalDate.of(2026, 12, 1)) ? 20 : 5);

  /** The range follows the setting valid on the closing day. */
  @Test
  @DisplayName("Zeitraum mit der Höchstzahl, die am Tag des Abschlusses gilt")
  void range() {
    assertThat(dates.range(CLOSING_DAY))
        .isEqualTo(new HandoverDates.Range(LocalDate.of(2026, 11, 9), CLOSING_DAY));
    assertThat(dates.range(LocalDate.of(2026, 12, 6)))
        .isEqualTo(new HandoverDates.Range(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 6)));
  }

  /**
   * Both limits are included.
   *
   * @param text the entered date
   */
  @ParameterizedTest
  @ValueSource(strings = {"2026-11-09", "2026-11-20", "2026-11-29"})
  @DisplayName("Grenztage eingeschlossen")
  void allowed(String text) {
    List<FieldError> errors = new ArrayList<>();

    assertThat(dates.check(text, CLOSING_DAY, errors)).isEqualTo(LocalDate.parse(text));
    assertThat(errors).isEmpty();
  }

  /**
   * Every refused date is reported at its field.
   *
   * @param text the entered date
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource(
      nullValues = "null",
      value = {
        "null,REQUIRED",
        "' ',REQUIRED",
        "2026-11-31,FORMAT",
        "29.11.2026,FORMAT",
        "2026-11-08,DATE_RANGE",
        "2026-11-30,DATE_RANGE"
      })
  @DisplayName("fehlend, kein Datum oder außerhalb → Meldung am Feld")
  void refused(String text, String code) {
    List<FieldError> errors = new ArrayList<>();

    assertThat(dates.check(text, CLOSING_DAY, errors)).isNull();
    assertThat(errors).containsExactly(new FieldError("documentsHandedOverOn", code));
  }
}
