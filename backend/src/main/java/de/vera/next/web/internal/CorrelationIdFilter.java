package de.vera.next.web.internal;

import de.vera.next.shared.CorrelationIds;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request a new random correlation ID (research R11).
 *
 * <p>An ID sent by the client is ignored, so log entries cannot be forged or linked across requests
 * by an attacker. Runs first, so every later filter and log line sees the ID.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class CorrelationIdFilter extends OncePerRequestFilter {

  /** 16 random bytes are 128 bits. */
  private static final int ID_BYTES = 16;

  private final SecureRandom random = new SecureRandom();

  /**
   * Sets the ID for the duration of the request and removes it afterwards.
   *
   * @param request the request
   * @param response the response
   * @param chain the remaining filters
   * @throws ServletException if a later filter fails
   * @throws IOException if writing fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String id = newId();
    MDC.put(CorrelationIds.MDC_KEY, id);
    response.setHeader(CorrelationIds.HEADER, id);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(CorrelationIds.MDC_KEY);
    }
  }

  /**
   * Creates a new random ID.
   *
   * @return 22 characters Base64url
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
