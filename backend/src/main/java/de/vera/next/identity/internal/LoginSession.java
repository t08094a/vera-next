package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Login data kept in the session, as text only (docs/adr/0004: only allowed types in sessions).
 *
 * <p>Holds the start of the login for the 8-hour limit (FR-004), the path of the waiting times
 * chosen at the password step, and the previous login shown after the login (FR-053). For the
 * session overview it keeps user agent, source address and the known device of the session (FR-052,
 * FR-062).
 */
final class LoginSession {

  private static final String STARTED_AT = "vera.login.startedAt";
  private static final String ACCOUNT_KEY = "vera.login.accountKey";
  private static final String THROTTLE_PATH = "vera.login.throttlePath";
  private static final String PREVIOUS_AT = "vera.login.previousAt";
  private static final String PREVIOUS_FAILED = "vera.login.previousFailed";
  private static final String PREVIOUS_EXPIRED = "vera.login.previousExpired";
  private static final String DEVICE_REF = "vera.login.deviceRef";
  private static final String USER_AGENT = "vera.login.userAgent";
  private static final String SOURCE_ADDRESS = "vera.login.sourceAddress";

  /** Longest stored user agent (contracts/openapi.yaml: listSessions). */
  private static final int MAX_USER_AGENT = 300;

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
   * @param expired whether the previous session ended without logout (025 research R5)
   */
  static void previousLogin(
      HttpSession session, @Nullable Instant at, int failedSince, boolean expired) {
    session.setAttribute(PREVIOUS_AT, at == null ? "" : at.toString());
    session.setAttribute(PREVIOUS_FAILED, Integer.toString(failedSince));
    session.setAttribute(PREVIOUS_EXPIRED, Boolean.toString(expired));
  }

  /**
   * Tells whether the previous session of the account ended without logout (025 FR-005).
   *
   * @param request the request
   * @return true if recorded at the login
   */
  static boolean previousExpired(HttpServletRequest request) {
    return Boolean.parseBoolean(attribute(request, PREVIOUS_EXPIRED));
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
   * Records browser and address of the login for the session overview (FR-052).
   *
   * @param session the session
   * @param request the request of the login
   */
  static void client(HttpSession session, HttpServletRequest request) {
    String agent = request.getHeader("User-Agent");
    if (agent != null) {
      session.setAttribute(
          USER_AGENT, agent.length() > MAX_USER_AGENT ? agent.substring(0, MAX_USER_AGENT) : agent);
    }
    session.setAttribute(SOURCE_ADDRESS, request.getRemoteAddr());
  }

  /**
   * Records the known device of the session, so that ending the session forgets it (FR-062). From
   * now on the session counts failures on the path of this device, no longer on the path shared by
   * unknown devices (FR-003).
   *
   * @param session the session
   * @param deviceRef the reference of the known device
   */
  static void device(HttpSession session, String deviceRef) {
    session.setAttribute(DEVICE_REF, deviceRef);
    session.setAttribute(THROTTLE_PATH, deviceRef);
  }

  /**
   * Reads a text attribute of any session, for the session overview.
   *
   * @param session the session
   * @param name {@code userAgent}, {@code sourceAddress} or {@code deviceRef}
   * @return the value, or null
   */
  static @Nullable String of(org.springframework.session.Session session, String name) {
    String attribute =
        switch (name) {
          case "userAgent" -> USER_AGENT;
          case "sourceAddress" -> SOURCE_ADDRESS;
          case "deviceRef" -> DEVICE_REF;
          default -> throw new IllegalArgumentException(name);
        };
    return session.getAttribute(attribute);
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
