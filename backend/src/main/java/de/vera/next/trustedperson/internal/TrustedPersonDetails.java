package de.vera.next.trustedperson.internal;

import org.jspecify.annotations.Nullable;

/**
 * The checked details of a trusted person (023 data-model.md: TrustedPersonDetails). Stored
 * encrypted as JSON; {@code toString} never shows a value.
 *
 * @param name the name
 * @param phone the phone number
 * @param mobile the mobile number, or {@code null}
 * @param email the e-mail address, or {@code null}
 * @param address the address, or {@code null}
 * @param bankAccount the bank account, or {@code null}
 */
public record TrustedPersonDetails(
    String name,
    String phone,
    @Nullable String mobile,
    @Nullable String email,
    @Nullable Address address,
    @Nullable BankAccount bankAccount) {

  @Override
  public String toString() {
    return "TrustedPersonDetails[redacted]";
  }

  /**
   * The address, complete.
   *
   * @param street the street
   * @param houseNumber the house number
   * @param postalCode five digits
   * @param city the city
   */
  public record Address(String street, String houseNumber, String postalCode, String city) {

    /**
     * The address in one line for the change log.
     *
     * @return street, house number, postal code and city
     */
    String oneLine() {
      return street + " " + houseNumber + ", " + postalCode + " " + city;
    }

    @Override
    public String toString() {
      return "Address[redacted]";
    }
  }

  /**
   * The bank account, complete.
   *
   * @param accountHolder the account holder
   * @param iban the IBAN without spaces
   */
  public record BankAccount(String accountHolder, String iban) {

    @Override
    public String toString() {
      return "BankAccount[redacted]";
    }
  }
}
