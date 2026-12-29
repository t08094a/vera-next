package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.AcquirerTerminations;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateVersions;
import de.vera.next.mandate.internal.MandateView;
import de.vera.next.mandate.internal.ZeroVersions;
import de.vera.next.organisation.Letterhead;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Builds the answers with a mandate: bank of the IBAN (007), depreciation plans (019) and the open
 * and last closed version of the insurance certificate with the preview of the summary (020 FR-011,
 * FR-012).
 */
@Component
public class MandateResponses {

  private final BankDirectory banks;
  private final MandateDepreciation depreciation;
  private final MandateVersions versions;
  private final AcquirerTerminations acquirers;
  private final ZeroVersions zeroVersions;
  private final Letterhead letterhead;

  /**
   * Creates the component.
   *
   * @param banks the bank sort code directory in use; only the web application has one
   * @param depreciation the depreciation plans of single items
   * @param versions the versions of the insurance certificate
   * @param acquirers the period of a termination by the acquirer of the farm (042)
   * @param zeroVersions the versions of 0,00 € of terminated mandates (045)
   * @param letterhead the letterhead of the insurance certificate (021)
   */
  MandateResponses(
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation,
      MandateVersions versions,
      AcquirerTerminations acquirers,
      ZeroVersions zeroVersions,
      Letterhead letterhead) {
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
    this.versions = versions;
    this.acquirers = acquirers;
    this.zeroVersions = zeroVersions;
    this.letterhead = letterhead;
  }

  /**
   * Builds the answer.
   *
   * @param view the decrypted mandate
   * @return the answer
   */
  public MandateResponse of(MandateView view) {
    boolean incomplete = view.document().openVersion() != null && letterhead.current().incomplete();
    return MandateResponse.of(
        view, banks, depreciation, versions, acquirers, zeroVersions, incomplete);
  }
}
