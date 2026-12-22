package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.document.InsuranceDocument;
import de.vera.next.organisation.CertificateLayout;
import de.vera.next.organisation.LetterheadValues;
import org.springframework.stereotype.Component;

/** Sample certificates for the letterhead page of the administrators (021 FR-020). */
@Component
class CertificateLayoutService implements CertificateLayout {

  private final InsuranceDocument builder;

  /**
   * Creates the service.
   *
   * @param builder the creation of the PDF
   */
  CertificateLayoutService(InsuranceDocument builder) {
    this.builder = builder;
  }

  @Override
  public byte[] sample(String organisationName, LetterheadValues letterhead) {
    return builder.sample(organisationName, letterhead);
  }
}
