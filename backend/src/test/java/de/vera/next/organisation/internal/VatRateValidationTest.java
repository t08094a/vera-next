package de.vera.next.organisation.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.organisation.internal.VatRatesInput.RateInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Allowlists of the VAT rates (008 FR-012, FR-013, research R9, plan T-O8). */
class VatRateValidationTest {

  private static final RateInput GENERAL =
      new RateInput("19", "19 % – allgemeiner Steuersatz (§ 12 Abs. 1 UStG)", "Regelfall.", true);

  private static final RateInput REDUCED =
      new RateInput("7", "7 % – ermäßigter Steuersatz", null, false);

  /** gültige Sätze werden angenommen, Reihenfolge bleibt, leere Erläuterung wird null. */
  @Test
  @DisplayName("gültige Sätze werden angenommen, Reihenfolge bleibt, leere Erläuterung wird null")
  void acceptsValidRates() {
    List<VatRate> rates =
        VatRateValidation.forChange(
            new VatRatesInput(
                0L,
                List.of(
                    REDUCED,
                    GENERAL,
                    new RateInput("5.5", "5,5 % – Forstwirtschaft: Sätze „neu“", "", false))));

    assertThat(rates).extracting(VatRate::rate).containsExactly("7", "19", "5.5");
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
    assertThat(codes(List.of(new RateInput(rate, "Satz", null, true))))
        .containsExactly(new FieldError("rates[0].rate", "INVALID_FORMAT"));
  }

  /** 0 und 0.0 sind kein Satz. */
  @Test
  @DisplayName("0 und 0.0 sind kein Satz")
  void refusesZero() {
    assertThat(codes(List.of(new RateInput("0.0", "Satz", null, true))))
        .containsExactly(new FieldError("rates[0].rate", "OUT_OF_RANGE"));
    assertThat(codes(List.of(new RateInput("0.1", "Satz", null, true)))).isEmpty();
    assertThat(codes(List.of(new RateInput("99.9", "Satz", null, true)))).isEmpty();
  }

  /** genau ein Satz vorausgewählt, kein Satz doppelt, höchstens sechs. */
  @Test
  @DisplayName("genau ein Satz vorausgewählt, kein Satz doppelt, höchstens sechs")
  void listRules() {
    assertThat(codes(List.of(REDUCED)))
        .containsExactly(new FieldError("rates", "ONE_PRESELECTED_REQUIRED"));
    assertThat(codes(List.of(GENERAL, new RateInput("7", "Satz", null, true))))
        .containsExactly(new FieldError("rates", "ONE_PRESELECTED_REQUIRED"));
    assertThat(codes(List.of(GENERAL, new RateInput("19.0", "Doppelt", null, false))))
        .containsExactly(new FieldError("rates[1].rate", "DUPLICATE"));
    List<RateInput> seven = new ArrayList<>();
    seven.add(GENERAL);
    for (int rate = 1; rate <= 6; rate++) {
      seven.add(new RateInput(String.valueOf(rate), "Satz " + rate, null, false));
    }
    assertThat(codes(seven)).containsExactly(new FieldError("rates", "TOO_MANY"));
    assertThat(codes(seven.subList(0, 6))).isEmpty();
    assertThat(codes(List.of())).containsExactly(new FieldError("rates", "REQUIRED"));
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
    assertThat(codes(List.of(new RateInput("19", label, null, true))))
        .containsExactly(new FieldError("rates[0].label", "INVALID_CHARACTERS"));
    assertThat(codes(List.of(new RateInput("19", "Satz", label, true))))
        .containsExactly(new FieldError("rates[0].note", "INVALID_CHARACTERS"));
  }

  /** Richtungssteuerzeichen abgewiesen (plan T-O8). */
  @Test
  @DisplayName("Richtungssteuerzeichen abgewiesen")
  void refusesDirectionality() {
    String label = "Satz" + new String(Character.toChars(0x202E)) + "abc";
    assertThat(codes(List.of(new RateInput("19", label, null, true))))
        .containsExactly(new FieldError("rates[0].label", "INVALID_CHARACTERS"));
  }

  /** Längen, Leerzeichen und fehlende Angaben. */
  @Test
  @DisplayName("Längen, Leerzeichen und fehlende Angaben")
  void lengthsAndMissing() {
    assertThat(codes(List.of(new RateInput("19", "ab", null, true))))
        .containsExactly(new FieldError("rates[0].label", "TOO_SHORT"));
    assertThat(codes(List.of(new RateInput("19", "x".repeat(101), null, true))))
        .containsExactly(new FieldError("rates[0].label", "TOO_LONG"));
    assertThat(codes(List.of(new RateInput("19", "Satz", "y".repeat(301), true))))
        .containsExactly(new FieldError("rates[0].note", "TOO_LONG"));
    assertThat(codes(List.of(new RateInput("19", " Satz", null, true))))
        .containsExactly(new FieldError("rates[0].label", "INVALID_SPACES"));
    assertThat(codes(List.of(new RateInput(null, null, null, null))))
        .containsExactly(
            new FieldError("rates[0].rate", "REQUIRED"),
            new FieldError("rates[0].label", "REQUIRED"),
            new FieldError("rates[0].preselected", "REQUIRED"));
    List<RateInput> withNull = new ArrayList<>();
    withNull.add(null);
    assertThat(codes(withNull)).containsExactly(new FieldError("rates[0]", "REQUIRED"));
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

  /** Die Zusammenfassung für den Verlauf nennt Sätze, Vorauswahl und Texte. */
  @Test
  @DisplayName("Die Zusammenfassung für den Verlauf nennt Sätze, Vorauswahl und Texte")
  void summary() {
    assertThat(
            VatRate.summary(
                List.of(
                    new VatRate("19", "allgemein", "Regelfall", true),
                    new VatRate("5.5", "Forst", null, false))))
        .isEqualTo("19 % (vorausgewählt): allgemein – Regelfall; 5,5 %: Forst");
  }

  /**
   * Checks rates and returns the field errors.
   *
   * @param rates the rates
   * @return the errors, empty if valid
   */
  private static List<FieldError> codes(List<RateInput> rates) {
    try {
      VatRateValidation.forChange(new VatRatesInput(0L, rates));
      return List.of();
    } catch (ValidationFailedException e) {
      return e.errors();
    }
  }
}
