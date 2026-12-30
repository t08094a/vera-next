package de.vera.next.web.internal;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mongodb.MongoBulkWriteException;
import com.mongodb.MongoException;
import com.mongodb.bulk.BulkWriteError;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.CorrelationIds;
import de.vera.next.shared.RequestOrigin;
import de.vera.next.shared.ResourceNotAccessibleException;
import de.vera.next.shared.StateConflictException;
import de.vera.next.shared.UsageLimitExceededException;
import de.vera.next.shared.ValidationFailedException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Error answers of all endpoints as {@code application/problem+json} (FR-031, research R10, R11,
 * contracts/openapi.yaml: Problem).
 *
 * <p>An answer contains status, code, correlation ID and, for field errors, field and code. It
 * never contains input values, exception messages or internal details. Logs name only the class of
 * an unexpected exception and the correlation ID, because messages of input and database errors may
 * contain values. Rejected inputs are recorded as security event {@code INPUT_REJECTED}.
 */
@RestControllerAdvice
class ProblemResponses {

  /** Media type of problem answers. */
  static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

  private static final Logger LOG = LoggerFactory.getLogger(ProblemResponses.class);

  /** Generic field error codes for Bean Validation constraints. */
  private static final Map<String, String> CONSTRAINT_CODES =
      Map.ofEntries(
          Map.entry("NotNull", "REQUIRED"),
          Map.entry("NotBlank", "REQUIRED"),
          Map.entry("NotEmpty", "REQUIRED"),
          Map.entry("Size", "LENGTH"),
          Map.entry("Pattern", "FORMAT"),
          Map.entry("Email", "FORMAT"),
          Map.entry("Min", "RANGE"),
          Map.entry("Max", "RANGE"),
          Map.entry("DecimalMin", "RANGE"),
          Map.entry("DecimalMax", "RANGE"),
          Map.entry("Digits", "RANGE"),
          Map.entry("Positive", "RANGE"),
          Map.entry("PositiveOrZero", "RANGE"),
          Map.entry("Past", "DATE_RANGE"),
          Map.entry("PastOrPresent", "DATE_RANGE"),
          Map.entry("Future", "DATE_RANGE"),
          Map.entry("FutureOrPresent", "DATE_RANGE"));

  private final SecurityEventLog events;
  private final Clock clock;

  /**
   * Creates the handler.
   *
   * @param events log of security events
   * @param clock time source
   */
  ProblemResponses(SecurityEventLog events, Clock clock) {
    this.events = events;
    this.clock = clock;
  }

  /**
   * Field errors of the business validation (contracts/openapi.yaml: Invalid).
   *
   * @param failure the failure
   * @return 422 with field errors
   */
  @ExceptionHandler(ValidationFailedException.class)
  ResponseEntity<Problem> validationFailed(ValidationFailedException failure) {
    inputRejected();
    return answer(
        HttpStatus.UNPROCESSABLE_CONTENT,
        "VALIDATION_FAILED",
        failure.errors().stream().map(e -> new FieldProblem(e.field(), e.code())).toList());
  }

