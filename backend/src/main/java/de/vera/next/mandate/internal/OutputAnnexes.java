package de.vera.next.mandate.internal;

import de.vera.next.annex.AnnexKind;
import de.vera.next.annex.AnnexSubject;
import de.vera.next.annex.Annexes;
import de.vera.next.annex.DebitAccount;
import de.vera.next.banking.Bank;
import de.vera.next.banking.BankDirectory;
import de.vera.next.shared.StateConflictException;
import de.vera.next.trustedperson.OutputDocument;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Fills the annexes of an output with the details of a mandate (041 FR-020 to FR-022). The caller
 * has checked the right to the mandate and recorded the read (plan T-A1, T-A9).
 */
@Component
class OutputAnnexes {

  /** Conflict code if only the SEPA form was asked for and there is no direct debit. */
  static final String NO_DIRECT_DEBIT = "NO_DIRECT_DEBIT";

  private final Annexes annexes;
  private final ContentProtection protection;
  private final BankDirectory banks;

  /**
   * Creates the component.
   *
   * @param annexes the texts and their layout
   * @param protection the encryption of the snapshots
   * @param banks the bank sort code directory in use; only the web application has one
   */
  OutputAnnexes(
      Annexes annexes, ContentProtection protection, ObjectProvider<BankDirectory> banks) {
    this.annexes = annexes;
    this.protection = protection;
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
  }

  /**
   * The annex behind a document.
   *
   * @param document the document
   * @return the annex, or empty for certificate and contents, which are stored
   */
  static Optional<AnnexKind> kind(OutputDocument document) {
    return switch (document) {
      case CERTIFICATE, CONTENTS -> Optional.empty();
      case PRODUCT_INFORMATION -> Optional.of(AnnexKind.PRODUCT_INFORMATION);
      case CONSULTATION_RECORD -> Optional.of(AnnexKind.CONSULTATION_RECORD);
      case RECEIPT -> Optional.of(AnnexKind.RECEIPT);
      case PRIVACY_NOTICE -> Optional.of(AnnexKind.PRIVACY_NOTICE);
      case SEPA_MANDATE -> Optional.of(AnnexKind.SEPA_MANDATE);
    };
  }

  /**
   * Creates the annexes among some documents: with the text and the member as at closing, the SEPA
   * form as of today and only with direct debit. After a change of the policyholder the form shows
   * the last details of the policyholder of the version, never those of another one (042 FR-006).
   *
   * @param documents the documents asked for
   * @param view the mandate as of today
   * @param version the closed version
   * @return the PDFs of the annexes that apply
   * @throws StateConflictException {@value #NO_DIRECT_DEBIT}, {@code ANNEX_TEXT_MISSING} or {@code
   *     CREDITOR_MISSING}
   */
  Map<OutputDocument, byte[]> create(
      Set<OutputDocument> documents, MandateView view, MandateVersion version) {
    MandateContent holder = view.stored().content().asOfVersion(version.number());
    MandateContent.BankAccount account = holder.bankAccount();
    if (account == null && documents.equals(Set.of(OutputDocument.SEPA_MANDATE))) {
      throw new StateConflictException(NO_DIRECT_DEBIT);
    }
    int mandateNumber = view.document().mandateNumber();
    Map<OutputDocument, byte[]> created = new EnumMap<>(OutputDocument.class);
    AnnexSubject atClosing = null;
    for (OutputDocument document : documents) {
      AnnexKind kind = kind(document).orElse(null);
      if (kind == AnnexKind.SEPA_MANDATE) {
        if (account != null) {
          AnnexSubject today = subject(holder, mandateNumber);
          created.put(document, annexes.directDebitMandate(today, debitAccount(account)));
        }
      } else if (kind != null) {
        if (atClosing == null) {
          StoredContent snapshot = protection.decryptVersion(version, view.document().dataKey());
          atClosing = subject(snapshot.content(), mandateNumber);
        }
        created.put(document, annexes.create(kind, atClosing, version.closedAt()));
      }
    }
    return created;
  }

  /**
   * The member as shown on an annex.
   *
   * @param content the content of the mandate
   * @param mandateNumber the mandate number
   * @return name and address
   */
  private static AnnexSubject subject(MandateContent content, int mandateNumber) {
    MandateContent.Address address = content.address();
    return new AnnexSubject(
        content.policyholder().displayName(),
        address.street() + " " + address.houseNumber(),
        address.postalCode() + " " + address.city(),
        mandateNumber);
  }

  /**
   * The account with its bank, if known.
   *
   * @param account the account of the member
   * @return the account for the form
   */
  private DebitAccount debitAccount(MandateContent.BankAccount account) {
    Optional<Bank> bank = banks.findForIban(account.iban());
    return new DebitAccount(
        account.accountHolder(),
        account.iban(),
        bank.map(Bank::name).orElse(null),
        bank.map(Bank::bic).orElse(null));
  }
}
