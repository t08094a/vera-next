package de.vera.next.shared;

import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;

/**
 * Correlation ID of the current request (FR-031, research R11).
 *
 * <p>Every request gets a new random ID. It appears in the response header, in every problem
 * response, in log lines and in security events, so a user's error report can be matched to the
 * logs without exposing any data.
 */
public final class CorrelationIds {

  /** Response header with the correlation ID. */
  public static final String HEADER = "X-Correlation-Id";

  /** Key of the correlation ID in the logging context. */
  public static final String MDC_KEY = "correlationId";

  /** Not instantiable; holds constants and a lookup only. */
  private CorrelationIds() {}

  /**
   * Returns the correlation ID of the request handled by the current thread.
   *
   * @return the ID, or null outside a request
   */
  public static @Nullable String current() {
    return MDC.get(MDC_KEY);
  }
}
