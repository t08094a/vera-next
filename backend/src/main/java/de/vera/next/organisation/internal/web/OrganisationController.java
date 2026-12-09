package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.OrganisationDirectory;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public details of the organisation without login (006 US2; FR-008, FR-009). Released for
 * everybody in the filter chain of {@code identity}; answers only name, short name and access
 * contact.
 */
@RestController
class OrganisationController {

  private final OrganisationDirectory directory;

  /**
   * Creates the controller.
   *
   * @param directory the organisation
   */
  OrganisationController(OrganisationDirectory directory) {
    this.directory = directory;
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
