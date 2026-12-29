package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.AcquirerTerminationRulesInput;
import de.vera.next.organisation.internal.AcquirerTerminationRulesPeriod;
import de.vera.next.organisation.internal.AcquirerTerminationRulesValidation;
import de.vera.next.organisation.internal.Administrator;
import de.vera.next.organisation.internal.ClearanceLimitValidation;
import de.vera.next.organisation.internal.HandoverRulesInput;
import de.vera.next.organisation.internal.HandoverRulesPeriod;
import de.vera.next.organisation.internal.HandoverRulesValidation;
import de.vera.next.organisation.internal.LetterheadInput;
import de.vera.next.organisation.internal.LetterheadValidation;
import de.vera.next.organisation.internal.LogoService;
import de.vera.next.organisation.internal.OrganisationHistory;
import de.vera.next.organisation.internal.OrganisationInput;
import de.vera.next.organisation.internal.OrganisationReviews;
import de.vera.next.organisation.internal.OrganisationService;
import de.vera.next.organisation.internal.OrganisationStore;
import de.vera.next.organisation.internal.OrganisationStore.StoredOrganisation;
import de.vera.next.organisation.internal.OrganisationValidation;
import de.vera.next.organisation.internal.SingleItemRulesInput;
import de.vera.next.organisation.internal.SingleItemRulesPeriod;
import de.vera.next.organisation.internal.SingleItemRulesValidation;
import de.vera.next.organisation.internal.SumLimitsInput;
import de.vera.next.organisation.internal.SumReviewRulesInput;
import de.vera.next.organisation.internal.SumReviewRulesPeriod;
import de.vera.next.organisation.internal.SumReviewRulesValidation;
import de.vera.next.organisation.internal.VatRateKind;
import de.vera.next.organisation.internal.VatRateValidation;
import de.vera.next.organisation.internal.VatRatesInput;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.ValidationFailedException;
import de.vera.next.shared.ValidationFailedException.FieldError;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration of the organisation (006 US1, US3; contracts/openapi.yaml) and of the VAT rates
 * for the conversion of "optierend" mandates (008 FR-012). The filter chain lets only
 * administrators with both factors through ({@code /api/admin/**}, FR-002); the service checks the
 * renewed login. Input is checked here, at the module boundary, before any business logic.
 */
@RestController
@RequestMapping("/api/admin/organisation")
class AdminOrganisationController {

  private final OrganisationService service;
  private final OrganisationStore store;
  private final OrganisationHistory history;
  private final OrganisationReviews reviews;
  private final LogoService logos;

  /**
   * Creates the controller.
   *
   * @param service creation and change
   * @param store reading the organisation
   * @param history reading the change history
   * @param reviews the notice to the other administrators after a change (R-19)
   * @param logos the check of a selected logo for the sample (022)
   */
  AdminOrganisationController(
      OrganisationService service,
      OrganisationStore store,
      OrganisationHistory history,
      OrganisationReviews reviews,
      LogoService logos) {
    this.service = service;
    this.store = store;
    this.history = history;
    this.reviews = reviews;
    this.logos = logos;
  }

  /**
   * Returns the organisation with version and last change.
   *
   * @return 200 with the organisation, 204 without
   */
  @GetMapping
  ResponseEntity<Map<String, Object>> current() {
    return store
        .stored()
        .map(o -> ResponseEntity.ok(view(o)))
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Confirms that the administrator checked the details after a change by someone else (R-19).
   *
   * @param confirmation the version the administrator saw
   * @return 204; 404 without organisation; 409 {@code STALE_VERSION} if it changed again
   */
  @PostMapping(path = "/review", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> review(@RequestBody ReviewConfirmation confirmation) {
    if (confirmation.version() == null || confirmation.version() < 0) {
      throw new ValidationFailedException(
          List.of(new ValidationFailedException.FieldError("version", "REQUIRED")));
    }
    StoredOrganisation organisation =
        store.stored().orElseThrow(() -> new ResourceNotAccessibleException());
    if (organisation.version() != confirmation.version()) {
      throw new StateConflictException("STALE_VERSION");
    }
    reviews.confirm(Administrator.current().id(), organisation.version());
    return ResponseEntity.noContent().build();
  }

  /**
   * Builds the view of the current administrator, with the notice after a change.
   *
   * @param organisation the organisation
   * @return the view
   */
  private Map<String, Object> view(StoredOrganisation organisation) {
    Map<String, Object> view = OrganisationViews.adminView(organisation);
    view.put("reviewPending", reviews.pending(organisation, Administrator.current().id()));
    return view;
  }

  /**
   * Body of the confirmation.
   *
   * @param version the version the administrator saw
   */
  record ReviewConfirmation(@Nullable Long version) {}

  /**
   * Creates the organisation (US1).
   *
   * @param input the input
   * @param request the request
   * @return 201 with the organisation
   */
  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Map<String, Object>> create(
      @RequestBody OrganisationInput input, HttpServletRequest request) {
    OrganisationValidation.ValidDetails details = OrganisationValidation.forCreation(input);
    return ResponseEntity.status(HttpStatus.CREATED).body(view(service.create(details, request)));
  }

  /**
   * Changes the organisation (US3).
   *
   * @param input the input with the version
   * @param request the request
   * @return 200 with the organisation
   */
  @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Map<String, Object>> change(
      @RequestBody OrganisationInput input, HttpServletRequest request) {
    OrganisationValidation.ValidDetails details = OrganisationValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return ResponseEntity.ok(view(service.change(details, version, request)));
  }

  /**
   * Lists the change history.
   *
   * @return the newest entries
   */
  @GetMapping("/history")
  List<Map<String, Object>> history() {
    return history.newest();
  }

  /**
   * Returns all kinds of VAT rates with their periods, version and last change (008 FR-012).
   *
   * @return 200 with the rates; the legal defaults with version 0 until rates are stored
   */
  @GetMapping("/vat-rates")
  Map<String, Object> vatRates() {
    return OrganisationViews.adminVatRates(store.vatRates());
  }

  /**
   * Replaces the VAT rates (008 FR-012, FR-013).
   *
   * @param input the rates with the version read before
   * @param request the request
   * @return 200 with the stored rates
   */
  @PutMapping(path = "/vat-rates", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeVatRates(@RequestBody VatRatesInput input, HttpServletRequest request) {
    List<VatRateKind> kinds = VatRateValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminVatRates(service.changeVatRates(kinds, version, request));
  }

  /**
   * Returns the rules for single items with all periods, version and last change (019 FR-014).
   *
   * @return 200 with the rules; the default from 01.01.1900 with version 0 until they are changed
   */
  @GetMapping("/single-item-rules")
  Map<String, Object> singleItemRules() {
    return OrganisationViews.adminSingleItemRules(store.singleItemRules());
  }

  /**
   * Replaces the rules for single items (019 FR-014, FR-015).
   *
   * @param input the periods with the version read before
   * @param request the request
   * @return 200 with the stored rules
   */
  @PutMapping(path = "/single-item-rules", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeSingleItemRules(
      @RequestBody SingleItemRulesInput input, HttpServletRequest request) {
    List<SingleItemRulesPeriod> periods = SingleItemRulesValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminSingleItemRules(
        service.changeSingleItemRules(periods, version, request));
  }

  /**
   * Returns the rule for the handover of the documents with all entries, version and last change
   * (033 FR-010).
   *
   * @return 200 with the rule; 20 days from 01.01.1900 with version 0 until it is changed
   */
  @GetMapping("/handover-rules")
  Map<String, Object> handoverRules() {
    return OrganisationViews.adminHandoverRules(store.handoverRules());
  }

  /**
   * Replaces the rule for the handover of the documents (033 FR-010).
   *
   * @param input the entries with the version read before
   * @param request the request
   * @return 200 with the stored rule
   */
  @PutMapping(path = "/handover-rules", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeHandoverRules(
      @RequestBody HandoverRulesInput input, HttpServletRequest request) {
    List<HandoverRulesPeriod> periods = HandoverRulesValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminHandoverRules(
        service.changeHandoverRules(periods, version, request));
  }

  /**
   * Returns the rule for the review of the insured sums with all entries, version and last change
   * (040 FR-010).
   *
   * @return 200 with the rule; 3 years and 20 percent with version 0 until it is changed
   */
  @GetMapping("/review-rules")
  Map<String, Object> sumReviewRules() {
    return OrganisationViews.adminSumReviewRules(store.sumReviewRules());
  }

  /**
   * Replaces the rule for the review of the insured sums (040 FR-010).
   *
   * @param input the entries with the version read before
   * @param request the request
   * @return 200 with the stored rule
   */
  @PutMapping(path = "/review-rules", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeSumReviewRules(
      @RequestBody SumReviewRulesInput input, HttpServletRequest request) {
    List<SumReviewRulesPeriod> periods = SumReviewRulesValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminSumReviewRules(
        service.changeSumReviewRules(periods, version, request));
  }

  /**
   * Returns the period for the termination by the acquirer with all entries, version and last
   * change (042 FR-018).
   *
   * @return 200 with the rule; 1 month from 01.01.1900 with version 0 until it is changed
   */
  @GetMapping("/acquirer-termination-rules")
  Map<String, Object> acquirerTerminationRules() {
    return OrganisationViews.adminAcquirerTerminationRules(store.acquirerTerminationRules());
  }

  /**
   * Replaces the period for the termination by the acquirer (042 FR-018).
   *
   * @param input the entries with the version read before
   * @param request the request
   * @return 200 with the stored rule
   */
  @PutMapping(path = "/acquirer-termination-rules", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeAcquirerTerminationRules(
      @RequestBody AcquirerTerminationRulesInput input, HttpServletRequest request) {
    List<AcquirerTerminationRulesPeriod> periods =
        AcquirerTerminationRulesValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminAcquirerTerminationRules(
        service.changeAcquirerTerminationRules(periods, version, request));
  }

  /**
   * Returns the highest share of the clearance costs with version and last change (013 FR-010).
   *
   * @return 200 with the share; 15 % with version 0 until it is changed
   */
  @GetMapping("/sum-limits")
  Map<String, Object> sumLimits() {
    return OrganisationViews.adminSumLimits(store.sumLimits());
  }

  /**
   * Changes the highest share of the clearance costs (013 FR-010, FR-011).
   *
   * @param input the share with the version read before
   * @param request the request
   * @return 200 with the stored share
   */
  @PutMapping(path = "/sum-limits", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeSumLimits(
      @RequestBody SumLimitsInput input, HttpServletRequest request) {
    ClearanceLimitValidation.SumLimits limits = ClearanceLimitValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminSumLimits(service.changeSumLimits(limits, version, request));
  }

  /**
   * Reads the letterhead and fixed texts of the insurance certificate (021 FR-011).
   *
   * @return 200 with the letterhead, version and last change
   */
  @GetMapping("/letterhead")
  Map<String, Object> letterhead() {
    return OrganisationViews.adminLetterhead(store.letterhead());
  }

  /**
   * Changes the letterhead and fixed texts of the insurance certificate (021 FR-011).
   *
   * @param input the values with the version read before
   * @param request the request
   * @return 200 with the stored letterhead
   */
  @PutMapping(path = "/letterhead", consumes = MediaType.APPLICATION_JSON_VALUE)
  Map<String, Object> changeLetterhead(
      @RequestBody LetterheadInput input, HttpServletRequest request) {
    de.vera.next.organisation.LetterheadValues values = LetterheadValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    return OrganisationViews.adminLetterhead(service.changeLetterhead(values, version, request));
  }

  /**
   * A sample certificate with invented data and the entered letterhead, before it is stored (021
   * FR-020), optionally with the selected logo (022 FR-004); nothing is stored.
   *
   * @param input the entered values
   * @return 200 with the PDF as attachment, never cached
   */
  @PostMapping(
      path = "/letterhead/sample",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_PDF_VALUE)
  ResponseEntity<byte[]> sampleDocument(@RequestBody LetterheadSampleInput input) {
    Administrator.current();
    de.vera.next.organisation.LetterheadValues values =
        LetterheadValidation.forChange(input.letterhead());
    de.vera.next.organisation.LogoImage selected = selectedLogo(input.certificateLogo());
    return ResponseEntity.ok()
        .contentType(MediaType.APPLICATION_PDF)
        .header(
            org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
            org.springframework.http.ContentDisposition.attachment()
                .filename("Probedokument-Versicherungsschein.pdf")
                .build()
                .toString())
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .body(service.sampleDocument(values, selected));
  }

  /**
   * Checks the selected logo of the sample like an upload (022 FR-004, FR-012).
   *
   * @param selected the selected logo, or {@code null}
   * @return the checked logo, or {@code null} for the stored one
   */
  private de.vera.next.organisation.@Nullable LogoImage selectedLogo(
      LetterheadSampleInput.@Nullable SelectedLogo selected) {
    if (selected == null) {
      return null;
    }
    de.vera.next.organisation.LogoImage.Type type;
    try {
      type =
          de.vera.next.organisation.LogoImage.Type.valueOf(Objects.requireNonNull(selected.type()));
    } catch (IllegalArgumentException | NullPointerException unknown) {
      throw new ValidationFailedException(
          List.of(new FieldError("certificateLogo", "UNSUPPORTED_TYPE")));
    }
    byte[] content;
    try {
      content = Base64.getDecoder().decode(Objects.requireNonNull(selected.content()));
    } catch (IllegalArgumentException | NullPointerException malformed) {
      throw new ValidationFailedException(List.of(new FieldError("certificateLogo", "UNREADABLE")));
    }
    return logos.checkSelected(type, content);
  }
}
