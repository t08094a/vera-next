package de.vera.next.identity.internal;

import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.data.mongodb.core.MongoOperations;

/**
 * Session repository that removes the document of the previous ID when the ID changed
 * (docs/adr/0004, finding 1). {@link MongoIndexedSessionRepository} 4.0.0 keeps it, so a session
 * key known before a login step would stay valid (session fixation, ASVS 7.2.4).
 *
 * <p>The previous ID is remembered in a text attribute, so no state is kept outside the session.
 *
 * <p>A session whose document was removed in the meantime, by logout or expiry, is not saved again:
 * a request that loaded it before the logout and ends after it would otherwise write it back and
 * revive the ended session (006 code review: E2E us1 scenario 8 after logout).
 */
public final class RotatingMongoSessionRepository extends MongoIndexedSessionRepository {

  /** Attribute with the ID under which the session was last saved. */
  static final String SAVED_ID = "vera.savedSessionId";

  /**
   * Creates the repository.
   *
   * @param mongo database access
   */
  RotatingMongoSessionRepository(MongoOperations mongo) {
    super(mongo);
  }

  /**
   * Saves the session and removes the document of its previous ID; a session that was saved before
   * and whose document is gone stays ended.
   *
   * @param session the session to save
   */
  @Override
  public void save(MongoSession session) {
    String savedId = session.getAttribute(SAVED_ID);
    if (savedId != null && findById(savedId) == null) {
      return;
    }
    session.setAttribute(SAVED_ID, session.getId());
    super.save(session);
    if (savedId != null && !savedId.equals(session.getId())) {
      deleteById(savedId);
    }
  }
}
