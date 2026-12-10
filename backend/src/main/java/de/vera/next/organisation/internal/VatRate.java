package de.vera.next.organisation.internal;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A VAT rate that applies on a day and that trusted persons can choose when a mandate becomes
 * "optierend" (008 FR-005, FR-012). Derived from a {@link VatRateKind} and its period of that day.
 *
 * @param rate the rate in percent, for example {@code "19"} or {@code "5.5"}
 * @param label name and legal basis of the kind
 * @param note when the kind applies; {@code null} if none
 * @param preselected whether the preview preselects the rate
 * @param validFrom first day of the period
 * @param validUntil last day of the period, or {@code null} for an open end
 */
public record VatRate(
    String rate,
    String label,
    @Nullable String note,
    boolean preselected,
    LocalDate validFrom,
    @Nullable LocalDate validUntil) {

  /**
   * Builds the rate of a kind in one of its periods.
   *
   * @param kind the kind
   * @param period the period
   * @param preselected whether the preview preselects the rate
   */
  VatRate(VatRateKind kind, VatRatePeriod period, boolean preselected) {
    this(
        period.rate(),
        kind.label(),
        kind.note(),
        preselected,
        period.validFrom(),
        period.validUntil());
  }
}
