package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.internal.OrganisationStore;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public details of the organisation without login (006 US2; FR-008, FR-009). Released for
 * everybody in the filter chain of {@code identity}; answers only name, short name and access
 * contact. Also the VAT rates for trusted persons (008 FR-012).
 */
@RestController
class OrganisationController {

  private final OrganisationDirectory directory;
  private final OrganisationStore store;

  /**
   * Creates the controller.
   *
   * @param directory the organisation
   * @param store reading the VAT rates
   */
  OrganisationController(OrganisationDirectory directory, OrganisationStore store) {
    this.directory = directory;
    this.store = store;
  }

  /**
   * Returns the VAT rates for the conversion preview of a mandate (008 FR-005, FR-012). Under
   * {@code /api/**}, so only trusted persons with both factors; the rates are no personal data.
   *
   * @return the rates in the order of the administrator
   */
  @GetMapping("/api/organisation/vat-rates")
  Map<String, Object> vatRates() {
    return OrganisationViews.vatRates(store.vatRates().rates());
  }

  /**
   * Returns the public details.
   *
   * @return 200 with the details, 204 without organisation; always revalidated (FR-014)
   */
  @GetMapping("/api/organisation")
  ResponseEntity<Map<String, Object>> current() {
    CacheControl revalidate = CacheControl.noCache();
    return directory
        .current()
        .map(
            o -> ResponseEntity.ok().cacheControl(revalidate).body(OrganisationViews.publicView(o)))
        .orElseGet(() -> ResponseEntity.noContent().cacheControl(revalidate).build());
  }
}
