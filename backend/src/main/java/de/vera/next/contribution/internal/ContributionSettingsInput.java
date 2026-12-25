package de.vera.next.contribution.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Settings as sent by an administrator (009 FR-002 to FR-006, FR-011; 027 FR-006, FR-023). Every
 * value may be missing; {@link ContributionSettingsValidation} decides.
 *
 * @param version the version read before
 * @param creditor the creditor, or {@code null} to leave it empty
 * @param fiscalYearStart first day of the fiscal year as {@code MM-dd}
 * @param remittance template of the remittance text
 * @param premiumRates the premium rates
 * @param formatVersions the validity of every format version
 * @param reductionCutoffs the cutoffs for reductions
 * @param confirmCollectedYears whether a changed cutoff of a year with a file is confirmed
 */
public record ContributionSettingsInput(
    @Nullable Long version,
    @Nullable CreditorInput creditor,
    @Nullable String fiscalYearStart,
    @Nullable String remittance,
    @Nullable List<@Nullable RateInput> premiumRates,
    @Nullable List<@Nullable FormatInput> formatVersions,
    @Nullable List<@Nullable CutoffInput> reductionCutoffs,
    @Nullable Boolean confirmCollectedYears) {

  /**
   * The creditor.
   *
   * @param id creditor identifier
   * @param name name of the payee
   * @param iban IBAN of the club account
   * @param bic BIC, optional
   */
  public record CreditorInput(
      @Nullable String id, @Nullable String name, @Nullable String iban, @Nullable String bic) {

    /**
     * Hides the IBAN.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "CreditorInput[…]";
    }
  }

  /**
   * One premium rate.
   *
   * @param perMille the rate in per mille, plain decimal with a dot
   * @param validFrom first day {@code yyyy-MM-dd}
   * @param validUntil last day or empty
   * @param note optional note
   */
  public record RateInput(
      @Nullable String perMille,
      @Nullable String validFrom,
      @Nullable String validUntil,
      @Nullable String note) {}

  /**
   * Validity of one format version.
   *
   * @param code message name, e.g. {@code pain.008.001.08}
   * @param validFrom first day {@code yyyy-MM-dd}
   * @param validUntil last day or empty
   */
  public record FormatInput(
      @Nullable String code, @Nullable String validFrom, @Nullable String validUntil) {}

  /**
   * One cutoff for reductions (027 data-model.md: ReductionCutoff).
   *
   * @param month the month, 1 to 12
   * @param day the day, or {@code null} for the last day of the month
   * @param validFrom first day {@code yyyy-MM-dd}
   * @param validUntil last day or empty
   * @param note optional note
   */
  public record CutoffInput(
      @Nullable Integer month,
      @Nullable Integer day,
      @Nullable String validFrom,
      @Nullable String validUntil,
      @Nullable String note) {}
}
