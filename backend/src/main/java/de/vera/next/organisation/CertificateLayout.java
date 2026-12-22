package de.vera.next.organisation;

import org.jspecify.annotations.Nullable;

/**
 * The layout of the insurance certificate, provided by the module {@code mandate} (021 FR-020): a
 * sample document with invented data shows a letterhead before it is stored and proves that head
 * and foot fit. Head and foot depend only on name and letterhead, so a letterhead that fits the
 * sample fits every certificate. With a logo (022 FR-004, FR-005) the text of the head moves to the
 * right by its width, so the same check covers the logo.
 */
public interface CertificateLayout {

  /**
   * Creates a sample certificate with invented data.
   *
   * @param organisationName the name of the association
   * @param letterhead the letterhead to show
   * @param logo the logo of the certificate, or {@code null} for none
   * @return the PDF
   * @throws LetterheadTooLongException if head or foot do not fit
   * @throws LogoNotDrawableException if the logo cannot be drawn
   */
  byte[] sample(String organisationName, LetterheadValues letterhead, @Nullable LogoImage logo);
}
