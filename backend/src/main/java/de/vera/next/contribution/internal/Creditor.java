package de.vera.next.contribution.internal;

import org.jspecify.annotations.Nullable;

/**
 * The club as creditor of the direct debits (009 FR-002).
 *
 * @param id the SEPA creditor identifier
 * @param name the name of the payee, SEPA character set, at most 70 characters
 * @param iban the IBAN of the club account
 * @param bic the BIC of the club account, or {@code null}
 */
public record Creditor(String id, String name, String iban, @Nullable String bic) {

  /** Characters per group and visible characters at the end. */
  private static final int GROUP = 4;

  /**
   * Masks the IBAN for a notice: all but the last four characters as {@code •}.
   *
   * @return for example {@code DE•• •••• •••• •••• ••20 51}
   */
  public String maskedIban() {
    StringBuilder masked = new StringBuilder();
    for (int index = 0; index < iban.length(); index++) {
      if (index > 0 && index % GROUP == 0) {
        masked.append(' ');
      }
      masked.append(index < iban.length() - GROUP ? '•' : iban.charAt(index));
    }
    return masked.toString();
  }

  /**
   * Hides the IBAN.
   *
   * @return the creditor ID and the masked IBAN
   */
  @Override
  public String toString() {
    return "Creditor[" + id + ", " + maskedIban() + "]";
  }
}
