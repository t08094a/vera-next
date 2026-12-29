package de.vera.next.mandate.internal.web;

import de.vera.next.mandate.internal.PolicyholderChange;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * Body of {@code changePolicyholder} (contracts/openapi.yaml: PolicyholderChangeInput). Everything
 * except the version is checked by the service and answered with 422 at its field. {@link
 * #toString()} names no values.
 *
 * @param version the version the change is based on
 * @param reason transfer of the farm or succession
 * @param effectiveOn the day of the transfer or of the death as ISO date
 * @param knownOn the day the acquirer learned of the insurance as ISO date
 * @param policyholder the new policyholder
 * @param address the address of the new policyholder
 * @param directDebit whether the new policyholder gave a direct debit mandate
 * @param bankAccount the bank account of the new policyholder
 */
public record PolicyholderChangeInput(
    @NotNull @Min(0) Long version,
    PolicyholderChange.@Nullable Reason reason,
    @Nullable String effectiveOn,
    @Nullable String knownOn,
    @Nullable PolicyholderInput policyholder,
    @Nullable AddressInput address,
    @Nullable Boolean directDebit,
    @Nullable BankAccountInput bankAccount) {

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "PolicyholderChangeInput[redacted]";
  }
}
