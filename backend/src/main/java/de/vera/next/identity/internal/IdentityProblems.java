package de.vera.next.identity.internal;

import de.vera.next.shared.CorrelationIds;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Problem answers of the login in the format of contracts/openapi.yaml: status, code and
 * correlation ID, never input values. Login failures always use the same code (FR-002).
 */
public final class IdentityProblems {

  /** Not instantiable; static helpers only. */
  private IdentityProblems() {}

  /**
   * Builds a problem answer for a controller.
   *
   * @param status the HTTP status
   * @param code the problem code
   * @return the answer
   */
  public static ResponseEntity<Map<String, Object>> answer(HttpStatus status, String code) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status.value());
    body.put("code", code);
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
  }

  /**
   * Writes a problem answer in a filter or handler outside Spring MVC.
   *
   * @param response the response
   * @param status the HTTP status
   * @param code the problem code; upper case letters and underscores only
   * @throws IOException if writing fails
   */
  static void write(HttpServletResponse response, HttpStatus status, String code)
      throws IOException {
    String correlationId = CorrelationIds.current();
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    String json =
        "{\"status\":"
            + status.value()
            + ",\"code\":\""
            + code
            + "\""
            + (correlationId == null ? "" : ",\"correlationId\":\"" + correlationId + "\"")
            + "}";
    response.getOutputStream().write(json.getBytes(StandardCharsets.US_ASCII));
  }
}
