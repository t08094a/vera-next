package de.vera.next.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.IdentityIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.MongoSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.session.FindByIndexNameSessionRepository;

/**
 * An ended session stays ended even if a request that loaded it before the logout saves it
 * afterwards (FR-009; found with the E2E test of 001 US1 scenario 8), and parallel requests of one
 * session keep each other's changes.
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

  /** An ended session does not come back under a new ID either. */
  @Test
  @DisplayName("beendete Sitzung entsteht auch unter neuer Kennung nicht wieder")
  void endedSessionStaysEndedAfterRotation() {
    MongoSession concurrentRequest = loadedAfterSaving("marker", "angemeldet");
    sessions.deleteById(concurrentRequest.getId());

    String rotated = concurrentRequest.changeSessionId();
    sessions.save(concurrentRequest);

    assertThat(sessions.findById(rotated)).isNull();
  }

  /** What one request removed, such as a used challenge, does not return with a parallel one. */
  @Test
  @DisplayName("parallele Anfrage stellt ein entferntes Merkmal nicht wieder her")
  void removedAttributeStaysRemoved() {
    MongoSession reading = loadedAfterSaving("marker", "verbraucht");
    MongoSession removing = sessions.findById(reading.getId());
    removing.removeAttribute("marker");
    sessions.save(removing);

    sessions.save(reading);

    assertThat(sessions.findById(reading.getId()).<String>getAttribute("marker")).isNull();
  }

  /** Two requests that change different attributes both take effect, also if one rotates the ID. */
  @Test
  @DisplayName("Wechsel der Sitzungskennung behält Änderungen einer parallelen Anfrage")
  void rotationKeepsParallelChange() {
    MongoSession rotating = loadedAfterSaving("marker", "alt");
    MongoSession changing = sessions.findById(rotating.getId());
    changing.setAttribute("marker", "neu");
    sessions.save(changing);

    rotating.setAttribute("step", "bestätigt");
    String rotated = rotating.changeSessionId();
    sessions.save(rotating);

    MongoSession stored = sessions.findById(rotated);
    assertThat(stored.<String>getAttribute("marker")).isEqualTo("neu");
    assertThat(stored.<String>getAttribute("step")).isEqualTo("bestätigt");
    assertThat(sessions.findById(changing.getId())).isNull();
  }

  /** A request may save its session more than once; later changes are stored too. */
  @Test
  @DisplayName("mehrfaches Speichern derselben Anfrage übernimmt spätere Änderungen")
  void repeatedSaveStoresLaterChanges() {
    MongoSession session = loadedAfterSaving("marker", "erstes");
    session.setAttribute("marker", "zweites");
    sessions.save(session);
    session.setAttribute("marker", "erstes");
    session.setAttribute("other", "drittes");
    sessions.save(session);

    MongoSession stored = sessions.findById(session.getId());

    assertThat(stored.<String>getAttribute("marker")).isEqualTo("erstes");
    assertThat(stored.<String>getAttribute("other")).isEqualTo("drittes");
  }

  /** Sessions found by account keep the changes of a parallel request as well. */
  @Test
  @DisplayName("über das Konto gefundene Sitzung überschreibt keine parallele Änderung")
  void sessionFoundByPrincipalKeepsParallelChange() {
    String username = "sitzung-" + UUID.randomUUID();
    MongoSession session =
        loadedAfterSaving(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, username);
    MongoSession found = sessions.findByPrincipalName(username).get(session.getId());
    session.setAttribute("marker", "neu");
    sessions.save(session);

    sessions.save(found);

    assertThat(sessions.findById(session.getId()).<String>getAttribute("marker")).isEqualTo("neu");
  }

  /**
   * Saves a new session with one attribute and loads it, as a request does.
   *
   * @param name the attribute name
   * @param value the attribute value
   * @return the loaded session
   */
  private MongoSession loadedAfterSaving(String name, String value) {
    MongoSession session = sessions.createSession();
    session.setAttribute(name, value);
    sessions.save(session);
    MongoSession loaded = sessions.findById(session.getId());
    assertThat(loaded).isNotNull();
    return loaded;
  }
}
