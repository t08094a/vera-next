package de.vera.next.contribution.internal.web;

import de.vera.next.contribution.internal.Actor;
import de.vera.next.contribution.internal.ContributionHistory;
import de.vera.next.contribution.internal.ContributionService;
import de.vera.next.contribution.internal.ContributionSettings;
import de.vera.next.contribution.internal.ContributionSettingsInput;
import de.vera.next.contribution.internal.ContributionSettingsService;
import de.vera.next.contribution.internal.ContributionSettingsValidation;
import de.vera.next.contribution.internal.ContributionStore;
import de.vera.next.contribution.internal.CreditorReviews;
import de.vera.next.contribution.internal.ReauthenticationRequiredException;
import de.vera.next.contribution.internal.StoredSettings;
import de.vera.next.contribution.internal.web.ContributionRequests.ReviewInput;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.CacheControl;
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
 * Settings of the contribution collection for administrators (009 US3; FR-002 to FR-007, FR-011;
 * 027 US4). The filter chain lets only administrators with both factors through ({@code
 * /api/admin/**}).
 */
@ConditionalOnWebApplication
@RestController
@RequestMapping("/api/admin/contribution")
class AdminContributionController {

  private final ContributionSettingsService service;
  private final ContributionService contribution;
  private final ContributionStore store;
  private final CreditorReviews reviews;
  private final ContributionHistory history;

  /**
   * Creates the controller.
   *
   * @param service change of the settings
   * @param contribution confirmation of the creditor notice
   * @param store reading the settings
   * @param reviews the notice after a change of the creditor
   * @param history the change history
   */
  AdminContributionController(
      ContributionSettingsService service,
      ContributionService contribution,
      ContributionStore store,
      CreditorReviews reviews,
      ContributionHistory history) {
    this.service = service;
    this.contribution = contribution;
    this.store = store;
    this.reviews = reviews;
    this.history = history;
  }

  /**
   * Returns the settings with version, last change and the open notice.
   *
   * @return 200 with the settings; the defaults with version 0 before the first change
   */
  @GetMapping("/settings")
  ResponseEntity<Map<String, Object>> settings() {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(view(store.stored()));
  }

  /**
   * Replaces the settings.
   *
   * @param input the settings with the version read before
   * @param request the request
   * @return 200 with the stored settings
   */
  @PutMapping(path = "/settings", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Map<String, Object>> change(
      @RequestBody ContributionSettingsInput input, HttpServletRequest request) {
    ContributionSettings settings = ContributionSettingsValidation.forChange(input);
    long version = Objects.requireNonNull(input.version());
    boolean confirmed = Boolean.TRUE.equals(input.confirmCollectedYears());
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(view(service.change(settings, version, confirmed, request)));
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
   * Confirms that the administrator checked changed creditor details (009 FR-007).
   *
   * @param input the creditor version seen
   * @return 204; 409 {@code STALE_VERSION} if it changed again
   */
  @PostMapping(path = "/creditor-review", consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> review(@RequestBody ReviewInput input) {
    contribution.confirmCreditor(ContributionRequests.check(input));
    return ResponseEntity.noContent().build();
  }

  /**
   * Builds the view for the current administrator.
   *
   * @param stored the stored settings
   * @return the view
   */
  private Map<String, Object> view(StoredSettings stored) {
    return ContributionViews.settings(
        stored, reviews.pending(stored, Actor.currentAdministrator().id()));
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
    return ContributionProblems.reauthenticationRequired();
  }
}
