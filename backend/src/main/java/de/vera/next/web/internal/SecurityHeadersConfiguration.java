package de.vera.next.web.internal;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Security headers of every response (FR-032, FR-043, research R17, ASVS 3.2.1, 3.4).
 *
 * <p>This filter is the only source of these headers; the Spring Security configuration switches
 * its own header writers off (tasks.md T048), so the values cannot diverge. Headers are set before
 * the request is processed, so they are present on every answer including errors.
 */
@Configuration(proxyBeanMethods = false)
class SecurityHeadersConfiguration {

  /** One year, with subdomains. */
  static final String HSTS = "max-age=31536000; includeSubDomains";

  /** Pages: only own resources, no inline scripts, no plug-ins, not embeddable. */
  static final String PAGE_POLICY =
      "default-src 'self'; script-src 'self'; style-src 'self'; img-src 'self' data:;"
          + " font-src 'self'; connect-src 'self'; object-src 'none'; base-uri 'none';"
          + " form-action 'self'; frame-ancestors 'none'";

  /** Features no page of VERA uses. */
  private static final String NO_FEATURES = ", microphone=(), geolocation=(), payment=(), usb=()";

  /**
   * Pages may ask for the camera to scan a check code (047 FR-011). Any page can be the one loaded
   * first, so the permission is not limited to the check page; the browser still asks the user.
   */
  static final String PAGE_PERMISSIONS = "camera=(self)" + NO_FEATURES;

  /** API answers need no feature at all. */
  static final String API_PERMISSIONS = "camera=()" + NO_FEATURES;

  /** API answers are data, never rendered as a document. */
  static final String API_POLICY = "default-src 'none'; frame-ancestors 'none'; sandbox";

  /**
   * The header filter, run directly after correlation ID and size limit.
   *
   * @return the filter
   */
  @Bean
  SecurityHeadersFilter securityHeadersFilter() {
    return new SecurityHeadersFilter();
  }

  /** Sets the headers depending on whether the path belongs to the API. */
  @Order(Ordered.HIGHEST_PRECEDENCE + 2)
  static final class SecurityHeadersFilter extends OncePerRequestFilter {

    /**
     * Sets the headers and continues.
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
      String path = request.getRequestURI().substring(request.getContextPath().length());
      response.setHeader("Strict-Transport-Security", HSTS);
      response.setHeader("Content-Security-Policy", isApi(path) ? API_POLICY : PAGE_POLICY);
      response.setHeader(
          "Cache-Control", isAsset(path) ? "public, max-age=31536000, immutable" : "no-store");
      response.setHeader("X-Content-Type-Options", "nosniff");
      response.setHeader("X-Frame-Options", "DENY");
      response.setHeader("Referrer-Policy", "no-referrer");
      response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
      response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
      response.setHeader("Permissions-Policy", isApi(path) ? API_PERMISSIONS : PAGE_PERMISSIONS);
      chain.doFilter(request, response);
    }

    /**
     * Tells whether a path belongs to the API (JSON answers only).
     *
     * @param path path without context
     * @return true for API, WebAuthn and passkey login paths
     */
    private static boolean isApi(String path) {
      return path.startsWith("/api/")
          || path.startsWith("/webauthn/")
          || path.equals("/login/webauthn");
    }

    /**
     * Tells whether a path is a built frontend asset with a content hash in its name; such files
     * hold no data and may be cached.
     *
     * @param path path without context
     * @return true for {@code /assets/...}
     */
    private static boolean isAsset(String path) {
      return path.startsWith("/assets/");
    }
  }
}
