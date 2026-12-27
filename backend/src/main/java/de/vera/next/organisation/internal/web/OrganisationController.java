package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.LogoImage;
import de.vera.next.organisation.OrganisationDirectory;
import de.vera.next.organisation.SingleItemRuleValues;
import de.vera.next.organisation.internal.HandoverRulesPeriod;
import de.vera.next.organisation.internal.LogoUsage;
import de.vera.next.organisation.internal.OrganisationStore;
import de.vera.next.organisation.internal.SingleItemRulesPeriod;
import de.vera.next.organisation.internal.VatRateKind;
import de.vera.next.shared.ResourceNotAccessibleException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/**
 * Public details of the organisation without login (006 US2; FR-008, FR-009). Released for
 * everybody in the filter chain of {@code identity}; answers only name, short name, access contact
 * and the checksum and image of the program logo (022 FR-007). Also the VAT rates for trusted
 * persons (008 FR-012).
 */
@RestController
class OrganisationController {

  /** Time zone of the day on which a VAT rate applies. */
  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  private final OrganisationDirectory directory;
  private final OrganisationStore store;
  private final Clock clock;

  /**
   * Creates the controller.
   *
   * @param directory the organisation
   * @param store reading the VAT rates
   * @param clock the clock for today's date
   */
  OrganisationController(OrganisationDirectory directory, OrganisationStore store, Clock clock) {
    this.directory = directory;
    this.store = store;
    this.clock = clock;
  }

  /**
   * Returns the VAT rates for the conversion preview of a mandate (008 FR-005, FR-012). Under
   * {@code /api/**}, so only trusted persons with both factors; the rates are no personal data.
   * Only the rates whose period contains today in Europe/Berlin.
   *
   * @return the rates of today in the order of the administrator; empty if none applies
   */
  @GetMapping("/api/organisation/vat-rates")
  Map<String, Object> vatRates() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    return OrganisationViews.vatRates(VatRateKind.ratesOn(store.vatRates().kinds(), today));
  }

  /**
   * Returns the check limits for the mandate form and the closing of a version (013 FR-005), with
   * the days of today for the handover of the documents (033 FR-010).
   *
   * @return 200 with the limits
   */
  @GetMapping("/api/organisation/sum-limits")
  Map<String, Object> sumLimits() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    Map<String, Object> view = OrganisationViews.sumLimits(store.sumLimits());
    view.put(
        "documentsHandoverDays",
        HandoverRulesPeriod.daysOn(store.handoverRules().periods(), today));
    return view;
  }

  /**
   * Returns the rules for single items valid today, for the position form (019 FR-002, FR-014).
   *
   * @return 200 with the version of today in Europe/Berlin
   */
  @GetMapping("/api/organisation/single-item-rules")
  Map<String, Object> singleItemRules() {
    LocalDate today = LocalDate.now(clock.withZone(BERLIN));
    return OrganisationViews.singleItemRules(
        SingleItemRulesPeriod.on(store.singleItemRules().periods(), today)
            .orElse(SingleItemRuleValues.DEFAULT));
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
        .map(o -> {
          Map<String, Object> view = OrganisationViews.publicView(o);
          // Only the checksum, for the address of the image; no time or author (022 FR-007).
          store
              .logoChecksum(LogoUsage.PROGRAM)
              .ifPresent(checksum -> view.put("programLogo", checksum));
          return ResponseEntity.ok().cacheControl(revalidate).body(view);
        })
        .orElseGet(() -> ResponseEntity.noContent().cacheControl(revalidate).build());
  }

  /**
   * Returns the logo of the program surface without login (022 FR-007, FR-011): only as image,
   * revalidated by its checksum.
   *
   * @param request the request, for the revalidation
   * @return 200 with the image, 304, or 404 without logo
   */
  @GetMapping("/api/organisation/logo")
  ResponseEntity<byte[]> programLogo(WebRequest request) {
    String checksum =
        store.logoChecksum(LogoUsage.PROGRAM).orElseThrow(ResourceNotAccessibleException::new);
    ResponseEntity<byte[]> unchanged = LogoImages.notModified(checksum, request);
    if (unchanged != null) {
      return unchanged;
    }
    LogoImage logo = store.logo(LogoUsage.PROGRAM).image();
    if (logo == null) {
      throw new ResourceNotAccessibleException();
    }
    return LogoImages.answer(logo);
  }
}
