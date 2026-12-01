package de.vera.next.mandate.internal.validation;

import de.vera.next.mandate.internal.web.MandateInput.BankAccountInput;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Rule FR-070: a bank account exactly with direct debit.
 *
 * <p>With direct debit both account holder and IBAN are required; without, no bank account may be
 * sent at all, not even an empty one, so that bank data is never stored without a mandate for it.
 */
public final class DirectDebitConsistency {

  /** Utility class. */
  private DirectDebitConsistency() {}

  /**
   * Tells whether a bank account was sent although no direct debit was chosen.
   *
   * @param directDebit the choice, already checked to be present
   * @param bankAccount the sent bank account
   * @return {@code NOT_ALLOWED}, or empty if consistent or if the fields are checked one by one
   */
  public static Optional<String> check(
      boolean directDebit, @Nullable BankAccountInput bankAccount) {
    if (!directDebit && bankAccount != null) {
      return Optional.of("NOT_ALLOWED");
    }
    return Optional.empty();
  }
}
