package de.vera.next.contribution.internal;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Settings of the contribution collection, kept by administrators (009 FR-002 to FR-005, FR-011;
 * 027 FR-006).
 *
 * @param creditor the creditor, or {@code null} while not entered
 * @param fiscalYearStart first day of every fiscal year
 * @param remittance template of the remittance text with {@value #YEAR} and {@value #NUMBER}
 * @param premiumRates the premium rates, ordered by first day, not overlapping
 * @param formatValidity the validity of every supported format version
 * @param reductionCutoffs the cutoffs for reductions, ordered by first day, not overlapping
 */
public record ContributionSettings(
    @Nullable Creditor creditor,
    MonthDay fiscalYearStart,
    String remittance,
    List<PremiumRate> premiumRates,
    Map<FormatVersion, DatedPeriod> formatValidity,
    List<ReductionCutoff> reductionCutoffs) {

  /** Placeholder of the fiscal year in the remittance text. */
  public static final String YEAR = "{Wirtschaftsjahr}";

  /** Placeholder of the mandate number in the remittance text. */
  public static final String NUMBER = "{Mandatsnummer}";

  /** Remittance text VERA ships with. */
  static final String DEFAULT_REMITTANCE = "Beitrag " + YEAR + " Mandat " + NUMBER;

  /**
   * Copies the collections.
   *
   * @param creditor the creditor
   * @param fiscalYearStart first day of every fiscal year
   * @param remittance the template
   * @param premiumRates the rates
   * @param formatValidity the validity per version
   * @param reductionCutoffs the cutoffs
   */
  public ContributionSettings {
    premiumRates = List.copyOf(premiumRates);
    Map<FormatVersion, DatedPeriod> copy = new EnumMap<>(FormatVersion.class);
    copy.putAll(formatValidity);
    formatValidity = Map.copyOf(copy);
    reductionCutoffs = List.copyOf(reductionCutoffs);
  }

  /**
   * Returns the settings VERA ships with: no creditor, fiscal year from 1 January, default text, no
   * premium rate, shipped validity of the versions, end of February as cutoff.
   *
   * @return the defaults
   */
  public static ContributionSettings defaults() {
    Map<FormatVersion, DatedPeriod> validity = new EnumMap<>(FormatVersion.class);
    for (FormatVersion version : FormatVersion.values()) {
      validity.put(version, version.shipped());
    }
    return new ContributionSettings(
        null,
        MonthDay.of(1, 1),
        DEFAULT_REMITTANCE,
        List.of(),
        validity,
        List.of(ReductionCutoff.SHIPPED));
  }

  /**
   * Returns these settings with other cutoffs.
   *
   * @param cutoffs the cutoffs
   * @return the settings
   */
  ContributionSettings withReductionCutoffs(List<ReductionCutoff> cutoffs) {
    return new ContributionSettings(
        creditor, fiscalYearStart, remittance, premiumRates, formatValidity, cutoffs);
  }

  /**
   * Finds the premium rate of a fiscal year: the one that applies on its first day.
   *
   * @param year the fiscal year
   * @return the rate, or empty
   */
  public Optional<PremiumRate> rateFor(FiscalYear year) {
    LocalDate first = year.start();
    return premiumRates.stream().filter(rate -> rate.appliesOn(first)).findFirst();
  }

  /**
   * Finds the cutoff for reductions of a fiscal year (027 FR-007).
   *
   * @param year the fiscal year
   * @return the day inside the year, or empty if no entry applies on its first day
   */
  public Optional<LocalDate> cutoffIn(FiscalYear year) {
    return reductionCutoffs.stream()
        .filter(cutoff -> cutoff.appliesTo(year))
        .findFirst()
        .map(cutoff -> cutoff.dateIn(year));
  }

  /**
   * Builds the remittance text of one mandate.
   *
   * @param year the fiscal year
   * @param mandateNumber the mandate number
   * @return the text with both placeholders replaced
   */
  public String remittanceFor(FiscalYear year, int mandateNumber) {
    return remittance.replace(YEAR, year.label()).replace(NUMBER, Integer.toString(mandateNumber));
  }
}
