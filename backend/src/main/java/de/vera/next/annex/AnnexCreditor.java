package de.vera.next.annex;

import java.util.Optional;

/**
 * Port for the payee of the direct debits (041 FR-007; research R6). Implemented by {@code
 * contribution}, which owns the details of the creditor; a call in the other direction would close
 * a circle of modules.
 */
public interface AnnexCreditor {

  /**
   * The payee as set up today.
   *
   * @return the payee, or empty while the collection of the contribution is not set up
   */
  Optional<Payee> payee();

  /**
   * The payee on the SEPA direct debit mandate.
   *
   * @param name the name
   * @param creditorId the SEPA creditor identifier
   */
  record Payee(String name, String creditorId) {}
}
