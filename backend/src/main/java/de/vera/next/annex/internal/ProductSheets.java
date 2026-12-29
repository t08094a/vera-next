package de.vera.next.annex.internal;

import de.vera.next.annex.internal.document.ProductSheet;
import de.vera.next.annex.internal.document.SheetContent;
import de.vera.next.annex.internal.document.SheetDocument;
import de.vera.next.organisation.InsurerLicence;
import de.vera.next.organisation.OrganisationLogo;
import org.springframework.stereotype.Component;

/**
 * Prints product information sheets with the logo and the licence number stored today (043 FR-003,
 * FR-021).
 */
@Component
class ProductSheets {

  /** Takes more room than any licence number (research R7). */
  private static final String WIDEST_LICENCE = "W".repeat(InsurerLicence.MAX_LENGTH);

  private final SheetDocument document;
  private final OrganisationLogo logo;
  private final InsurerLicence licence;

  /**
   * Creates the component.
   *
   * @param document the layout
   * @param logo the logo of the insurance certificate
   * @param licence the licence number
   */
  ProductSheets(SheetDocument document, OrganisationLogo logo, InsurerLicence licence) {
    this.document = document;
    this.logo = logo;
    this.licence = licence;
  }

  /**
   * Creates a sheet.
   *
   * @param sheet the checked texts
   * @param edition stands in the footer, for example „Fassung 2 vom 28.12.2026“
   * @return the PDF
   */
  byte[] create(ProductSheet sheet, String edition) {
    return document.create(
        new SheetContent(
            sheet, edition, licence.number().orElse(null), logo.certificate().orElse(null)));
  }

  /**
   * Whether a sheet has more pages than allowed (FR-012, Art. 3), also after a later change of the
   * licence number or the logo.
   *
   * @param sheet the checked texts
   * @return {@code true} if it is too long
   */
  boolean tooManyPages(ProductSheet sheet) {
    return document.pages(new SheetContent(sheet, "", WIDEST_LICENCE, null))
        > SheetDocument.MAX_PAGES;
  }
}
