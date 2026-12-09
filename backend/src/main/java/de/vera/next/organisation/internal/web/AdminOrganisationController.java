package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.OrganisationHistory;
import de.vera.next.organisation.internal.OrganisationInput;
import de.vera.next.organisation.internal.OrganisationService;
import de.vera.next.organisation.internal.OrganisationService.ReauthenticationRequiredException;
import de.vera.next.organisation.internal.OrganisationStore;
import de.vera.next.organisation.internal.OrganisationValidation;
import de.vera.next.shared.CorrelationIds;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration of the organisation (006 US1, US3; contracts/openapi.yaml). The filter chain lets
 * only administrators with both factors through ({@code /api/admin/**}, FR-002); the service checks
 * the renewed login. Input is checked here, at the module boundary, before any business logic.
 */
@RestController
@RequestMapping("/api/admin/organisation")
class AdminOrganisationController {

  private final OrganisationService service;
  private final OrganisationStore store;
  private final OrganisationHistory history;

  /**
   * Creates the controller.
   *
   * @param service creation and change
   * @param store reading the organisation
   * @param history reading the change history
   */
  AdminOrganisationController(
      OrganisationService service, OrganisationStore store, OrganisationHistory history) {
    this.service = service;
    this.store = store;
    this.history = history;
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
        .map(o -> ResponseEntity.ok(OrganisationViews.adminView(o)))
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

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
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(OrganisationViews.adminView(service.create(details, request)));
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
    return ResponseEntity.ok(
        OrganisationViews.adminView(service.change(details, version, request)));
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
   * Answers a missing renewed login.
   *
   * @param refused the refusal
   * @return 403 {@code REAUTHENTICATION_REQUIRED}
   */
  @ExceptionHandler(ReauthenticationRequiredException.class)
  ResponseEntity<Map<String, Object>> reauthenticationRequired(
      ReauthenticationRequiredException refused) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", HttpStatus.FORBIDDEN.value());
    body.put("code", "REAUTHENTICATION_REQUIRED");
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(HttpStatus.FORBIDDEN)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }
}
