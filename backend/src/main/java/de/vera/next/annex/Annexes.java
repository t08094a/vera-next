package de.vera.next.annex;

import de.vera.next.shared.StateConflictException;
import java.time.Instant;

/**
 * Creates the annexes of an application as PDF, for {@code mandate} (041 FR-020 to FR-024). Checks
 * no right to a mandate: the caller has to do that before (plan T-A1). Nothing is stored.
 */
public interface Annexes {

  /** Conflict code if no text of an annex was published yet (FR-024). */
  String ANNEX_TEXT_MISSING = "ANNEX_TEXT_MISSING";

  /** Conflict code if the payee of the direct debits is not set up (FR-024). */
  String CREDITOR_MISSING = "CREDITOR_MISSING";

  /**
   * Creates an annex with the text that applied at a time; version 1 if there was none yet
   * (FR-020).
   *
   * @param kind the annex; not {@link AnnexKind#SEPA_MANDATE}, which always is up to date
   * @param subject the member
   * @param asOf the time the version of the insurance certificate was closed
   * @return the PDF
   * @throws StateConflictException {@value #ANNEX_TEXT_MISSING}
   * @throws IllegalArgumentException for {@link AnnexKind#SEPA_MANDATE}
   */
  byte[] create(AnnexKind kind, AnnexSubject subject, Instant asOf);

  /**
   * Creates the SEPA direct debit mandate with the text and the payee of today (FR-021).
   *
   * @param subject the member
   * @param account the account of the member
   * @return the PDF
   * @throws StateConflictException {@value #ANNEX_TEXT_MISSING} or {@value #CREDITOR_MISSING}
   */
  byte[] directDebitMandate(AnnexSubject subject, DebitAccount account);
}
