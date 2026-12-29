package de.vera.next.organisation.internal.web;

import de.vera.next.organisation.internal.OrganisationService.ReauthenticationRequiredException;
import de.vera.next.shared.CorrelationIds;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Answers a missing renewed login of an administrator (006 US3, 022 FR-001) for the controllers of
 * the administration of the organisation, its settings and logos. Ordered first, so that the
 * general handler of {@code ProblemResponses} for any exception never answers with 500 instead
 * (code review 022).
 */
@RestControllerAdvice(
    assignableTypes = {
      AdminOrganisationController.class,
      LogoController.class,
      LegacyImportSettingController.class,
      FaqController.class,
      LicenceNumberController.class
    })
@Order(Ordered.HIGHEST_PRECEDENCE)
class ReauthenticationAdvice {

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
