package de.vera.next.identity.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * State of a running reset of the own access in the session, as text only (003 research R6).
 *
 * <p>Holds the redeemed reset code (by its ID, never its value), the account and the deadline of 60
 * minutes (003 FR-013). The code stays open until the reset is completed. Lies next to {@link
 * RegistrationSession}, because the login steps read it.
 */
public final class ResetSession {

  private static final String CODE_ID = "vera.reset.codeId";
  private static final String ACCOUNT_ID = "vera.reset.accountId";
  private static final String DEADLINE = "vera.reset.deadline";

  /** Not instantiable; static access only. */
  private ResetSession() {}

  /**
   * Records a redeemed reset code.
   *
   * @param session the new session
   * @param codeId ID of the reset code
   * @param accountId ID of the account
   * @param deadline end of the reset
   */
  public static void start(HttpSession session, UUID codeId, UUID accountId, Instant deadline) {
    session.setAttribute(CODE_ID, codeId.toString());
    session.setAttribute(ACCOUNT_ID, accountId.toString());
    session.setAttribute(DEADLINE, deadline.toString());
  }

  /**
   * Removes the state of the reset.
   *
   * @param session the session
   */
  public static void clear(HttpSession session) {
    session.removeAttribute(CODE_ID);
    session.removeAttribute(ACCOUNT_ID);
    session.removeAttribute(DEADLINE);
  }

  /**
   * Tells whether a reset runs in the session and its deadline has not passed.
   *
   * @param request the request
   * @param now the current time
   * @return true while the reset may continue
   */
  public static boolean active(HttpServletRequest request, Instant now) {
    Instant deadline = deadline(request);
    return codeId(request) != null && deadline != null && now.isBefore(deadline);
  }

  /**
   * Returns the ID of the redeemed reset code.
   *
   * @param request the request
   * @return the ID, or null if no reset runs
   */
  public static @Nullable UUID codeId(HttpServletRequest request) {
    String value = attribute(request, CODE_ID);
    return value == null ? null : UUID.fromString(value);
  }

  /**
   * Returns the ID of the account being reset.
   *
   * @param request the request
   * @return the ID, or null
   */
  public static @Nullable UUID accountId(HttpServletRequest request) {
    String value = attribute(request, ACCOUNT_ID);
    return value == null ? null : UUID.fromString(value);
  }

  /**
   * Returns the deadline of the reset.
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
