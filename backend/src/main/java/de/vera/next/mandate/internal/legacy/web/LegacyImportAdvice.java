package de.vera.next.mandate.internal.legacy.web;

import de.vera.next.mandate.internal.legacy.LegacyImportDisabledException;
import de.vera.next.mandate.internal.legacy.LegacyPackageRejectedException;
import de.vera.next.shared.CorrelationIds;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Answers of the import from the old system (024 contracts/api.md), before the general handler of
 * runtime exceptions: switched off, package rejected, upload too large or malformed. No answer
 * names a content or a file name.
 */
@RestControllerAdvice(assignableTypes = LegacyImportController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
class LegacyImportAdvice {

  /**
   * The import is switched off.
   *
   * @param disabled the refusal
   * @return 403 {@code IMPORT_DISABLED}
   */
  @ExceptionHandler(LegacyImportDisabledException.class)
  ResponseEntity<Map<String, Object>> disabled(LegacyImportDisabledException disabled) {
    return answer(HttpStatus.FORBIDDEN, "IMPORT_DISABLED", null);
  }

  /**
   * The package was rejected as a whole.
   *
   * @param rejected the refusal with its reason
   * @return 422 {@code PACKAGE_REJECTED} with the reason
   */
  @ExceptionHandler(LegacyPackageRejectedException.class)
  ResponseEntity<Map<String, Object>> rejected(LegacyPackageRejectedException rejected) {
    return answer(HttpStatus.UNPROCESSABLE_CONTENT, "PACKAGE_REJECTED", rejected.reason());
  }

  /**
   * The upload is larger than 25 MB.
   *
   * @param tooLarge the refusal
   * @return 413
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<Map<String, Object>> tooLarge(MaxUploadSizeExceededException tooLarge) {
    return answer(HttpStatus.CONTENT_TOO_LARGE, "PAYLOAD_TOO_LARGE", null);
  }

  /**
   * A part is missing or the multipart body is malformed.
   *
   * @param malformed the failure
   * @return 400 {@code MALFORMED_REQUEST}
   */
  @ExceptionHandler({MissingServletRequestPartException.class, MultipartException.class})
  ResponseEntity<Map<String, Object>> malformed(Exception malformed) {
    return answer(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", null);
  }

  /**
   * A problem answer with code and, for a rejected package, its reason.
   *
   * @param status the status
   * @param code the code
   * @param reason the reason, or {@code null}
   * @return the answer
   */
  private static ResponseEntity<Map<String, Object>> answer(
      HttpStatus status, String code, @Nullable String reason) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status.value());
    body.put("code", code);
    if (reason != null) {
      body.put("reason", reason);
    }
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
  }
}
