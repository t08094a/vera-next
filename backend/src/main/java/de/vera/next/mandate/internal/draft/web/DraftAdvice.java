package de.vera.next.mandate.internal.draft.web;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.internal.TrustedPersons;
import de.vera.next.mandate.internal.draft.DraftRejectedException;
import de.vera.next.mandate.internal.draft.DraftRejectionGate;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.UserId;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Answers a rejected save of a draft like other field errors (422 {@code VALIDATION_FAILED}), but
 * records {@code INPUT_REJECTED} at most once per account, form and hour (025 FR-010). No answer
 * contains a value.
 */
@RestControllerAdvice(assignableTypes = DraftController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class DraftAdvice {

  private static final Logger LOG = LoggerFactory.getLogger(DraftAdvice.class);

  private final DraftRejectionGate gate;
  private final TrustedPersons trustedPersons;
  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the advice.
   *
   * @param gate when to record a rejection
   * @param trustedPersons the logged in trusted person
   * @param events log of security events
   * @param clock time source
   */
  DraftAdvice(
      DraftRejectionGate gate,
      TrustedPersons trustedPersons,
      SecurityEventLog events,
      Clock clock) {
    this.gate = gate;
    this.trustedPersons = trustedPersons;
    this.events = events;
    this.clock = clock;
  }

  /**
   * A save failed the technical check.
   *
   * @param rejected the rejection with field errors
   * @param request the request, for the source address
   * @return 422 with field errors
   */
  @ExceptionHandler(DraftRejectedException.class)
  ResponseEntity<Map<String, Object>> rejected(
      DraftRejectedException rejected, HttpServletRequest request) {
    Instant now = clock.instant();
    UserId account = trustedPersons.current();
    if (gate.shouldRecord(account, rejected.form(), now)) {
      try {
        events.record(
            new SecurityEvent(
                now,
                SecurityEventType.INPUT_REJECTED,
                account,
                request.getRemoteAddr(),
                CorrelationIds.current(),
                List.of(),
                null));
      } catch (SecurityEventNotRecordedException e) {
        LOG.warn("draft_rejection_not_recorded correlationId={}", CorrelationIds.current());
      }
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", HttpStatus.UNPROCESSABLE_CONTENT.value());
    body.put("code", "VALIDATION_FAILED");
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    body.put(
        "errors",
        rejected.errors().stream().map(e -> Map.of("field", e.field(), "code", e.code())).toList());
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(body);
  }
}
