package de.vera.next.retention.internal.web;

import de.vera.next.shared.CorrelationIds;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Problem answers of the retention administration in the format of contracts/openapi.yaml. */
final class RetentionProblems {

  /** Not instantiable. */
  private RetentionProblems() {}

  /**
   * Builds a problem answer.
   *
   * @param status the status
   * @param code the problem code
   * @return the answer
   */
  static ResponseEntity<Map<String, Object>> answer(HttpStatus status, String code) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status.value());
    body.put("code", code);
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
  }
}
