package de.vera.next.banking;

import java.util.Optional;

/**
 * Finds the bank of a German IBAN in the bank sort code directory in use (007 FR-006 to FR-008,
 * research R4). The directory is public data and is never sent anywhere; lookups do not log their
 * arguments (FR-011).
 */
public interface BankDirectory {

  /** Position of the bank code in a German IBAN (characters 5 to 12). */
  int BANK_CODE_START = 4;

  /** End of the bank code in a German IBAN, exclusive. */
  int BANK_CODE_END = 12;

  /**
   * Finds the bank of an IBAN.
   *
   * @param iban a valid IBAN without white space
   * @return the bank, or empty for a foreign IBAN or an unknown bank code
   */
  default Optional<Bank> findForIban(String iban) {
    if (!iban.startsWith("DE") || iban.length() < BANK_CODE_END) {
      return Optional.empty();
    }
    return findByBankCode(iban.substring(BANK_CODE_START, BANK_CODE_END));
  }

  /**
   * Finds a bank by its bank code.
   *
   * @param bankCode the 8 digit bank code
   * @return the bank, or empty if the directory does not list it
   */
  Optional<Bank> findByBankCode(String bankCode);
}
