package de.vera.next.mandate.internal.transfer.web;

import de.vera.next.mandate.internal.transfer.ReauthenticationRequiredException;
import de.vera.next.shared.CorrelationIds;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Problem answers only the transfers have. */
@RestControllerAdvice(
    assignableTypes = {MandateTransferController.class, AbsenceTransferController.class})
class TransferProblems {

  /**
   * Answers a missing renewed login (049 FR-006).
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
