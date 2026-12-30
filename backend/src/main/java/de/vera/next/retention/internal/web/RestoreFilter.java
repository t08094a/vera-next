package de.vera.next.retention.internal.web;

import de.vera.next.retention.internal.RestoreState;
import de.vera.next.shared.CorrelationIds;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UrlPathHelper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Blocks the mandate endpoints while a restore is not completed (spec 004 FR-016, SC-006; research
 * R12): {@code 503 RESTORE_IN_PROGRESS} for {@code /api/mandates/**} and {@code /api/exports/**}
 * (005 FR-015), {@code /api/contribution/**} (009) and {@code /api/office/**} (046). Login and
 * administration stay reachable.
 *
 * <p>The path is compared decoded and without path parameters, as the dispatcher matches it;
 * otherwise {@code /api/%6Dandates} would pass the filter and still reach the mandates.
 *
 * <p>Registered by the module {@code retention}, so {@code mandate} does not depend on it. It runs
 * after the filter chain of Spring Security: anonymous requests get 401 as before and learn nothing
 * about the state. The state is kept for at most {@link #CACHE}; a clock going backwards reads it
 * again.
 */
@Component
@ConditionalOnWebApplication
class RestoreFilter extends OncePerRequestFilter {

  /** Longest time the state is kept (research R12). */
  static final Duration CACHE = Duration.ofSeconds(10);

  /** Code of the answer. */
  static final String CODE = "RESTORE_IN_PROGRESS";

  private static final String MANDATES = "/api/mandates";

  /** Exports read every mandate and would bypass pending deletions (005 FR-015, research R9). */
  private static final String EXPORTS = "/api/exports";

  /** The contribution reads every running mandate, like an export (009). */
  private static final String CONTRIBUTION = "/api/contribution";

  /** The notices of the office show contents of mandates (046 FR-019). */
  private static final String OFFICE = "/api/office";

  /** Transfers after an absence name mandates (049); the others lie below the mandates. */
  private static final String ABSENCE_TRANSFERS = "/api/absence-transfers";

  /** The questions to the office name mandates; a restore may bring back removed ones (050). */
  private static final String QUESTIONS = "/api/questions";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final RestoreState state;
  private final Clock clock;
  private volatile @Nullable Cached cached;

  /**
   * Creates the filter.
   *
   * @param state the state after a restore
   * @param clock time source
   */
  RestoreFilter(RestoreState state, Clock clock) {
    this.state = state;
    this.clock = clock;
  }

  /**
   * Filters only the mandate, export, contribution, office, transfer and question endpoints.
   *
   * @param request the request
   * @return whether the request belongs to none of them
   */
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = UrlPathHelper.defaultInstance.getPathWithinApplication(request);
    return !(within(path, MANDATES)
        || within(path, EXPORTS)
        || within(path, CONTRIBUTION)
        || within(path, OFFICE)
        || within(path, ABSENCE_TRANSFERS)
        || within(path, QUESTIONS));
  }

  /**
   * Tells whether a path is a base path or below it.
   *
   * @param path the decoded path
   * @param base the base path
   * @return whether it matches
   */
  private static boolean within(String path, String base) {
    return path.equals(base) || path.startsWith(base + "/");
  }

  /**
   * Answers 503 while a restore is not completed, otherwise passes the request on.
   *
   * @param request the request
   * @param response the response
   * @param chain the rest of the chain
   * @throws ServletException from the chain
   * @throws IOException from the chain or when writing the answer
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (!restoring()) {
      chain.doFilter(request, response);
      return;
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
    body.put("code", CODE);
    String correlationId = CorrelationIds.current();
    if (correlationId != null) {
      body.put("correlationId", correlationId);
    }
    response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getWriter().write(JSON.writeValueAsString(body));
  }

  /**
   * Tells whether a restore is not completed, reading the state at most every {@link #CACHE}.
   *
   * @return whether the mandates are blocked
   */
  private boolean restoring() {
    Instant now = clock.instant();
    Cached current = cached;
    if (current == null
        || now.isBefore(current.readAt())
        || !now.isBefore(current.readAt().plus(CACHE))) {
      current = new Cached(now, state.current() != null);
      cached = current;
    }
    return current.restoring();
  }

  /**
   * The state read at one time.
   *
   * @param readAt the time of reading
   * @param restoring whether a restore was not completed
   */
  private record Cached(Instant readAt, boolean restoring) {}
}
