package de.vera.next.identity.internal;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.util.Base64;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.DefaultCsrfToken;

/**
 * CSRF tokens in a cookie readable by the frontend (FR-042, FR-057, research R2, R17).
 *
 * <p>The frontend sends the value back in header {@code X-XSRF-TOKEN}; other sites can neither read
 * the cookie nor set the header. Spring Security's cookie repository uses a UUID, which does not
 * carry 128 random bits, hence this repository with 16 random bytes. The cookie is {@code Secure},
 * {@code SameSite=Strict} and in production has the {@code __Host-} prefix.
 */
final class CookieCsrfTokens implements CsrfTokenRepository {

  /** Base name of the cookie. */
  static final String COOKIE = "XSRF-TOKEN";

  /** Header with the token. */
  static final String HEADER = "X-XSRF-TOKEN";

  /** Form parameter; unused by the frontend. */
  private static final String PARAMETER = "_csrf";

  /** 16 bytes are 128 bits. */
  private static final int TOKEN_BYTES = 16;

  private final String cookieName;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the repository.
   *
   * @param properties the cookie settings
   */
  CookieCsrfTokens(IdentityProperties properties) {
    this.cookieName = properties.cookie(COOKIE);
  }

  /**
   * Creates a new token.
   *
   * @param request the request
   * @return the token
   */
  @Override
  public CsrfToken generateToken(HttpServletRequest request) {
    byte[] bytes = new byte[TOKEN_BYTES];
    random.nextBytes(bytes);
    return new DefaultCsrfToken(
        HEADER, PARAMETER, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
  }

  /**
   * Writes or deletes the cookie.
   *
   * @param token the token, or null to delete it
   * @param request the request
   * @param response the response
   */
  @Override
  public void saveToken(
      @Nullable CsrfToken token, HttpServletRequest request, HttpServletResponse response) {
    ResponseCookie.ResponseCookieBuilder cookie =
        ResponseCookie.from(cookieName, token == null ? "" : token.getToken())
            .secure(true)
            .sameSite("Strict")
            .path("/")
            .httpOnly(false);
    if (token == null) {
      cookie.maxAge(0);
    }
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.build().toString());
  }

  /**
   * Reads the token from the cookie.
   *
   * @param request the request
   * @return the token, or null
   */
  @Override
  public @Nullable CsrfToken loadToken(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return null;
    }
    for (Cookie cookie : cookies) {
      if (cookieName.equals(cookie.getName()) && !cookie.getValue().isEmpty()) {
        return new DefaultCsrfToken(HEADER, PARAMETER, cookie.getValue());
      }
    }
    return null;
  }
}
