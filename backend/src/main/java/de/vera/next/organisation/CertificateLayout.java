package de.vera.next.organisation;

/**
 * The layout of the insurance certificate, provided by the module {@code mandate} (021 FR-020): a
 * sample document with invented data shows a letterhead before it is stored and proves that head
 * and foot fit. Head and foot depend only on name and letterhead, so a letterhead that fits the
 * sample fits every certificate.
 */
public interface CertificateLayout {

  /**
   * Creates a sample certificate with invented data.
   *
   * @param organisationName the name of the association
   * @param letterhead the letterhead to show
   * @return the PDF
   * @throws LetterheadTooLongException if head or foot do not fit
   */
  byte[] sample(String organisationName, LetterheadValues letterhead);
}
