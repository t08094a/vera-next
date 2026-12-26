package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.Termination;
import de.vera.next.mandate.internal.Termination.Kind;
import de.vera.next.mandate.internal.TerminationRules;
import de.vera.next.mandate.internal.TerminationRules.Decision;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests of the deadlines of terminations and exclusions (tasks.md T083; data-model.md:
 * mandates.termination; FR-027, FR-063, FR-065, FR-069; SC-016).
 *
 * <p>Today is 2026-11-29 in Berlin unless a test sets another time.
 */
class TerminationRulesTest {

  /** Time zone of all calendar rules. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** 2026-11-29, 10:00 in Berlin. */
  private static final Instant NOW = at(2026, 11, 29, 10, 0);

  /**
   * A time in Berlin.
   *
   * @param year the year
   * @param month the month
   * @param day the day
   * @param hour the hour
   * @param minute the minute
   * @return the instant
   */
  private static Instant at(int year, int month, int day, int hour, int minute) {
    return LocalDateTime.of(year, month, day, hour, minute).atZone(BERLIN).toInstant();
  }

  /**
   * Decides a termination now.
   *
   * @param kind the kind
   * @param receivedOn the receipt
   * @param endsOn the end for an exclusion
   * @return the decision
   */
  private static Decision decide(Kind kind, @Nullable String receivedOn, @Nullable String endsOn) {
    return TerminationRules.decide(
        kind,
        receivedOn == null ? null : LocalDate.parse(receivedOn),
        endsOn == null ? null : LocalDate.parse(endsOn),
        NOW);
  }

  /**
   * Field errors of a rejected decision.
   *
   * @param kind the kind
   * @param receivedOn the receipt
   * @param endsOn the end for an exclusion
   * @return the errors
   */
  private static List<FieldError> errors(
      Kind kind, @Nullable String receivedOn, @Nullable String endsOn) {
    try {
      decide(kind, receivedOn, endsOn);
    } catch (ValidationFailedException failure) {
      return failure.errors();
    }
    throw new AssertionError("expected field errors");
  }

  /**
   * Ordinary terminations end with the year of receipt until 30 September, otherwise a year later.
   *
   * @param receivedOn the receipt
   * @param endsOn the expected end
   */
  @ParameterizedTest
  @CsvSource({
    "2026-09-30, 2026-12-31",
    "2026-10-01, 2027-12-31",
    "2026-01-01, 2026-12-31",
    "2026-11-29, 2027-12-31",
    "2025-01-01, 2025-12-31",
    "2025-10-01, 2026-12-31",
  })
  @DisplayName("reguläre Kündigung: bis 30.09. Jahresende, ab 01.10. Ende des Folgejahres")
  void ordinary(String receivedOn, String endsOn) {
    Decision decision = decide(Kind.ORDINARY, receivedOn, null);

    assertThat(decision.termination())
        .isEqualTo(
            new Termination(Kind.ORDINARY, LocalDate.parse(endsOn), LocalDate.parse(receivedOn)));
  }

  /** A termination for death is possible from 1 October only and ends with the year of receipt. */
  @Test
  @DisplayName("Todesfall nur ab 01.10., Ende am 31.12. desselben Jahres")
  void death() {
    assertThat(decide(Kind.DEATH, "2026-11-15", null).termination().endsOn())
        .isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(decide(Kind.DEATH, "2026-10-01", null).termination().endsOn())
        .isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(errors(Kind.DEATH, "2026-09-30", null))
        .containsExactly(new FieldError("kind", "DEATH_ONLY_FROM_OCTOBER"));
  }

  /**
   * The receipt is not in the future and not before 1 January of the previous year.
   *
   * @param receivedOn the receivedOn of the case
   */
  @ParameterizedTest
  @CsvSource({"2026-11-30", "2024-12-31", "2027-01-01"})
  @DisplayName("Eingang nicht in der Zukunft und nicht vor dem 1.1. des Vorjahres")
  void receiptRange(String receivedOn) {
    assertThat(errors(Kind.ORDINARY, receivedOn, null))
        .containsExactly(new FieldError("receivedOn", "DATE_RANGE"));
  }

  /**
   * The receipt is required for terminations and not allowed for exclusions; the end vice versa.
   */
  @Test
  @DisplayName("Pflicht- und unzulässige Angaben je Art")
  void requiredFields() {
    assertThat(errors(Kind.ORDINARY, null, null))
        .containsExactly(new FieldError("receivedOn", "REQUIRED"));
    assertThat(errors(Kind.ORDINARY, "2026-03-01", "2026-12-31"))
        .containsExactly(new FieldError("endsOn", "NOT_ALLOWED"));
    assertThat(errors(Kind.NON_PAYMENT, null, null))
        .containsExactly(new FieldError("endsOn", "REQUIRED"));
    assertThat(errors(Kind.NON_PAYMENT, "2026-03-01", "2026-05-15"))
        .containsExactly(new FieldError("receivedOn", "NOT_ALLOWED"));
  }

