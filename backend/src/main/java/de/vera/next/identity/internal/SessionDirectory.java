package de.vera.next.identity.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.mongodb.spring.session.MongoSession;
import org.springframework.stereotype.Component;

/**
 * The active sessions of an account (FR-052; contracts/openapi.yaml: listSessions).
 *
 * <p>A session is shown by a reference derived from its ID by a one-way hash, so the overview never
 * reveals a session ID. Ending a session deletes it, so its next request leads to the login page,
 * and forgets its known device (FR-062).
 */
@Component
public class SessionDirectory {

  /** Bytes of a reference: 128 bits, 22 characters in Base64url. */
  private static final int REF_BYTES = 16;

  private final RotatingMongoSessionRepository sessions;
  private final KnownDevices devices;

  /**
   * Creates the directory.
   *
   * @param sessions the session repository
   * @param devices the known devices
   */
  SessionDirectory(RotatingMongoSessionRepository sessions, KnownDevices devices) {
    this.sessions = sessions;
    this.devices = devices;
  }

  /**
   * Lists the active sessions of an account, most recently used first.
   *
   * @param username the user name, the principal name of the sessions
   * @param currentId ID of the session of the request
   * @return the sessions
   */
  List<Entry> list(String username, @Nullable String currentId) {
    return active(username).values().stream()
        .sorted(Comparator.comparing(MongoSession::getLastAccessedTime).reversed())
        .map(session ->
            new Entry(
                reference(session.getId()),
                session.getCreationTime(),
                session.getLastAccessedTime(),
                LoginSession.of(session, "userAgent"),
                LoginSession.of(session, "sourceAddress"),
                session.getId().equals(currentId)))
        .toList();
  }

  /**
   * Ends one session of an account.
   *
   * @param username the user name
   * @param ref the reference of the session
   * @return true if a session of the account was ended
   */
  boolean end(String username, String ref) {
    for (MongoSession session : active(username).values()) {
      if (reference(session.getId()).equals(ref)) {
        end(session);
        return true;
      }
    }
    return false;
  }

  /**
   * Ends every session of an account except the current one.
   *
   * @param username the user name
   * @param currentId ID of the session to keep
   * @return the number of ended sessions
   */
  int endOthers(String username, @Nullable String currentId) {
    int ended = 0;
    for (MongoSession session : active(username).values()) {
      if (!session.getId().equals(currentId)) {
        end(session);
        ended++;
      }
    }
    return ended;
  }

  /**
   * Deletes a session and forgets its known device.
   *
   * @param session the session
   */
  private void end(MongoSession session) {
    String device = LoginSession.of(session, "deviceRef");
    sessions.deleteById(session.getId());
    if (device != null) {
      devices.forget(device);
    }
  }

  /**
   * Finds the sessions of an account that have not expired.
   *
   * @param username the user name
   * @return sessions by ID
   */
  private Map<String, MongoSession> active(String username) {
    Map<String, MongoSession> found =
        new java.util.LinkedHashMap<>(sessions.findByPrincipalName(username));
    found.values().removeIf(MongoSession::isExpired);
    return found;
  }

  /**
   * Derives the public reference of a session ID.
   *
   * @param sessionId the session ID
   * @return 128 bits of its SHA-256 hash in Base64url
   */
  static String reference(String sessionId) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest(("vera-session-ref:" + sessionId).getBytes(StandardCharsets.UTF_8));
      return Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(hash, REF_BYTES));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is required by the Java platform", e);
    }
  }

  /**
   * One session of the overview.
   *
   * @param sessionRef the reference, not the session ID
   * @param createdAt creation of the session
   * @param lastAccessAt last request
   * @param userAgent browser of the login, shortened
   * @param sourceAddress address of the login
   * @param current whether it is the session of the request
   */
  public record Entry(
      String sessionRef,
      Instant createdAt,
      Instant lastAccessAt,
      @Nullable String userAgent,
      @Nullable String sourceAddress,
      boolean current) {}
}
