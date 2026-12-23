package de.vera.next.trustedperson.internal.web;

import de.vera.next.shared.CorrelationIds;
import de.vera.next.trustedperson.internal.ReauthenticationRequiredException;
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
 * Answers a change of the bank account without renewed login with 403 {@code
 * REAUTHENTICATION_REQUIRED} (023 FR-006), before the general handler of runtime exceptions.
 */
@RestControllerAdvice(assignableTypes = TrustedPersonDetailsController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class DetailsReauthenticationAdvice {

  /**
   * Answers the refusal.
   *
   * @param refused the refusal
   * @return 403 with the code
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
