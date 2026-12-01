package de.vera.next.identity.internal;

import java.util.Map;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Answers every request whose password check found no free hashing slot like the login does: 503
 * with "try again later" (code review of 2026-12-01). Ordered before the general problem answers,
 * which would treat it as an unexpected failure.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class HashingBusyAnswer {

  /**
   * Answers a busy password check.
   *
   * @param busy the failure
   * @return 503 TRY_AGAIN_LATER
   */
  @ExceptionHandler(PasswordHashing.HashingBusyException.class)
  ResponseEntity<Map<String, Object>> busy(PasswordHashing.HashingBusyException busy) {
    return IdentityProblems.answer(HttpStatus.SERVICE_UNAVAILABLE, "TRY_AGAIN_LATER");
  }
}
