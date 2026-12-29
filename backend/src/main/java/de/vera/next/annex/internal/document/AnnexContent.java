package de.vera.next.annex.internal.document;

import de.vera.next.annex.AnnexCreditor.Payee;
import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.DebitAccount;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Everything an annex shows (041 FR-002, FR-006, FR-007).
 *
 * @param kind the annex
 * @param organisationName the name of the association
 * @param subject the member
 * @param edition which text it is, for example „Fassung 2 vom 28.12.2026“
 * @param text the checked text
 * @param documents the other annexes a receipt lists, with their editions; otherwise empty
 * @param debit payee and account of the SEPA form; otherwise {@code null}
 */
public record AnnexContent(
    AnnexKind kind,
    String organisationName,
    AnnexSubject subject,
    String edition,
    String text,
    List<String> documents,
    @Nullable DirectDebit debit) {

  /** Copies the list. */
  public AnnexContent {
    documents = List.copyOf(documents);
  }

  /**
   * Hides text and member.
   *
   * @return kind and edition
   */
  @Override
  public String toString() {
    return "AnnexContent[" + kind + ", " + edition + "]";
  }

  /**
   * Payee and account of a direct debit.
   *
   * @param payee the association as creditor
   * @param account the account of the member
   */
  public record DirectDebit(Payee payee, DebitAccount account) {}
}