  /** An exclusion ends on the day of the notice, which is not in the future (FR-069). */
  @Test
  @DisplayName("Ausschluss: Tag laut Bescheid, sofort archiviert")
  void exclusion() {
    Decision decision = decide(Kind.NON_PAYMENT, null, "2026-05-15");

    assertThat(decision.termination())
        .isEqualTo(new Termination(Kind.NON_PAYMENT, LocalDate.of(2026, 5, 15), null));
    assertThat(decision.archivesImmediately()).isTrue();
  }

  /**
   * The day of an exclusion is not in the future and not before 1 January of the previous year.
   *
   * @param endsOn the endsOn of the case
   */
  @ParameterizedTest
  @CsvSource({"2026-11-30", "2024-12-31"})
  @DisplayName("Ausschluss: Tag nicht in der Zukunft und nicht vor dem 1.1. des Vorjahres")
  void exclusionRange(String endsOn) {
    assertThat(errors(Kind.NON_PAYMENT, null, endsOn))
        .containsExactly(new FieldError("endsOn", "DATE_RANGE"));
    assertThat(decide(Kind.NON_PAYMENT, null, "2025-01-01").termination().endsOn())
        .isEqualTo(LocalDate.of(2025, 1, 1));
  }

  /**
   * A termination ending in an earlier year archives at once; otherwise at the turn of the year.
   */
  @Test
  @DisplayName("Vertragsende in früherem Jahr → sofort archiviert, sonst nicht")
  void immediateArchiving() {
    assertThat(decide(Kind.ORDINARY, "2025-03-01", null).archivesImmediately()).isTrue();
    assertThat(decide(Kind.ORDINARY, "2026-03-01", null).archivesImmediately()).isFalse();
  }

  /** Calendar days follow Europe/Berlin, also at the turn of the year (SC-016). */
  @Test
  @DisplayName("Europe/Berlin: 31.12., 23:30 Uhr ist noch das alte Jahr")
  void berlinCalendar() {
    Instant lateOnNewYearsEve = at(2026, 12, 31, 23, 30);
    Instant justAfterMidnight = at(2027, 1, 1, 0, 10);

    Decision lastDay =
        TerminationRules.decide(Kind.ORDINARY, LocalDate.of(2026, 12, 31), null, lateOnNewYearsEve);
    Decision nextYear =
        TerminationRules.decide(Kind.ORDINARY, LocalDate.of(2026, 3, 1), null, justAfterMidnight);

    assertThat(lastDay.termination().endsOn()).isEqualTo(LocalDate.of(2027, 12, 31));
    assertThat(lastDay.archivesImmediately()).isFalse();
    assertThat(nextYear.archivesImmediately()).isTrue();
    assertThatThrownBy(() ->
            TerminationRules.decide(
                Kind.ORDINARY, LocalDate.of(2027, 1, 1), null, lateOnNewYearsEve))
        .isInstanceOf(ValidationFailedException.class);
  }

  /**
   * Checks the receipt of a revocation of a termination received on 2026-03-10.
   *
   * @param receivedOn the receipt, or null
   * @param now the current time
   * @return the code of the field error, or "OK"
   */
  private static String revocation(@Nullable String receivedOn, Instant now) {
    Termination revoked = decide(Kind.ORDINARY, "2026-03-10", null).termination();
    try {
      LocalDate date = receivedOn == null ? null : LocalDate.parse(receivedOn);
      assertThat(TerminationRules.revocation(revoked, date, now)).isEqualTo(date);
      return "OK";
    } catch (ValidationFailedException rejected) {
      assertThat(rejected.errors()).singleElement().returns("receivedOn", FieldError::field);
      return rejected.errors().getFirst().code();
    }
  }

  /** The receipt of a revocation lies between termination and today (030 FR-001, FR-002). */
  @Test
  @DisplayName("Rücknahme: Termin fehlt, vor der Kündigung, am selben Tag, heute, morgen")
  void revocationReceipt() {
    assertThat(revocation(null, NOW)).isEqualTo("REQUIRED");
    assertThat(revocation("2026-03-09", NOW)).isEqualTo("BEFORE_TERMINATION");
    assertThat(revocation("2026-03-10", NOW)).isEqualTo("OK");
    assertThat(revocation("2026-11-29", NOW)).isEqualTo("OK");
    assertThat(revocation("2026-11-30", NOW)).isEqualTo("DATE_RANGE");
  }

  /** Today follows Europe/Berlin and not UTC (030 FR-002). */
  @Test
  @DisplayName("Rücknahme: Tageswechsel nach Europe/Berlin, nicht nach UTC")
  void revocationInBerlin() {
    Instant shortlyAfterMidnight = at(2026, 11, 30, 0, 10);

    assertThat(LocalDate.ofInstant(shortlyAfterMidnight, java.time.ZoneOffset.UTC))
        .isEqualTo(LocalDate.of(2026, 11, 29));
    assertThat(revocation("2026-11-30", shortlyAfterMidnight)).isEqualTo("OK");
    assertThat(revocation("2026-12-01", shortlyAfterMidnight)).isEqualTo("DATE_RANGE");
  }
}
