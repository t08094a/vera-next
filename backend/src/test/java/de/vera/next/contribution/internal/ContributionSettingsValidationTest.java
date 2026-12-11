package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.contribution.internal.ContributionSettingsInput.CreditorInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.FormatInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.RateInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks of the contribution settings, one code per field (009 FR-002 to FR-005, FR-011). */
class ContributionSettingsValidationTest {

  /** Formats as shipped. */
  private static final List<@Nullable FormatInput> FORMATS =
      List.of(
          new FormatInput("pain.008.001.02", "2014-02-01", "2026-11-14"),
          new FormatInput("pain.008.001.08", "2023-11-17", null));

  /** A valid creditor. */
  private static final CreditorInput CREDITOR =
      new CreditorInput(
          "DE98ZZZ09999999999", "Brandversicherung Musterdorf", "DE02120300000000202051", null);

  /**
   * Settings with the given rates and start of the fiscal year.
   *
   * @param start the start of the fiscal year
   * @param rates the premium rates
   * @return the input
   */
  private static ContributionSettingsInput input(String start, List<@Nullable RateInput> rates) {
    return new ContributionSettingsInput(
        0L, CREDITOR, start, "Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}", rates, FORMATS);
  }

  /**
   * The field errors of a refused input.
   *
   * @param input the input
   * @return the errors
   */
  private static List<FieldError> errors(ContributionSettingsInput input) {
    ValidationFailedException refused =
        catchThrowableOfType(
            ValidationFailedException.class, () -> ContributionSettingsValidation.forChange(input));
    assertThat(refused).isNotNull();
    return refused.errors();
  }

  /** gültige Einstellungen werden übernommen, Komma nicht nötig, offenes Ende erlaubt. */
  @Test
  @DisplayName("gültige Einstellungen werden übernommen")
  void accepts() {
    ContributionSettings settings =
        ContributionSettingsValidation.forChange(
            input(
                "04-01",
                List.of(
                    new RateInput("0.6", "2026-01-01", "2026-12-31", "Beschluss"),
                    new RateInput("0.65", "2027-01-01", null, null))));

    assertThat(settings.fiscalYearStart()).isEqualTo(MonthDay.of(4, 1));
    assertThat(settings.premiumRates()).hasSize(2);
    assertThat(new BigDecimal(settings.premiumRates().getLast().perMille()))
        .isEqualByComparingTo("0.65");
    assertThat(settings.premiumRates().getFirst().period().validUntil())
        .isEqualTo(LocalDate.of(2026, 12, 31));
  }

  /** überschneidende Prämiensätze werden beim späteren abgewiesen. */
  @Test
  @DisplayName("überschneidende Prämiensätze werden abgewiesen")
  void overlap() {
    assertThat(
            errors(
                input(
                    "01-01",
                    List.of(
                        new RateInput("0.6", "2026-01-01", null, null),
                        new RateInput("0.7", "2027-01-01", null, null)))))
        .contains(new FieldError("premiumRates[1].validFrom", "OVERLAP"));
  }

  /** falscher Satz, Ende vor Beginn, 29. Februar und ungültige Gläubiger-ID je mit Code. */
  @Test
  @DisplayName("ungültige Angaben werden je Feld mit Code abgewiesen")
  void codes() {
    ContributionSettingsInput wrong =
        new ContributionSettingsInput(
            0L,
            new CreditorInput("DE97ZZZ09999999999", "Verein", "DE02120300000000202051", "XYZ"),
            "02-29",
            "Beitrag {Wirtschaftsjahr}",
            List.of(
                new RateInput("0,6", "2026-01-01", null, null),
                new RateInput("0", "2027-01-01", "2026-12-31", null)),
            FORMATS);

    assertThat(errors(wrong))
        .contains(
            new FieldError("creditor.id", "INVALID"),
            new FieldError("creditor.bic", "INVALID"),
            new FieldError("fiscalYearStart", "INVALID"),
            new FieldError("premiumRates[0].perMille", "INVALID"),
            new FieldError("premiumRates[1].perMille", "OUT_OF_RANGE"),
            new FieldError("premiumRates[1].validUntil", "BEFORE_START"));
  }

  /** ein Verwendungszweck mit Umlaut ist im SEPA-Zeichensatz nicht erlaubt. */
  @Test
  @DisplayName("Verwendungszweck außerhalb des SEPA-Zeichensatzes wird abgewiesen")
  void remittance() {
    ContributionSettingsInput umlaut =
        new ContributionSettingsInput(
            0L,
            CREDITOR,
            "01-01",
            "Beitrag für {Wirtschaftsjahr}",
            List.of(new RateInput("0.6", "2026-01-01", null, null)),
            FORMATS);

    assertThat(errors(umlaut)).contains(new FieldError("remittance", "INVALID_CHARACTERS"));
  }
}
