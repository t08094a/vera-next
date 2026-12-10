package de.vera.next.organisation.internal;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Input of an administrator for the VAT rates (008 contracts/openapi.yaml: VatRatesChange). Unknown
 * fields are refused by the JSON reader; all values are checked by {@link VatRateValidation} before
 * any business logic runs. Days are text, so that an invalid day becomes a field error.
 *
 * @param version the version the change is based on; 0 while the legal defaults apply
 * @param kinds the kinds of rates
 */
public record VatRatesInput(@Nullable Long version, @Nullable List<@Nullable KindInput> kinds) {

  /**
   * Input of one kind.
   *
   * @param label name and legal basis
   * @param note when the kind applies
   * @param preselected whether the preview preselects the kind
   * @param periods the periods with their rates
   */
  public record KindInput(
      @Nullable String label,
      @Nullable String note,
      @Nullable Boolean preselected,
      @Nullable List<@Nullable PeriodInput> periods) {}

  /**
   * Input of one period.
   *
   * @param rate the rate in percent as decimal text
   * @param validFrom first day as {@code yyyy-MM-dd}
   * @param validUntil last day as {@code yyyy-MM-dd}; missing or {@code null} for an open end
   */
  public record PeriodInput(
      @Nullable String rate, @Nullable String validFrom, @Nullable String validUntil) {}
}
