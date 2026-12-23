package de.vera.next.trustedperson.internal;

import org.jspecify.annotations.Nullable;

/**
 * Unchecked details as sent by the trusted person (023 contracts/api.md:
 * TrustedPersonDetailsInput). Checked only by {@link TrustedPersonDetailsValidation}.
 *
 * @param name the name
 * @param phone the phone number
 * @param mobile the mobile number
 * @param email the e-mail address
 * @param address the address
 * @param bankAccount the bank account
 * @param version the version read before
 */
public record DetailsInput(
    @Nullable String name,
    @Nullable String phone,
    @Nullable String mobile,
    @Nullable String email,
    @Nullable AddressInput address,
    @Nullable BankAccountInput bankAccount,
    @Nullable Long version) {

  @Override
  public String toString() {
    return "DetailsInput[redacted]";
  }

  /**
   * Unchecked address.
   *
   * @param street the street
   * @param houseNumber the house number
   * @param postalCode the postal code
   * @param city the city
   */
  public record AddressInput(
      @Nullable String street,
      @Nullable String houseNumber,
      @Nullable String postalCode,
      @Nullable String city) {

    @Override
    public String toString() {
      return "AddressInput[redacted]";
    }
  }

  /**
   * Unchecked bank account.
   *
   * @param accountHolder the account holder
   * @param iban the IBAN, possibly in groups of four
   */
  public record BankAccountInput(@Nullable String accountHolder, @Nullable String iban) {

    @Override
    public String toString() {
      return "BankAccountInput[redacted]";
    }
  }
}
