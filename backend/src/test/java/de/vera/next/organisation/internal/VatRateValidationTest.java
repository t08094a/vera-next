package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import de.vera.next.organisation.internal.VatRatesInput.KindInput;
import de.vera.next.organisation.internal.VatRatesInput.PeriodInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Allowlists of the VAT rates (008 FR-012, FR-013, research R9, plan T-O8). */
class VatRateValidationTest {

  private static final KindInput GENERAL =
      kind("19", "Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)", "Regelfall.", true);

  private static final KindInput REDUCED = kind("7", "Ermäßigter Steuersatz", null, false);

  /** gültige Sätze werden angenommen, Reihenfolge bleibt, leere Erläuterung wird null. */
  @Test
  @DisplayName("gültige Sätze werden angenommen, Reihenfolge bleibt, leere Erläuterung wird null")
  void acceptsValidRates() {
    List<VatRateKind> rates =
        VatRateValidation.forChange(
            new VatRatesInput(
                0L,
                List.of(
                    REDUCED,
                    GENERAL,
                    kind("5.5", "5,5 % – Forstwirtschaft: Sätze „neu“", "", false))));

    assertThat(rates)
        .extracting(kind -> kind.periods().getFirst().rate())
        .containsExactly("7", "19", "5.5");
    assertThat(rates.get(0).note()).isNull();
    assertThat(rates.get(2).note()).isNull();
    assertThat(rates.get(1).preselected()).isTrue();
  }

  /**
   * Sätze außerhalb des Formats oder Bereichs abgewiesen.
   *
   * @param rate the refused rate
   */
  @ParameterizedTest
  @ValueSource(strings = {"100", "-1", "19,0", "19.00", "019", "1e1", " 19", "abc", ".5"})
  @DisplayName("Sätze außerhalb des Formats abgewiesen")
  void refusesBadRates(String rate) {
    assertThat(codes(List.of(kind(rate, "Satz", null, true))))
        .containsExactly(new FieldError("kinds[0].periods[0].rate", "INVALID_FORMAT"));
  }

  /** 0 und 0.0 sind kein Satz. */
  @Test
  @DisplayName("0 und 0.0 sind kein Satz")
  void refusesZero() {
    assertThat(codes(List.of(kind("0.0", "Satz", null, true))))
        .containsExactly(new FieldError("kinds[0].periods[0].rate", "OUT_OF_RANGE"));
    assertThat(codes(List.of(kind("0.1", "Satz", null, true)))).isEmpty();
    assertThat(codes(List.of(kind("99.9", "Satz", null, true)))).isEmpty();
  }

  /** genau eine Satzart vorausgewählt, keine Bezeichnung doppelt, höchstens sechs. */
  @Test
  @DisplayName("genau eine Satzart vorausgewählt, keine Bezeichnung doppelt, höchstens sechs")
  void listRules() {
    assertThat(codes(List.of(REDUCED)))
        .containsExactly(new FieldError("kinds", "ONE_PRESELECTED_REQUIRED"));
    assertThat(codes(List.of(GENERAL, kind("7", "Satz", null, true))))
        .containsExactly(new FieldError("kinds", "ONE_PRESELECTED_REQUIRED"));
    assertThat(
            codes(
                List.of(
                    GENERAL, kind("7", "Allgemeiner Steuersatz (§ 12 Abs. 1 UStG)", null, false))))
        .containsExactly(new FieldError("kinds[1].label", "DUPLICATE"));
    List<KindInput> seven = new ArrayList<>();
    seven.add(GENERAL);
    for (int rate = 1; rate <= 6; rate++) {
      seven.add(kind(String.valueOf(rate), "Satz " + rate, null, false));
    }
    assertThat(codes(seven)).containsExactly(new FieldError("kinds", "TOO_MANY"));
    assertThat(codes(seven.subList(0, 6))).isEmpty();
    assertThat(codes(List.of())).containsExactly(new FieldError("kinds", "REQUIRED"));
  }

  /**
   * Markup, Steuer-, Format- und sonstige Zeichen abgewiesen.
   *
   * @param label the refused text
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "<script>alert(1)</script>",
        "Satz\u0000",
        "Satz\nzwei",
        "Satz",
        "Satz {x}",
        "Satz = 19"
      })
  @DisplayName("Markup, Steuer-, Format- und sonstige Zeichen abgewiesen")
  void refusesBadCharacters(String label) {
    assertThat(codes(List.of(kind("19", label, null, true))))
        .containsExactly(new FieldError("kinds[0].label", "INVALID_CHARACTERS"));
    assertThat(codes(List.of(kind("19", "Satz", label, true))))
        .containsExactly(new FieldError("kinds[0].note", "INVALID_CHARACTERS"));
  }

  /** Richtungssteuerzeichen abgewiesen (plan T-O8). */
  @Test
  @DisplayName("Richtungssteuerzeichen abgewiesen")
  void refusesDirectionality() {
    String label = "Satz" + new String(Character.toChars(0x202E)) + "abc";
    assertThat(codes(List.of(kind("19", label, null, true))))
        .containsExactly(new FieldError("kinds[0].label", "INVALID_CHARACTERS"));
  }

