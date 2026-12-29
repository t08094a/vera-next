package de.vera.next.identity.internal;

import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.mongodb.spring.session.AbstractMongoSessionConverter;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.data.mongodb.core.MongoOperations;

/**
 * Session repository that stores only what a request changed and removes the document of the
 * previous ID when the ID changed (docs/adr/0004, finding 1 and addendum).
 *
 * <p>{@link MongoIndexedSessionRepository} 4.0.0 writes the whole session at the end of every
 * request. A request that merely read the session would then undo what a parallel request stored in
 * the meantime: the password step of a renewed login vanished, and a used passkey challenge came
 * back. Therefore each session carries the state in which it was loaded, and saving writes only the
 * differences to it. If two requests change the same attribute, the later one wins.
 *
 * <p>The library also keeps the document of the previous ID, so a session key known before a login
 * step would stay valid (session fixation, ASVS 7.2.4).
 *
 * <p>A session whose document was removed in the meantime, by logout or expiry, is not saved again:
 * a request that loaded it before the logout and ends after it would otherwise write it back and
 * revive the ended session (006 code review: E2E us1 scenario 8 after logout). Every write
 * therefore requires the document to exist, checked by the database in the same step.
 */
public final class RotatingMongoSessionRepository extends MongoIndexedSessionRepository {

  /**
   * Attribute with the document as last loaded or saved. It exists only in memory, because {@link
   * MongoSession} is final and has no other place for it; it is never stored.
   */
  private static final String STORED_STATE = "vera.storedState";

  private static final String ID = "_id";
  private static final String ATTRIBUTES = "attrs";
  private static final String EXPIRE_AT = "expireAt";

  /** Fields never updated: the ID is fixed, the attributes are compared one by one. */
  private static final Set<String> NOT_COMPARED = Set.of(ID, "originalSessionId", ATTRIBUTES);

  private final MongoOperations mongo;
  private final AbstractMongoSessionConverter converter;
  private final String collection;

  /**
   * Creates the repository.
   *
   * @param mongo database access
   * @param converter converts sessions to documents and back
   * @param collection the collection of the sessions
   */
  RotatingMongoSessionRepository(
      MongoOperations mongo, AbstractMongoSessionConverter converter, String collection) {
    super(mongo);
    this.mongo = mongo;
    this.converter = converter;
    this.collection = collection;
    setMongoSessionConverter(converter);
    setCollectionName(collection);
  }

  /**
   * Loads a session and remembers its state for {@link #save(MongoSession)}.
   *
   * @param id the session ID
   * @return the session, or null if there is none or it has expired
   */
  @Override
  public @Nullable MongoSession findById(String id) {
    MongoSession session = super.findById(id);
    if (session != null) {
      remember(session, toDocument(session));
    }
    return session;
  }

  /**
   * Finds sessions by an index and remembers their state for {@link #save(MongoSession)}.
   *
   * @param indexName the name of the index
   * @param indexValue the value to search for
   * @return the sessions by ID
   */
  @Override
  public Map<String, MongoSession> findByIndexNameAndIndexValue(
      String indexName, String indexValue) {
    Map<String, MongoSession> found = super.findByIndexNameAndIndexValue(indexName, indexValue);
    found.values().forEach(session -> remember(session, toDocument(session)));
    return found;
  }

  /**
   * Saves a new session completely, and of a loaded one only the changes since it was loaded or
   * last saved. If its ID changed, the document moves to the new ID first, so the previous ID is
   * never valid together with the outcome of a login step. A loaded session whose document is gone
   * or expired stays ended.
   *
   * @param session the session to save
   */
  @Override
  public void save(MongoSession session) {
    @Nullable Document stored = session.getAttribute(STORED_STATE);
    Document current = toDocument(session);
    if (stored == null) {
      mongo.save(current, collection);
    } else {
      String storedId = stored.getString(ID);
      if (!storedId.equals(session.getId()) && !move(storedId, session.getId())) {
        return;
      }
      update(session.getId(), changes(stored, current));
    }
    remember(session, current);
  }

  /**
   * Moves the stored document to a new ID. The previous one is removed first and by a single
   * request only, so it can neither be used again nor survive a logout at the same time.
   *
   * @param from the previous ID
   * @param to the new ID
   * @return false if the session has ended
   */
  private boolean move(String from, String to) {
    Document document =
        mongo.execute(collection, sessions -> sessions.findOneAndDelete(active(from)));
    if (document == null) {
      return false;
    }
    document.put(ID, to);
    mongo.execute(collection, sessions -> sessions.insertOne(document));
    return true;
  }

  /**
   * Applies changes to the stored document; does nothing if the session has ended.
   *
   * @param id the session ID
   * @param changes the update operators, empty without changes
   */
  private void update(String id, Document changes) {
    if (!changes.isEmpty()) {
      mongo.execute(collection, sessions -> sessions.updateOne(active(id), changes));
    }
  }

  /**
   * Selects a session that has not expired. The TTL index removes expired ones only after a while.
   *
   * @param id the session ID
   * @return the filter
   */
  private static Document active(String id) {
    return new Document(ID, id).append(EXPIRE_AT, new Document("$gte", Date.from(Instant.now())));
  }

  /**
   * Compares two states of a session.
   *
   * @param stored the state as loaded or last saved
   * @param current the state to save
   * @return the update operators that lead from one to the other, empty without differences
   */
  private static Document changes(Document stored, Document current) {
    Document set = new Document();
    Document unset = new Document();
    for (Map.Entry<String, Object> field : current.entrySet()) {
      if (!NOT_COMPARED.contains(field.getKey())
          && !Objects.equals(field.getValue(), stored.get(field.getKey()))) {
        set.put(field.getKey(), field.getValue());
      }
    }
    Document storedAttributes = stored.get(ATTRIBUTES, Document.class);
    Document currentAttributes = current.get(ATTRIBUTES, Document.class);
    // The library replaces dots in attribute names, so each name is one step of the path.
    currentAttributes.forEach((name, value) -> {
      if (!value.equals(storedAttributes.get(name))) {
        set.put(ATTRIBUTES + "." + name, value);
      }
    });
    for (String name : storedAttributes.keySet()) {
      if (!currentAttributes.containsKey(name)) {
        unset.put(ATTRIBUTES + "." + name, "");
      }
    }
    Document changes = new Document();
    if (!set.isEmpty()) {
      changes.put("$set", set);
    }
    if (!unset.isEmpty()) {
      changes.put("$unset", unset);
    }
    return changes;
  }

  /**
   * Keeps the state of a session in memory.
   *
   * @param session the session
   * @param state its document
   */
  private static void remember(MongoSession session, Document state) {
    session.setAttribute(STORED_STATE, state);
  }

  /**
   * Converts a session to its document, without the remembered state.
   *
   * @param session the session
   * @return the document
   */
  private Document toDocument(MongoSession session) {
    @Nullable Document state = session.getAttribute(STORED_STATE);
    session.removeAttribute(STORED_STATE);
    try {
      return (Document)
          Objects.requireNonNull(
              converter.convert(
                  session,
                  TypeDescriptor.valueOf(MongoSession.class),
                  TypeDescriptor.valueOf(Document.class)));
    } finally {
      if (state != null) {
        remember(session, state);
      }
    }
  }
}
