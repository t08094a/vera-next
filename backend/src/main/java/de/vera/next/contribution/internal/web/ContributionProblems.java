package de.vera.next.contribution.internal.web;

import de.vera.next.shared.CorrelationIds;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Problem answers of the contribution module. */
final class ContributionProblems {

  /** Utility class. */
  private ContributionProblems() {}

  /**
   * Answers a missing renewed login.
   *
   * @return 403 {@code REAUTHENTICATION_REQUIRED}
   */
  static ResponseEntity<Map<String, Object>> reauthenticationRequired() {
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
