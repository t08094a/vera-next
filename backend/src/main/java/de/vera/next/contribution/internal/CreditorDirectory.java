package de.vera.next.contribution.internal;

import de.vera.next.annex.AnnexCreditor;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

/**
 * Hands name and creditor ID to {@code annex} for the SEPA direct debit mandate (041 FR-007;
 * research R6); neither the account of the association nor any other setting. Reads the settings on
 * every call, so a change applies at once.
 */
@ConditionalOnWebApplication
@Component
class CreditorDirectory implements AnnexCreditor {

  private final ContributionStore store;

  /**
   * Creates the directory.
   *
   * @param store reading the settings
   */
  CreditorDirectory(ContributionStore store) {
    this.store = store;
  }

  @Override
  public Optional<Payee> payee() {
    return Optional.ofNullable(store.stored().settings().creditor())
        .map(creditor -> new Payee(creditor.name(), creditor.id()));
  }
}
