package de.vera.next.mandate;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/**
 * A running mandate as the collection of the contribution needs it (009 FR-014 to FR-016, 027
 * FR-002, FR-020). Name, address, bank account and direct debit mandate are always those of the one
 * person who pays the fiscal year (042 FR-013, SC-003).
 *
 * @param mandateNumber the mandate number
 * @param mandateReference the reference of the SEPA direct debit mandate of the payer (042 FR-017)
 * @param signedOn the date of signature of the SEPA direct debit mandate
 * @param policyholder name of the policyholder who pays
 * @param street street of the address
 * @param houseNumber house number
 * @param postalCode postal code
 * @param city city
 * @param totalInsuredSum the total insured sum on the reference day, two decimals
 * @param sumAtCutoff the total insured sum at the cutoff for reductions, or {@code null} if no
 *     version applies there or the cutoff is after the reference day
 * @param accountHolder the account holder, only with a direct debit mandate
 * @param iban the IBAN, only with a direct debit mandate
 * @param archived whether the mandate is archived today; only for counting
 */
public record RunningMandate(
    int mandateNumber,
    String mandateReference,
    LocalDate signedOn,
    String policyholder,
    String street,
    String houseNumber,
    String postalCode,
    String city,
    BigDecimal totalInsuredSum,
    @Nullable BigDecimal sumAtCutoff,
    @Nullable String accountHolder,
    @Nullable String iban,
    boolean archived) {

  /**
   * Tells whether the mandate has a direct debit mandate with bank account.
   *
   * @return {@code true} if account holder and IBAN are present
   */
  public boolean directDebit() {
    return accountHolder != null && iban != null;
  }

  /**
   * Hides the personal values.
   *
   * @return the mandate number only
   */
  @Override
  public String toString() {
    return "RunningMandate[" + mandateNumber + "]";
  }
}