  /** Längen, Leerzeichen und fehlende Angaben. */
  @Test
  @DisplayName("Längen, Leerzeichen und fehlende Angaben")
  void lengthsAndMissing() {
    assertThat(codes(List.of(kind("19", "ab", null, true))))
        .containsExactly(new FieldError("kinds[0].label", "TOO_SHORT"));
    assertThat(codes(List.of(kind("19", "x".repeat(101), null, true))))
        .containsExactly(new FieldError("kinds[0].label", "TOO_LONG"));
    assertThat(codes(List.of(kind("19", "Satz", "y".repeat(301), true))))
        .containsExactly(new FieldError("kinds[0].note", "TOO_LONG"));
    assertThat(codes(List.of(kind("19", " Satz", null, true))))
        .containsExactly(new FieldError("kinds[0].label", "INVALID_SPACES"));
    assertThat(codes(List.of(kind(null, null, null, null))))
        .containsExactly(
            new FieldError("kinds[0].label", "REQUIRED"),
            new FieldError("kinds[0].preselected", "REQUIRED"),
            new FieldError("kinds[0].periods[0].rate", "REQUIRED"));
    List<KindInput> withNull = new ArrayList<>();
    withNull.add(null);
    assertThat(codes(withNull)).containsExactly(new FieldError("kinds[0]", "REQUIRED"));
  }

