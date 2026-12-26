package de.vera.next.contribution.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import de.vera.next.contribution.internal.ContributionSettingsInput.CreditorInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.CutoffInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.FormatInput;
import de.vera.next.contribution.internal.ContributionSettingsInput.RateInput;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Checks of the contribution settings, one code per field (009 FR-002 to FR-005, FR-011; 027
 * FR-006).
 */
class ContributionSettingsValidationTest {

  /** Formats as shipped. */
  private static final List<@Nullable FormatInput> FORMATS =
      List.of(
          new FormatInput("pain.008.001.02", "2014-02-01", "2026-11-14"),
          new FormatInput("pain.008.001.08", "2023-11-17", null));

  /** Cutoff as shipped. */
  private static final List<@Nullable CutoffInput> CUTOFFS =
      List.of(new CutoffInput(2, null, "2000-01-01", null, null));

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
        0L,
        CREDITOR,
        start,
        "Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}",
        rates,
        FORMATS,
        CUTOFFS,
        null);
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
            FORMATS,
            CUTOFFS,
            null);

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
            FORMATS,
            CUTOFFS,
            null);

    assertThat(errors(umlaut)).contains(new FieldError("remittance", "INVALID_CHARACTERS"));
  }

  /**
   * Valid settings with the given cutoffs.
   *
   * @param cutoffs the cutoffs, or {@code null} for a missing list
   * @return the input
   */
  private static ContributionSettingsInput withCutoffs(
      @Nullable List<@Nullable CutoffInput> cutoffs) {
    return new ContributionSettingsInput(
        0L, CREDITOR, "01-01", "Beitrag", List.of(), FORMATS, cutoffs, null);
  }

  /**
   * The errors of a single cutoff, without the prefix of the entry.
   *
   * @param cutoff the cutoff
   * @return for example {@code day INVALID}
   */
  private static List<String> cutoffErrors(CutoffInput cutoff) {
    return errors(withCutoffs(List.of(cutoff))).stream()
        .map(error -> {
          assertThat(error.field()).startsWith("reductionCutoffs[0].");
          return error.field().substring("reductionCutoffs[0].".length()) + " " + error.code();
        })
        .toList();
  }

  /**
   * One cutoff per year, starting in 2000.
   *
   * @param count the number
   * @return the cutoffs, not overlapping
   */
  private static List<@Nullable CutoffInput> yearly(int count) {
    List<@Nullable CutoffInput> cutoffs = new ArrayList<>();
    for (int year = 2000; year < 2000 + count; year++) {
      cutoffs.add(new CutoffInput(3, 31, year + "-01-01", year + "-12-31", null));
    }
    return cutoffs;
  }

  /** Stichtage: 1 bis 50 Einträge, sortiert nach dem ersten Tag. */
  @Test
  @DisplayName("027: 1 bis 50 Stichtage werden übernommen, sortiert nach dem ersten Tag")
  void acceptsCutoffs() {
    ContributionSettings settings =
        ContributionSettingsValidation.forChange(
            withCutoffs(
                List.of(
                    new CutoffInput(3, 31, "2028-01-01", null, " Beschluss 1 "),
                    new CutoffInput(2, null, "2000-01-01", "2027-12-31", ""))));

    assertThat(settings.reductionCutoffs())
        .containsExactly(
            new ReductionCutoff(
                2,
                null,
                new DatedPeriod(LocalDate.of(2000, 1, 1), LocalDate.of(2027, 12, 31)),
                null),
            new ReductionCutoff(
                3, 31, new DatedPeriod(LocalDate.of(2028, 1, 1), null), "Beschluss 1"));
    assertThat(ContributionSettingsValidation.forChange(withCutoffs(yearly(1))).reductionCutoffs())
        .hasSize(1);
    assertThat(ContributionSettingsValidation.forChange(withCutoffs(yearly(50))).reductionCutoffs())
        .hasSize(50);
  }

  /** Stichtage: fehlend, leer, 51 Einträge und ein leerer Eintrag. */
  @Test
  @DisplayName("027: kein Stichtag, 51 Stichtage und ein leerer Eintrag werden abgewiesen")
  void numberOfCutoffs() {
    FieldError required = new FieldError("reductionCutoffs", "REQUIRED");
    assertThat(errors(withCutoffs(null))).containsExactly(required);
    assertThat(errors(withCutoffs(List.of()))).containsExactly(required);
    assertThat(errors(withCutoffs(yearly(51))))
        .containsExactly(new FieldError("reductionCutoffs", "TOO_MANY"));
    assertThat(errors(withCutoffs(Arrays.asList((CutoffInput) null))))
        .containsExactly(new FieldError("reductionCutoffs[0]", "REQUIRED"));
  }

  /** Stichtag: nur Monate 1 bis 12 und Tage, die es in jedem Jahr gibt. */
  @Test
  @DisplayName("027: Stichtag nur an Tagen, die es in jedem Jahr gibt")
  void dayOfCutoff() {
    assertThat(cutoffErrors(new CutoffInput(null, 1, "2000-01-01", null, null)))
        .containsExactly("month REQUIRED");
    for (int month : new int[] {-1, 0, 13}) {
      assertThat(cutoffErrors(new CutoffInput(month, 1, "2000-01-01", null, null)))
          .containsExactly("month OUT_OF_RANGE");
    }
    for (int[] day : new int[][] {{2, 29}, {4, 31}, {1, 0}, {1, 32}}) {
      assertThat(cutoffErrors(new CutoffInput(day[0], day[1], "2000-01-01", null, null)))
          .containsExactly("day INVALID");
    }
    for (int[] day : new int[][] {{2, 28}, {4, 30}, {1, 1}, {12, 31}}) {
      ContributionSettings settings =
          ContributionSettingsValidation.forChange(
              withCutoffs(List.of(new CutoffInput(day[0], day[1], "2000-01-01", null, null))));
      assertThat(settings.reductionCutoffs().getFirst().day()).isEqualTo(day[1]);
    }
  }

  /** Stichtag: jeder Code des Zeitraums. */
  @Test
  @DisplayName("027: ungültige Zeiträume eines Stichtags werden je Feld abgewiesen")
  void periodOfCutoff() {
    assertThat(cutoffErrors(new CutoffInput(2, null, null, null, null)))
        .containsExactly("validFrom REQUIRED");
    assertThat(cutoffErrors(new CutoffInput(2, null, "01.01.2026", "2026-02-30", null)))
        .containsExactly("validFrom INVALID", "validUntil INVALID");
    assertThat(cutoffErrors(new CutoffInput(2, null, "1999-12-31", "2200-01-01", null)))
        .containsExactly("validFrom OUT_OF_RANGE", "validUntil OUT_OF_RANGE");
    assertThat(cutoffErrors(new CutoffInput(2, null, "2026-01-02", "2026-01-01", null)))
        .containsExactly("validUntil BEFORE_START");
    assertThat(
            errors(
                withCutoffs(
                    List.of(
                        new CutoffInput(3, 31, "2028-01-01", null, null),
                        new CutoffInput(2, null, "2000-01-01", "2028-01-01", null)))))
        .containsExactly(new FieldError("reductionCutoffs[0].validFrom", "OVERLAP"));
  }

  /** Stichtag: Vermerk bis 200 Zeichen ohne Steuerzeichen. */
  @Test
  @DisplayName("027: Vermerk eines Stichtags mit 200 Zeichen ja, 201 oder Steuerzeichen nein")
  void noteOfCutoff() {
    ContributionSettings longest =
        ContributionSettingsValidation.forChange(
            withCutoffs(List.of(new CutoffInput(2, null, "2000-01-01", null, "ä".repeat(200)))));
    assertThat(longest.reductionCutoffs().getFirst().note()).hasSize(200);
    assertThat(cutoffErrors(new CutoffInput(2, null, "2000-01-01", null, "ä".repeat(201))))
        .containsExactly("note TOO_LONG");
    for (String note : List.of("a\nb", "a\u0000b", "a\u200bb", "<b>")) {
      assertThat(cutoffErrors(new CutoffInput(2, null, "2000-01-01", null, note)))
          .containsExactly("note INVALID_CHARACTERS");
    }
  }
}
