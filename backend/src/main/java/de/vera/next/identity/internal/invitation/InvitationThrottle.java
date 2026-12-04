package de.vera.next.identity.internal.invitation;

import de.vera.next.identity.internal.IdentityProperties;
import de.vera.next.identity.internal.LoginThrottle;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Waiting times of the code entry per browser (002 FR-010, research R6; data-model.md:
 * login_throttles, Ergänzung).
 *
 * <p>A browser is recognized by the random cookie {@code VERA_REG} (128 bits, 24 hours). Its
 * SHA-256 is the path of the counter with the fixed key {@value #KEY} in {@link LoginThrottle}:
 * from the third wrong code 30 seconds, doubled up to 15 minutes, one check at a time. Browsers
 * without the cookie share the path {@value #NO_COOKIE}. The waiting time slows down a person or a
 * simple script in one browser; it does not stop a script that fetches or invents a fresh cookie
 * for every attempt. Against that the limit per hour of the instance ({@link
 * InvitationAttemptLimit}) protects; its brake can lock out real users until the hour ends
 * (accepted risk T-A9). Security assumption: the cookie only selects a counter and grants nothing.
 */
@Component
public class InvitationThrottle {

  /** Fixed key of the counters of the code entry. */
  static final String KEY = "invitation";

  /** Path shared by all browsers without cookie. */
  static final String NO_COOKIE = "NO_COOKIE";

  /** Base name of the cookie. */
  private static final String COOKIE = "VERA_REG";

  /** Lifetime of the cookie. */
  private static final Duration VALIDITY = Duration.ofHours(24);

  /** Random bytes of the cookie: 128 bits. */
  private static final int COOKIE_BYTES = 16;

  /** Format of a cookie issued by the server. */
  private static final Pattern COOKIE_VALUE = Pattern.compile("[A-Za-z0-9_-]{22}");

  private final LoginThrottle throttle;
  private final String cookieName;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param throttle the waiting times of the login
   * @param properties settings, for the cookie prefix
   */
  InvitationThrottle(LoginThrottle throttle, IdentityProperties properties) {
    this.throttle = throttle;
    this.cookieName = properties.cookie(COOKIE);
  }

  /**
   * Returns the path of the browser and issues a cookie to browsers without one.
   *
   * @param request the request
   * @param response the response
   * @return the SHA-256 of the cookie, or {@value #NO_COOKIE}
   */
  public String path(HttpServletRequest request, HttpServletResponse response) {
    Cookie[] cookies = request.getCookies();
    if (cookies != null) {
      for (Cookie cookie : cookies) {
        if (cookieName.equals(cookie.getName())
            && COOKIE_VALUE.matcher(cookie.getValue()).matches()) {
          return sha256(cookie.getValue());
        }
      }
    }
    byte[] value = new byte[COOKIE_BYTES];
    random.nextBytes(value);
    response.addHeader(
        HttpHeaders.SET_COOKIE,
        ResponseCookie.from(
                cookieName, Base64.getUrlEncoder().withoutPadding().encodeToString(value))
            .httpOnly(true)
            .secure(true)
            .sameSite("Strict")
            .path("/")
            .maxAge(VALIDITY)
            .build()
            .toString());
    return NO_COOKIE;
  }

  /**
   * Starts a checked code entry on a path.
   *
   * @param path the path of the browser
   * @return the started entry, or why it may not be checked
   */
  public LoginThrottle.Start tryStart(String path) {
    return throttle.tryStart(KEY, path);
  }

  /**
   * Ends a started entry.
   *
   * @param start the started entry
   */
  public void finish(LoginThrottle.Start start) {
    throttle.finish(start);
  }

  /**
   * Counts a wrong code.
   *
   * @param path the path of the browser
   */
  public void recordFailure(String path) {
    throttle.recordFailure(KEY, path);
  }

  /**
   * Resets the counter after a valid code.
   *
   * @param path the path of the browser
   */
  public void recordSuccess(String path) {
    if (NO_COOKIE.equals(path)) {
      // The shared path of all browsers without cookie is never reset by one of them (second
      // code review of 2026-12-04, finding 8).
      return;
    }
    throttle.recordSuccess(KEY, path);
  }

  /**
   * Returns the rest of the waiting time.
   *
   * @param path the path of the browser
   * @return the remaining wait, or zero
   */
  public Duration waitRemaining(String path) {
    return throttle.waitRemaining(KEY, path);
  }

  /**
   * Hashes a cookie value.
   *
   * @param value the value
   * @return hexadecimal SHA-256
   */
  private static String sha256(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(value.getBytes(StandardCharsets.US_ASCII)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by the Java platform", e);
    }
  }
}
