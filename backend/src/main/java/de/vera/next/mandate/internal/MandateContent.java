package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Checked content of a mandate (data-model.md: MandateContent), stored encrypted.
 *
 * <p>All texts are trimmed and non-empty; optional values are {@code null} when missing. The bank
 * account is present exactly when {@code directDebit} is true (FR-070). {@link #toString()} names
 * no values, because the content holds personal and bank data (research R11).
 *
 * @param policyholder the insured person
 * @param address the address of the policyholder
 * @param directDebit whether a direct debit mandate exists
 * @param bankAccount the bank account, exactly when {@code directDebit}
 * @param validFrom start of the insurance
 * @param memberSince membership date, optional
 * @param publicNote public remark, optional
 * @param internalNote internal remark, optional
 * @param vatDeductible whether VAT is deductible; {@code null} means no statement
 * @param insuredSums the nine insured sums
 */
public record MandateContent(
    Policyholder policyholder,
    Address address,
    boolean directDebit,
    @Nullable BankAccount bankAccount,
    LocalDate validFrom,
    @Nullable LocalDate memberSince,
    @Nullable String publicNote,
    @Nullable String internalNote,
    @Nullable Boolean vatDeductible,
    InsuredSums insuredSums) {

  /**
   * Checks the bank account rule.
   *
   * @throws IllegalArgumentException if bank account and direct debit do not match
   */
  public MandateContent {
    if (directDebit != (bankAccount != null)) {
      throw new IllegalArgumentException("Bank account exactly with direct debit (FR-070)");
    }
  }

  /**
   * Lists all values by field path of contracts/openapi.yaml for the change log; missing optional
   * values are left out.
   *
   * @return field path to value as text, in contract order
   */
  public Map<String, String> values() {
    Map<String, String> values = new LinkedHashMap<>();
    values.put("policyholder.name", policyholder.name());
    Contact contact = policyholder.contact();
    if (contact != null) {
      putIfPresent(values, "policyholder.contact.phone", contact.phone());
      putIfPresent(values, "policyholder.contact.mobile", contact.mobile());
      putIfPresent(values, "policyholder.contact.email", contact.email());
    }
    values.put("address.street", address.street());
    values.put("address.houseNumber", address.houseNumber());
    values.put("address.postalCode", address.postalCode());
    values.put("address.city", address.city());
    values.put("directDebit", Boolean.toString(directDebit));
    if (bankAccount != null) {
      values.put("bankAccount.accountHolder", bankAccount.accountHolder());
      values.put("bankAccount.iban", bankAccount.iban());
    }
    values.put("validFrom", validFrom.toString());
    putIfPresent(values, "memberSince", memberSince == null ? null : memberSince.toString());
    putIfPresent(values, "publicNote", publicNote);
    putIfPresent(values, "internalNote", internalNote);
    putIfPresent(values, "vatDeductible", vatDeductible == null ? null : vatDeductible.toString());
    insuredSums.byField().forEach((field, sum) -> values.put("insuredSums." + field, plain(sum)));
    return values;
  }

  /**
   * Writes an amount with two decimal places and without exponent.
   *
   * @param amount the amount
   * @return for example {@code 1234.50}
   */
  public static String plain(BigDecimal amount) {
    return amount.setScale(2).toPlainString();
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "MandateContent[redacted]";
  }

  /**
   * Adds a value if present.
   *
   * @param values the target
   * @param field the field path
   * @param value the value, or null
   */
  private static void putIfPresent(
      Map<String, String> values, String field, @Nullable String value) {
    if (value != null) {
      values.put(field, value);
    }
  }

  /**
   * The insured person.
   *
   * @param name full name or company
   * @param contact contact data, {@code null} if none is given
   */
  public record Policyholder(String name, @Nullable Contact contact) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Policyholder[redacted]";
    }
  }

  /**
   * Contact data of the policyholder; at least one value is present.
   *
   * @param phone phone number
   * @param mobile mobile number
   * @param email e-mail address
   */
  public record Contact(@Nullable String phone, @Nullable String mobile, @Nullable String email) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Contact[redacted]";
    }
  }

  /**
   * Postal address.
   *
   * @param street street
   * @param houseNumber house number
   * @param postalCode five digits
   * @param city city
   */
  public record Address(String street, String houseNumber, String postalCode, String city) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "Address[redacted]";
    }
  }

  /**
   * Bank account for the direct debit.
   *
   * @param accountHolder account holder
   * @param iban IBAN in upper case without spaces, checksum verified
   */
  public record BankAccount(String accountHolder, String iban) {

    /**
     * Hides all values.
     *
     * @return the type name only
     */
    @Override
    public String toString() {
      return "BankAccount[redacted]";
    }
  }

  /**
   * The nine insured sums, each from 0 to 999999999.99 with two decimal places.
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
  public record InsuredSums(
      BigDecimal harvestValue,
      BigDecimal deadStock,
      BigDecimal deadStockCommercial,
      BigDecimal deadStockSingleItems,
      BigDecimal livestock,
      BigDecimal householdContents,
      BigDecimal precautionaryCover,
      BigDecimal fireBrigadeCosts,
      BigDecimal clearanceAndSalvageCosts) {

    /**
     * Lists the sums by field name of contracts/openapi.yaml.
     *
     * @return field name to amount, in contract order
     */
    public Map<String, BigDecimal> byField() {
      Map<String, BigDecimal> sums = new LinkedHashMap<>();
      sums.put("harvestValue", harvestValue);
      sums.put("deadStock", deadStock);
      sums.put("deadStockCommercial", deadStockCommercial);
      sums.put("deadStockSingleItems", deadStockSingleItems);
      sums.put("livestock", livestock);
      sums.put("householdContents", householdContents);
      sums.put("precautionaryCover", precautionaryCover);
      sums.put("fireBrigadeCosts", fireBrigadeCosts);
      sums.put("clearanceAndSalvageCosts", clearanceAndSalvageCosts);
      return sums;
    }

    /**
     * Adds the nine sums exactly (FR-018).
     *
     * @return the total with two decimal places
     */
    public BigDecimal total() {
      return byField().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
  }
}
