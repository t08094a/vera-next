package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * State of a running account creation in the session, as text only (docs/adr/0004; 002 research
 * R4).
 *
 * <p>Holds the redeemed code (by its ID, never its value), the user name assigned by the system and
 * the deadline of 60 minutes (FR-012). The code stays open until the creation is completed.
 */
public final class RegistrationSession {

  private static final String INVITATION_ID = "vera.registration.invitationId";
  private static final String USERNAME = "vera.registration.username";
  private static final String DEADLINE = "vera.registration.deadline";

  /** Not instantiable; static access only. */
  private RegistrationSession() {}

  /**
   * Records a redeemed code.
   *
   * @param session the new session
   * @param invitationId ID of the code
   * @param username the user name assigned by the system
   * @param deadline end of the account creation
   */
  public static void start(
      HttpSession session, UUID invitationId, String username, Instant deadline) {
    session.setAttribute(INVITATION_ID, invitationId.toString());
    session.setAttribute(USERNAME, username);
    session.setAttribute(DEADLINE, deadline.toString());
  }

  /**
   * Removes the state of the account creation.
   *
   * @param session the session
   */
  public static void clear(HttpSession session) {
    session.removeAttribute(INVITATION_ID);
    session.removeAttribute(USERNAME);
    session.removeAttribute(DEADLINE);
  }

  /**
   * Tells whether an account creation runs in the session and its deadline has not passed.
   *
   * @param request the request
   * @param now the current time
   * @return true while the account creation may continue
   */
  public static boolean active(HttpServletRequest request, Instant now) {
    Instant deadline = deadline(request);
    return invitationId(request) != null && deadline != null && now.isBefore(deadline);
  }

  /**
   * Returns the ID of the redeemed code.
   *
   * @param request the request
   * @return the ID, or null if no account creation runs
   */
  public static @Nullable UUID invitationId(HttpServletRequest request) {
    String value = attribute(request, INVITATION_ID);
    return value == null ? null : UUID.fromString(value);
  }

  /**
   * Returns the user name assigned by the system.
   *
   * @param request the request
   * @return the user name, or null
   */
  public static @Nullable String username(HttpServletRequest request) {
    return attribute(request, USERNAME);
  }

  /**
   * Returns the deadline of the account creation.
   *
   * @param request the request
   * @return the deadline, or null
   */
  public static @Nullable Instant deadline(HttpServletRequest request) {
    String value = attribute(request, DEADLINE);
    return value == null ? null : Instant.parse(value);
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
    return session == null || !(session.getAttribute(name) instanceof String value) ? null : value;
  }
}
