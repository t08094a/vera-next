package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for the VAT rates (008 contracts/openapi.yaml: VatRatesChange). Unknown
 * fields are refused by the JSON reader; all values are checked by {@link VatRateValidation} before
 * any business logic runs.
 *
 * @param version the version the change is based on; 0 while the legal defaults apply
 * @param rates the rates
 */
public record VatRatesInput(@Nullable Long version, @Nullable List<@Nullable RateInput> rates) {

  /**
   * Input of one rate.
   *
   * @param rate the rate in percent as decimal text
   * @param label name and legal basis
   * @param note when the rate applies
   * @param preselected whether the rate is preselected
   */
  public record RateInput(
      @Nullable String rate,
      @Nullable String label,
      @Nullable String note,
      @Nullable Boolean preselected) {}
}
