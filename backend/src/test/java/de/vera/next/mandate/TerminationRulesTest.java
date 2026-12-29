package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.internal.AcquirerTerminations.Period;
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
 * mandates.termination; FR-027, FR-063, FR-065, FR-069; SC-016; 042 FR-011, SC-004).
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
    return decide(kind, receivedOn, endsOn, null);
  }

  /**
   * Decides a termination now with a period for the acquirer.
   *
   * @param kind the kind
   * @param receivedOn the receipt
   * @param endsOn the end for an exclusion
   * @param period the period, or null without transfer of the farm
   * @return the decision
   */
  private static Decision decide(
      Kind kind, @Nullable String receivedOn, @Nullable String endsOn, @Nullable Period period) {
    return TerminationRules.decide(
        kind,
        receivedOn == null ? null : LocalDate.parse(receivedOn),
        endsOn == null ? null : LocalDate.parse(endsOn),
        NOW,
        period);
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

  /**
   * The acquirer terminates within the period, both limits included; the contract ends at once or
   * with the year of the receipt, also after 1 October (042 FR-011).
   *
   * @param receivedOn the receipt
   */
  @ParameterizedTest
  @CsvSource({"2026-10-20", "2026-11-05", "2026-11-20"})
  @DisplayName("Erwerber innerhalb der Frist: Ende am Tag des Eingangs oder am 31.12. des Jahres")
  void acquirer(String receivedOn) {
    Period period = new Period(LocalDate.of(2026, 10, 20), LocalDate.of(2026, 11, 20), 2);

    assertThat(decide(Kind.ACQUIRER_IMMEDIATE, receivedOn, null, period).termination())
        .isEqualTo(
            new Termination(
                Kind.ACQUIRER_IMMEDIATE,
                LocalDate.parse(receivedOn),
                LocalDate.parse(receivedOn),
                null,
                2,
                null));
    Decision atYearEnd = decide(Kind.ACQUIRER_YEAR_END, receivedOn, null, period);
    assertThat(atYearEnd.termination().endsOn()).isEqualTo(LocalDate.of(2026, 12, 31));
    assertThat(atYearEnd.archivesImmediately()).isFalse();
  }

  /**
   * One day outside the period is refused at the receipt (042 SC-004).
   *
   * @param receivedOn the receipt
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource({
    "2026-10-19, BEFORE_TRANSFER",
    "2026-11-21, PERIOD_EXPIRED",
    "2026-11-30, DATE_RANGE",
    ", REQUIRED"
  })
  @DisplayName("Erwerber: vor dem Übergang, nach der Frist, in der Zukunft oder ohne Eingang")
  void acquirerOutsidePeriod(@Nullable String receivedOn, String code) {
    Period period = new Period(LocalDate.of(2026, 10, 20), LocalDate.of(2026, 11, 20), 2);
    for (Kind kind : List.of(Kind.ACQUIRER_IMMEDIATE, Kind.ACQUIRER_YEAR_END)) {
      assertThatThrownBy(() -> decide(kind, receivedOn, null, period))
          .isInstanceOfSatisfying(
              ValidationFailedException.class,
              failure ->
                  assertThat(failure.errors()).containsExactly(new FieldError("receivedOn", code)));
    }
  }

  /** Without transfer of the farm there is no termination by the acquirer (042 FR-011). */
  @Test
  @DisplayName("Erwerber ohne Hofübergabe → NO_FARM_TRANSFER")
  void acquirerWithoutTransfer() {
    assertThat(errors(Kind.ACQUIRER_IMMEDIATE, "2026-11-20", null))
        .containsExactly(new FieldError("kind", "NO_FARM_TRANSFER"));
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
        TerminationRules.decide(
            Kind.ORDINARY, LocalDate.of(2026, 12, 31), null, lateOnNewYearsEve, null);
    Decision nextYear =
        TerminationRules.decide(
            Kind.ORDINARY, LocalDate.of(2026, 3, 1), null, justAfterMidnight, null);

    assertThat(lastDay.termination().endsOn()).isEqualTo(LocalDate.of(2027, 12, 31));
    assertThat(lastDay.archivesImmediately()).isFalse();
    assertThat(nextYear.archivesImmediately()).isTrue();
    assertThatThrownBy(() ->
            TerminationRules.decide(
                Kind.ORDINARY, LocalDate.of(2027, 1, 1), null, lateOnNewYearsEve, null))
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
