package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Login data kept in the session, as text only (docs/adr/0004: only allowed types in sessions).
 *
 * <p>Holds the start of the login for the 8-hour limit (FR-004), the path of the waiting times
 * chosen at the password step, and the previous login shown after the login (FR-053).
 */
final class LoginSession {

  private static final String STARTED_AT = "vera.login.startedAt";
  private static final String ACCOUNT_KEY = "vera.login.accountKey";
  private static final String THROTTLE_PATH = "vera.login.throttlePath";
  private static final String PREVIOUS_AT = "vera.login.previousAt";
  private static final String PREVIOUS_FAILED = "vera.login.previousFailed";

  /** Not instantiable; static access only. */
  private LoginSession() {}

  /**
   * Records the accepted password step.
   *
   * @param session the new session
   * @param now time of the password step
   * @param accountKey hash of the user name
   * @param throttlePath the path of the waiting times
   */
  static void passwordAccepted(
      HttpSession session, Instant now, String accountKey, String throttlePath) {
    session.setAttribute(STARTED_AT, now.toString());
    session.setAttribute(ACCOUNT_KEY, accountKey);
    session.setAttribute(THROTTLE_PATH, throttlePath);
  }

  /**
   * Records the previous login for the hint (FR-053).
   *
   * @param session the session
   * @param at time of the previous login, if any
   * @param failedSince failed attempts since then
   */
  static void previousLogin(HttpSession session, @Nullable Instant at, int failedSince) {
    session.setAttribute(PREVIOUS_AT, at == null ? "" : at.toString());
    session.setAttribute(PREVIOUS_FAILED, Integer.toString(failedSince));
  }

  /**
   * Returns the start of the login.
   *
   * @param request the request
   * @return the time, or null without login
   */
  static @Nullable Instant startedAt(HttpServletRequest request) {
    String value = attribute(request, STARTED_AT);
    return value == null ? null : Instant.parse(value);
  }

  /**
   * Returns the hash of the user name of the login.
   *
   * @param request the request
   * @return the key, or null without login
   */
  static @Nullable String accountKey(HttpServletRequest request) {
    return attribute(request, ACCOUNT_KEY);
  }

  /**
   * Returns the path of the waiting times of the login.
   *
   * @param request the request
   * @return the path, {@link LoginThrottle#UNKNOWN_DEVICE} if none was recorded
   */
  static String throttlePath(HttpServletRequest request) {
    String value = attribute(request, THROTTLE_PATH);
    return value == null ? LoginThrottle.UNKNOWN_DEVICE : value;
  }

  /**
   * Returns the time of the previous login.
   *
   * @param request the request
   * @return the time, or null if there was none
   */
  static @Nullable Instant previousAt(HttpServletRequest request) {
    String value = attribute(request, PREVIOUS_AT);
    return value == null || value.isEmpty() ? null : Instant.parse(value);
  }

  /**
   * Returns the failed attempts since the previous login.
   *
   * @param request the request
   * @return the number, or null if not recorded
   */
  static @Nullable Integer previousFailed(HttpServletRequest request) {
    String value = attribute(request, PREVIOUS_FAILED);
    return value == null ? null : Integer.valueOf(value);
  }

  /**
   * Reads a text attribute of the existing session.
   *
   * @param request the request
   * @param name the attribute name
   * @return the value, or null
   */
  private static @Nullable String attribute(HttpServletRequest request, String name) {
    HttpSession session = request.getSession(false);
    return session == null ? null : (String) session.getAttribute(name);
  }
}
