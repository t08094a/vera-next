package de.vera.next.annex;

import org.jspecify.annotations.Nullable;

/**
 * The account a direct debit is drawn from (041 FR-007).
 *
 * @param holder the account holder
 * @param iban the IBAN without spaces
 * @param bankName the name of the bank, or {@code null} if unknown
 * @param bic the BIC, or {@code null} if unknown
 */
public record DebitAccount(
    String holder, String iban, @Nullable String bankName, @Nullable String bic) {

  /**
   * Hides holder and IBAN.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "DebitAccount[]";
  }
}
