package de.vera.next.mandate.internal.web;

import de.vera.next.banking.BankDirectory;
import de.vera.next.mandate.internal.MandateDepreciation;
import de.vera.next.mandate.internal.MandateVersions;
import de.vera.next.mandate.internal.MandateView;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Builds the answers with a mandate: bank of the IBAN (007), depreciation plans (019) and the open
 * and last closed version of the insurance certificate with the preview of the summary (020 FR-011,
 * FR-012).
 */
@Component
class MandateResponses {

  private final BankDirectory banks;
  private final MandateDepreciation depreciation;
  private final MandateVersions versions;

  /**
   * Creates the component.
   *
   * @param banks the bank sort code directory in use; only the web application has one
   * @param depreciation the depreciation plans of single items
   * @param versions the versions of the insurance certificate
   */
  MandateResponses(
      ObjectProvider<BankDirectory> banks,
      MandateDepreciation depreciation,
      MandateVersions versions) {
    this.banks = banks.getIfAvailable(() -> bankCode -> Optional.empty());
    this.depreciation = depreciation;
    this.versions = versions;
  }

  /**
   * Builds the answer.
   *
   * @param view the decrypted mandate
   * @return the answer
   */
  MandateResponse of(MandateView view) {
    return MandateResponse.of(view, banks, depreciation, versions);
  }
}
