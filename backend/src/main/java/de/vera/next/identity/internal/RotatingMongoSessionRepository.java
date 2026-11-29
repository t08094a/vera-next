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
   * Saves the session and removes the document of its previous ID.
   *
   * @param session the session to save
   */
  @Override
  public void save(MongoSession session) {
    String savedId = session.getAttribute(SAVED_ID);
    session.setAttribute(SAVED_ID, session.getId());
    super.save(session);
    if (savedId != null && !savedId.equals(session.getId())) {
      deleteById(savedId);
    }
  }
}