  /**
   * Field errors of Bean Validation on request bodies.
   *
   * @param failure the failure
   * @return 400 with field errors
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Problem> beanValidationFailed(MethodArgumentNotValidException failure) {
    inputRejected();
    List<FieldProblem> errors =
        failure.getBindingResult().getFieldErrors().stream()
            .map(e -> new FieldProblem(e.getField(), constraintCode(e)))
            .toList();
    return answer(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", errors);
  }

  /**
   * Bodies that are not exactly valid JSON of the expected type, or too large.
   *
   * @param failure the failure
   * @return 400 without details, or 413 if the body was too large
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<Problem> notReadable(HttpMessageNotReadableException failure) {
    if (causedByTooLarge(failure)) {
      return answer(HttpStatus.CONTENT_TOO_LARGE, "PAYLOAD_TOO_LARGE", null);
    }
    inputRejected();
    return answer(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", null);
  }

  /**
   * A multipart body larger than the container accepts (044 FR-035).
   *
   * @param tooLarge the failure
   * @return 413
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<Problem> uploadTooLarge(MaxUploadSizeExceededException tooLarge) {
    return answer(HttpStatus.CONTENT_TOO_LARGE, "PAYLOAD_TOO_LARGE", null);
  }

  /**
   * Missing, wrongly typed or out-of-range request parameters, missing or malformed parts of a
   * multipart body.
   *
   * @param failure the failure
   * @return 400 without details
   */
  @ExceptionHandler({
    MissingServletRequestParameterException.class,
    MethodArgumentTypeMismatchException.class,
    HandlerMethodValidationException.class,
    MissingServletRequestPartException.class,
    MultipartException.class
  })
  ResponseEntity<Problem> badParameter(Exception failure) {
    inputRejected();
    return answer(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", null);
  }

  /**
   * Foreign, unknown or deleted resources and unknown paths, all answered identically (FR-013).
   *
   * @param failure the failure
   * @return 404
   */
  @ExceptionHandler({ResourceNotAccessibleException.class, NoResourceFoundException.class})
  ResponseEntity<Problem> notFound(Exception failure) {
    return answer(HttpStatus.NOT_FOUND, "NOT_FOUND", null);
  }

  /**
   * Conflicts with the current state.
   *
   * @param conflict the conflict
   * @return 409 with the conflict code
   */
  @ExceptionHandler(StateConflictException.class)
  ResponseEntity<Problem> conflict(StateConflictException conflict) {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .contentType(PROBLEM)
        .body(
            new Problem(
                HttpStatus.CONFLICT.value(),
                conflict.code(),
                CorrelationIds.current(),
                conflict.mandateId(),
                null));
  }

  /**
   * Access denied by a check in a service, after the filter chain let the request through
   * (deny-by-default, Constitution I).
   *
   * @param denied the exception
   * @return 403
   */
  @ExceptionHandler(AccessDeniedException.class)
  ResponseEntity<Problem> accessDenied(AccessDeniedException denied) {
    record(SecurityEventType.ACCESS_DENIED);
    return answer(HttpStatus.FORBIDDEN, "FORBIDDEN", null);
  }

  /**
   * Exhausted usage limit (FR-056); the limiter has recorded the event.
   *
   * @param exceeded the exception
   * @return 429
   */
  @ExceptionHandler(UsageLimitExceededException.class)
  ResponseEntity<Problem> usageLimit(UsageLimitExceededException exceeded) {
    return answer(HttpStatus.TOO_MANY_REQUESTS, "USAGE_LIMIT_EXCEEDED", null);
  }

  /**
   * A required security event could not be stored, so no data is returned (FR-045).
   *
   * @param failure the failure
   * @return 503
   */
  @ExceptionHandler(SecurityEventNotRecordedException.class)
  ResponseEntity<Problem> eventNotRecorded(SecurityEventNotRecordedException failure) {
    LOG.error(
        "security_event_required correlationId={} cause={}",
        CorrelationIds.current(),
        failure.getClass().getSimpleName());
    return answer(HttpStatus.SERVICE_UNAVAILABLE, "SECURITY_EVENT_NOT_RECORDED", null);
  }

  /**
   * Wrong HTTP method.
   *
   * @param failure the failure
   * @return 405
   */
  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  ResponseEntity<Problem> methodNotAllowed(HttpRequestMethodNotSupportedException failure) {
    return answer(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", null);
  }

  /**
   * Unsupported request media type.
   *
   * @param failure the failure
   * @return 415
   */
  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  ResponseEntity<Problem> unsupportedMediaType(HttpMediaTypeNotSupportedException failure) {
    inputRejected();
    return answer(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", null);
  }

  /**
   * No acceptable answer format.
   *
   * @param failure the failure
   * @return 406
   */
  @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
  ResponseEntity<Problem> notAcceptable(HttpMediaTypeNotAcceptableException failure) {
    return answer(HttpStatus.NOT_ACCEPTABLE, "NOT_ACCEPTABLE", null);
  }

  /**
   * Any other failure: logged with class, cause chain and correlation ID, answered without details.
   * Messages are never logged, because they may contain stored values (R11).
   *
   * @param failure the failure
   * @return 500
   */
  @ExceptionHandler(Exception.class)
  ResponseEntity<Problem> unexpected(Exception failure) {
    LOG.error(
        "unexpected_error correlationId={} exception={} causes={}",
        CorrelationIds.current(),
        failure.getClass().getName(),
        causes(failure));
    return answer(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", null);
  }

  /**
   * Describes the chain of a failure without messages: class names, and for database errors the
   * error code and labels, so a failure can be diagnosed from the log (for example a write conflict
   * that was not retried).
   *
   * @param failure the failure
   * @return the chain, outermost first, separated by {@code " < "}
   */
  static String causes(Throwable failure) {
    StringJoiner chain = new StringJoiner(" < ");
    Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    for (Throwable cause = failure; cause != null && seen.add(cause); cause = cause.getCause()) {
      chain.add(describe(cause));
    }
    return chain.toString();
  }

  /**
   * Describes one link of the chain.
   *
   * @param cause the link
   * @return class name, for database errors with code, write error codes and labels
   */
  private static String describe(Throwable cause) {
    if (!(cause instanceof MongoException mongo)) {
      return cause.getClass().getName();
    }
    StringBuilder text =
        new StringBuilder(cause.getClass().getName()).append("[code=").append(mongo.getCode());
    if (mongo instanceof MongoBulkWriteException bulk) {
      text.append(", writeErrors=")
          .append(bulk.getWriteErrors().stream().map(BulkWriteError::getCode).toList());
    }
    return text.append(", labels=")
        .append(new TreeSet<>(mongo.getErrorLabels()))
        .append(']')
        .toString();
  }

  /**
   * Writes a problem answer outside Spring MVC, for filters that reject a request early.
   *
   * @param response the response
   * @param status the HTTP status
   * @param code the problem code; must not contain quotes
   * @throws IOException if writing fails
   */
  static void writeDirectly(HttpServletResponse response, HttpStatus status, String code)
      throws IOException {
    String correlationId = CorrelationIds.current();
    response.setStatus(status.value());
    response.setContentType(PROBLEM.toString());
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

  /**
   * Builds the answer.
   *
   * @param status HTTP status
   * @param code problem code
   * @param errors field errors, or null
   * @return the answer
   */
  private static ResponseEntity<Problem> answer(
      HttpStatus status, String code, @Nullable List<FieldProblem> errors) {
    return ResponseEntity.status(status)
        .contentType(PROBLEM)
        .body(new Problem(status.value(), code, CorrelationIds.current(), null, errors));
  }

  /** Records a rejected input; a failure to record does not change the answer. */
  private void inputRejected() {
    record(SecurityEventType.INPUT_REJECTED);
  }

  /**
   * Records a security event of a rejection; a failure to record does not change the answer.
   *
   * @param type the event type
   */
  private void record(SecurityEventType type) {
    try {
      events.record(
          new SecurityEvent(
              clock.instant(),
              type,
              RequestOrigin.user(),
              RequestOrigin.sourceAddress(),
              CorrelationIds.current(),
              List.of(),
              null));
    } catch (SecurityEventNotRecordedException e) {
      LOG.warn("rejection_not_recorded type={} correlationId={}", type, CorrelationIds.current());
    }
  }

  /**
   * Maps a Bean Validation constraint to a generic field error code.
   *
   * @param error the field error
   * @return the code, {@code INVALID} if the constraint is not listed
   */
  private static String constraintCode(FieldError error) {
    String constraint = error.getCode();
    return constraint == null ? "INVALID" : CONSTRAINT_CODES.getOrDefault(constraint, "INVALID");
  }

  /**
   * Tells whether reading stopped because the body was too large.
   *
   * @param failure the failure
   * @return true if {@link RequestTooLargeException} is in the cause chain
   */
  private static boolean causedByTooLarge(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof RequestTooLargeException) {
        return true;
      }
    }
    return false;
  }

  /**
   * Problem answer of contracts/openapi.yaml.
   *
   * @param status HTTP status
   * @param code problem code
   * @param correlationId ID of the request
   * @param mandateId mandate a conflict refers to, only for some conflicts
   * @param errors field errors, only for validation failures
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  record Problem(
      int status,
      String code,
      @Nullable String correlationId,
      @Nullable String mandateId,
      @Nullable List<FieldProblem> errors) {}

  /**
   * One rejected field.
   *
   * @param field path of the field
   * @param code error code
   */
  record FieldProblem(String field, String code) {}
}
