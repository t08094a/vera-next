package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Renewed login inside a running session (FR-051, FR-052; contracts/ui.md: Zugang verwalten).
 *
 * <p>The password step and the completion with the second factor are kept as times in the session,
 * as text only (docs/adr/0004). Changes of password, passkeys and recovery codes need both factors
 * given at most 5 minutes ago; ending sessions needs at least the password given at most 5 minutes
 * ago.
 */
public final class Reauthentication {

  /** How long a renewed login counts. */
  static final Duration VALIDITY = Duration.ofMinutes(5);

  private static final String PASSWORD_AT = "vera.reauth.passwordAt";
  private static final String COMPLETED_AT = "vera.reauth.completedAt";

  /** Not instantiable; static access only. */
  private Reauthentication() {}

  /**
   * Records the accepted password of a renewed login; the second factor may follow.
   *
   * @param session the session
   * @param now the current time
   */
  static void passwordGiven(HttpSession session, Instant now) {
    session.setAttribute(PASSWORD_AT, now.toString());
    session.removeAttribute(COMPLETED_AT);
  }

  /**
   * Records the completion with the second factor.
   *
   * @param session the session
   * @param now the current time
   */
  static void completed(HttpSession session, Instant now) {
    session.setAttribute(COMPLETED_AT, now.toString());
    session.removeAttribute(PASSWORD_AT);
  }

  /**
   * Tells whether the password of a renewed login was given and the second factor is pending.
   *
   * @param request the request
   * @param now the current time
   * @return true within 5 minutes after the password
   */
  static boolean pending(HttpServletRequest request, Instant now) {
    return recent(request, PASSWORD_AT, now);
  }

  /**
   * Tells whether both factors were given again at most 5 minutes ago.
   *
   * @param request the request
   * @param now the current time
   * @return true if changes of password, passkeys and recovery codes are allowed
   */
  public static boolean valid(HttpServletRequest request, Instant now) {
    return recent(request, COMPLETED_AT, now);
  }

  /**
   * Tells whether at least one factor was given again at most 5 minutes ago.
   *
   * @param request the request
   * @param now the current time
   * @return true if ending sessions is allowed
   */
  static boolean oneFactor(HttpServletRequest request, Instant now) {
    return pending(request, now) || valid(request, now);
  }

  /**
   * End of the renewed login with both factors.
   *
   * @param request the request
   * @param now the current time
   * @return the end, or null if none is valid
   */
  static @Nullable Instant validUntil(HttpServletRequest request, Instant now) {
    Instant at = time(request, COMPLETED_AT);
    return at == null || !now.isBefore(at.plus(VALIDITY)) ? null : at.plus(VALIDITY);
  }

  /**
   * Tells whether a time attribute lies within the validity.
   *
   * @param request the request
   * @param name the attribute
   * @param now the current time
   * @return true if recent
   */
  private static boolean recent(HttpServletRequest request, String name, Instant now) {
    Instant at = time(request, name);
    return at != null && !at.isAfter(now) && now.isBefore(at.plus(VALIDITY));
  }

  /**
   * Reads a time attribute.
   *
   * @param request the request
   * @param name the attribute
   * @return the time, or null
   */
  private static @Nullable Instant time(HttpServletRequest request, String name) {
    HttpSession session = request.getSession(false);
    Object value = session == null ? null : session.getAttribute(name);
    return value instanceof String text ? Instant.parse(text) : null;
  }
}