  /** Version fehlt oder negativ. */
  @Test
  @DisplayName("Version fehlt oder negativ")
  void version() {
    assertThatThrownBy(() -> VatRateValidation.forChange(new VatRatesInput(null, List.of(GENERAL))))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e -> assertThat(e.errors()).containsExactly(new FieldError("version", "REQUIRED")));
    assertThatThrownBy(() -> VatRateValidation.forChange(new VatRatesInput(-1L, List.of(GENERAL))))
        .isInstanceOfSatisfying(
            ValidationFailedException.class,
            e -> assertThat(e.errors()).containsExactly(new FieldError("version", "OUT_OF_RANGE")));
  }

  /** Zeiträume: Beginn nötig, Ende offen oder nicht davor, gültige Tage im Bereich. */
  @Test
  @DisplayName("Zeiträume: Beginn nötig, Ende offen oder nicht davor, gültige Tage im Bereich")
  void periods() {
    assertThat(codes(periods(new PeriodInput("19", null, null))))
        .containsExactly(new FieldError("kinds[0].periods[0].validFrom", "REQUIRED"));
    assertThat(codes(periods(new PeriodInput("19", "2021-02-30", null))))
        .containsExactly(new FieldError("kinds[0].periods[0].validFrom", "INVALID_FORMAT"));
    assertThat(codes(periods(new PeriodInput("19", "01.01.2021", null))))
        .containsExactly(new FieldError("kinds[0].periods[0].validFrom", "INVALID_FORMAT"));
    assertThat(codes(periods(new PeriodInput("19", "1967-12-31", "2200-01-01"))))
        .containsExactly(
            new FieldError("kinds[0].periods[0].validFrom", "OUT_OF_RANGE"),
            new FieldError("kinds[0].periods[0].validUntil", "OUT_OF_RANGE"));
    assertThat(codes(periods(new PeriodInput("19", "2021-01-02", "2021-01-01"))))
        .containsExactly(new FieldError("kinds[0].periods[0].validUntil", "BEFORE_VALID_FROM"));
    assertThat(codes(periods(new PeriodInput("19", "2021-01-01", "2021-01-01")))).isEmpty();
    assertThat(codes(List.of(new KindInput("Satz", null, true, List.of()))))
        .containsExactly(new FieldError("kinds[0].periods", "REQUIRED"));
    List<PeriodInput> many = new ArrayList<>();
    for (int year = 2000; year <= 2020; year++) {
      many.add(new PeriodInput("19", year + "-01-01", year + "-12-31"));
    }
    assertThat(codes(List.of(new KindInput("Satz", null, true, many))))
        .containsExactly(new FieldError("kinds[0].periods", "TOO_MANY"));
  }

  /** Zeiträume einer Satzart dürfen sich nicht überschneiden; offenes Ende gilt für immer. */
  @Test
  @DisplayName(
      "Zeiträume einer Satzart dürfen sich nicht überschneiden; offenes Ende gilt für immer")
  void overlaps() {
    assertThat(
            codes(
                periods(
                    new PeriodInput("19", "2021-01-01", null),
                    new PeriodInput("16", "2020-07-01", "2020-12-31"),
                    new PeriodInput("19", "2007-01-01", "2020-06-30"))))
        .isEmpty();
    assertThat(
            codes(
                periods(
                    new PeriodInput("19", "2007-01-01", "2020-07-01"),
                    new PeriodInput("16", "2020-07-01", "2020-12-31"))))
        .containsExactly(new FieldError("kinds[0].periods[1].validFrom", "OVERLAP"));
    assertThat(
            codes(
                periods(
                    new PeriodInput("19", "2030-01-01", null),
                    new PeriodInput("19", "2007-01-01", null))))
        .containsExactly(new FieldError("kinds[0].periods[0].validFrom", "OVERLAP"));
    // different kinds may apply at the same time
    assertThat(codes(List.of(GENERAL, REDUCED))).isEmpty();
  }

  /** Gespeichert werden die Zeiträume nach Beginn geordnet. */
  @Test
  @DisplayName("Gespeichert werden die Zeiträume nach Beginn geordnet")
  void ordersPeriods() {
    VatRateKind kind =
        VatRateValidation.forChange(
                new VatRatesInput(
                    0L,
                    periods(
                        new PeriodInput("19", "2021-01-01", null),
                        new PeriodInput("16", "2020-07-01", "2020-12-31"))))
            .getFirst();

    assertThat(kind.periods())
        .containsExactly(
            new VatRatePeriod("16", LocalDate.of(2020, 7, 1), LocalDate.of(2020, 12, 31)),
            new VatRatePeriod("19", LocalDate.of(2021, 1, 1), null));
  }

  /** Heute gültige Sätze: je Satzart der Zeitraum des Tages; Vorauswahl rückt nach. */
  @Test
  @DisplayName("Heute gültige Sätze: je Satzart der Zeitraum des Tages; Vorauswahl rückt nach")
  void ratesOn() {
    List<VatRateKind> defaults = VatRateKind.LEGAL_DEFAULTS;

    assertThat(VatRateKind.ratesOn(defaults, LocalDate.of(2020, 12, 31)))
        .extracting(VatRate::rate, VatRate::preselected)
        .containsExactly(tuple("16", true), tuple("5", false));
    assertThat(VatRateKind.ratesOn(defaults, LocalDate.of(2021, 1, 1)))
        .extracting(VatRate::rate)
        .containsExactly("19", "7");
    assertThat(VatRateKind.ratesOn(defaults, LocalDate.of(1990, 1, 1)))
        .extracting(VatRate::rate, VatRate::preselected)
        .containsExactly(tuple("7", true));
    assertThat(VatRateKind.ratesOn(defaults, LocalDate.of(1980, 1, 1))).isEmpty();
  }

  /** Die Zusammenfassung für den Verlauf nennt Satzarten, Vorauswahl, Zeiträume und Texte. */
  @Test
  @DisplayName("Die Zusammenfassung für den Verlauf nennt Satzarten, Vorauswahl, Zeiträume, Texte")
  void summary() {
    assertThat(
            VatRateKind.summary(
                List.of(
                    new VatRateKind(
                        "allgemein",
                        "Regelfall",
                        true,
                        List.of(
                            new VatRatePeriod(
                                "16", LocalDate.of(2020, 7, 1), LocalDate.of(2020, 12, 31)),
                            new VatRatePeriod("19", LocalDate.of(2021, 1, 1), null))),
                    new VatRateKind(
                        "Forst",
                        null,
                        false,
                        List.of(new VatRatePeriod("5.5", LocalDate.of(2021, 1, 1), null))))))
        .isEqualTo(
            "allgemein (vorausgewählt): 16 % 01.07.2020–31.12.2020, 19 % ab 01.01.2021 – Regelfall; "
                + "Forst: 5,5 % ab 01.01.2021");
  }

  /**
   * One preselected kind with the given periods.
   *
   * @param periods the periods
   * @return the kinds
   */
  private static List<KindInput> periods(PeriodInput... periods) {
    return List.of(new KindInput("Satz", null, true, List.of(periods)));
  }

  /**
   * A kind with one open period from 2000-01-01.
   *
   * @param rate the rate
   * @param label the label
   * @param note the note
   * @param preselected whether preselected
   * @return the kind
   */
  private static KindInput kind(
      @Nullable String rate,
      @Nullable String label,
      @Nullable String note,
      @Nullable Boolean preselected) {
    return new KindInput(
        label, note, preselected, List.of(new PeriodInput(rate, "2000-01-01", null)));
  }

  /**
   * Checks rates and returns the field errors.
   *
   * @param rates the kinds
   * @return the errors, empty if valid
   */
  private static List<FieldError> codes(List<KindInput> rates) {
    try {
      VatRateValidation.forChange(new VatRatesInput(0L, rates));
      return List.of();
    } catch (ValidationFailedException e) {
      return e.errors();
    }
  }
}
