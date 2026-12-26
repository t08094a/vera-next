package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * Mandate content as sent and returned over HTTP (contracts/openapi.yaml: MandateInput).
 *
 * <p>Every value is still unchecked text or {@code null}; amounts and dates are text, so that a
 * wrong value becomes a field error and not a rejected request (research R10). Unknown fields are
 * rejected by the strict JSON settings, so owner, number or totals cannot be passed in (FR-012,
 * FR-019, FR-020). {@link #toString()} names no values (research R11).
 *
 * @param policyholder the insured person
 * @param address the address
 * @param directDebit whether a direct debit mandate exists
 * @param bankAccount the bank account
 * @param validFrom start of the insurance, ISO date
 * @param memberSince membership date, ISO date
 * @param documentsHandedOverOn handover of policy and statutes, ISO date (FR-071)
 * @param publicNote public remark
 * @param internalNote internal remark
 * @param vatDeductible whether VAT is deductible; {@code null} means no statement
 * @param insuredSums the nine insured sums
 * @param commercialOperation whether the insured farm is commercial (019 FR-003); missing means no
 */
public record MandateInput(
    @Nullable PolicyholderInput policyholder,
    @Nullable AddressInput address,
    @Nullable Boolean directDebit,
    @Nullable BankAccountInput bankAccount,
    @Nullable String validFrom,
    @Nullable String memberSince,
    @Nullable String documentsHandedOverOn,
    @Nullable String publicNote,
    @Nullable String internalNote,
    @Nullable Boolean vatDeductible,
    @Nullable InsuredSumsInput insuredSums,
    @Nullable Boolean commercialOperation) {

  /**
   * A mandate without the statement whether the farm is commercial, as before 019.
   *
   * @param policyholder the insured person
   * @param address the address
   * @param directDebit whether a direct debit mandate exists
   * @param bankAccount the bank account
   * @param validFrom start of the insurance, ISO date
   * @param memberSince membership date, ISO date
   * @param documentsHandedOverOn handover of policy and statutes, ISO date
   * @param publicNote public remark
   * @param internalNote internal remark
   * @param vatDeductible whether VAT is deductible
   * @param insuredSums the nine insured sums
   */
  @SuppressWarnings("TooManyParameters") // the fields of the mandate form
  public MandateInput(
      @Nullable PolicyholderInput policyholder,
      @Nullable AddressInput address,
      @Nullable Boolean directDebit,
      @Nullable BankAccountInput bankAccount,
      @Nullable String validFrom,
      @Nullable String memberSince,
      @Nullable String documentsHandedOverOn,
      @Nullable String publicNote,
      @Nullable String internalNote,
      @Nullable Boolean vatDeductible,
      @Nullable InsuredSumsInput insuredSums) {
    this(
        policyholder,
        address,
        directDebit,
        bankAccount,
        validFrom,
        memberSince,
        documentsHandedOverOn,
        publicNote,
        internalNote,
        vatDeductible,
        insuredSums,
        null);
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "MandateInput[redacted]";
  }

  /**
   * The insured person or company (028 FR-022).
   *
   * @param company company
   * @param firstName first name
   * @param lastName last name
   * @param contact contact data
   */
  public record PolicyholderInput(
      @Nullable String company,
      @Nullable String firstName,
      @Nullable String lastName,
      @Nullable ContactInput contact) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "PolicyholderInput[redacted]";
    }
  }

  /**
   * Contact data of the policyholder.
   *
   * @param phone phone number
   * @param mobile mobile number
   * @param email e-mail address
   */
  public record ContactInput(
      @Nullable String phone, @Nullable String mobile, @Nullable String email) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "ContactInput[redacted]";
    }
  }

  /**
   * Postal address.
   *
   * @param street street
   * @param houseNumber house number
   * @param postalCode postal code
   * @param city city
   */
  public record AddressInput(
      @Nullable String street,
      @Nullable String houseNumber,
      @Nullable String postalCode,
      @Nullable String city) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "AddressInput[redacted]";
    }
  }

  /**
   * Bank account.
   *
   * @param accountHolder account holder
   * @param iban IBAN
   */
  public record BankAccountInput(@Nullable String accountHolder, @Nullable String iban) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "BankAccountInput[redacted]";
    }
  }

  /**
   * The nine insured sums as text, for example {@code "1234.50"}.
   *
   * @param harvestValue Erntewert
   * @param deadStock Totes Inventar
   * @param deadStockCommercial Totes Inventar Gewerbebetrieb
   * @param deadStockSingleItems Totes Inventar Einzelstücke
   * @param livestock Lebendes Inventar
   * @param householdContents Häusliches Inventar
   * @param precautionaryCover Vorsorgeversicherung
   * @param fireBrigadeCosts Feuerwehrkosten
   * @param clearanceAndSalvageCosts Aufräumungs- und Rettungskosten
   */
  public record InsuredSumsInput(
      @Nullable String harvestValue,
      @Nullable String deadStock,
      @Nullable String deadStockCommercial,
      @Nullable String deadStockSingleItems,
      @Nullable String livestock,
      @Nullable String householdContents,
      @Nullable String precautionaryCover,
      @Nullable String fireBrigadeCosts,
      @Nullable String clearanceAndSalvageCosts) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "InsuredSumsInput[redacted]";
    }
  }
}
