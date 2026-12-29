package de.vera.next.annex.internal.document;

import de.vera.next.organisation.LogoImage;
import org.jspecify.annotations.Nullable;

/**
 * Everything a product information sheet shows (043 FR-001 to FR-007); no details of a member.
 *
 * @param sheet the checked texts
 * @param edition which version it is, for example „Fassung 2 vom 28.12.2026“
 * @param licenceNumber the licence number of the insurer, or {@code null} if unknown
 * @param logo the logo of the insurance certificate, or {@code null} without
 */
public record SheetContent(
    ProductSheet sheet, String edition, @Nullable String licenceNumber, @Nullable LogoImage logo) {

  /**
   * Hides texts and licence number.
   *
   * @return the version
   */
  @Override
  public String toString() {
    return "SheetContent[" + edition + "]";
  }
}
