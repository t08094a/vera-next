package de.vera.next.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.IdentityIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoSession;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * An ended session stays ended even if a request that loaded it before the logout saves it
 * afterwards (FR-009; found with the E2E test of 001 US1 scenario 8).
 */
class SessionRevivalIT extends IdentityIntegrationTest {

  @Autowired private RotatingMongoSessionRepository sessions;

  /** A late save of a removed session does not bring it back. */
  @Test
  @DisplayName("beendete Sitzung wird durch spätes Speichern nicht wiederbelebt")
  void endedSessionStaysEnded() {
    MongoSession session = sessions.createSession();
    session.setAttribute("marker", "angemeldet");
    sessions.save(session);
    MongoSession concurrentRequest = sessions.findById(session.getId());
    assertThat(concurrentRequest).isNotNull();

    sessions.deleteById(session.getId());
    sessions.save(concurrentRequest);

    assertThat(sessions.findById(session.getId())).isNull();
  }

  /** A rotated ID is still saved, and the previous document removed. */
  @Test
  @DisplayName("neue Sitzungskennung wird weiter gespeichert, die alte entfernt")
  void rotatedSessionIsSaved() {
    MongoSession session = sessions.createSession();
    sessions.save(session);
    String previous = session.getId();

    String rotated = session.changeSessionId();
    sessions.save(session);

    assertThat(sessions.findById(rotated)).isNotNull();
    assertThat(sessions.findById(previous)).isNull();
  }
}
