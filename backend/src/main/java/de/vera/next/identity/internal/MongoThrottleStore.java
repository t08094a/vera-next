package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Failure counters in MongoDB collection {@code login_throttles} with TTL (research R6). */
@Component
class MongoThrottleStore implements ThrottleStore {

  /** Collection of the counters. */
  static final String COLLECTION = "login_throttles";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  MongoThrottleStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Finds a counter.
   *
   * @param id the counter ID
   * @return the counter
   */
  @Override
  public Optional<ThrottleState> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(MongoThrottleStore::state);
  }

  /**
   * Stores a counter.
   *
   * @param state the counter
   */
  @Override
  public void save(ThrottleState state) {
    mongo.save(document(state), COLLECTION);
  }

  /**
   * Removes a counter.
   *
   * @param id the counter ID
   */
  @Override
  public void delete(String id) {
    mongo.remove(Query.query(where("_id").is(id)), COLLECTION);
  }

  /**
   * Increases the failures with one atomic update.
   *
   * @param id the counter ID
   * @param now time of the failure
   * @param expireAt new expiry
   * @return the counter after the increase
   */
  @Override
  public ThrottleState increment(String id, Instant now, Instant expireAt) {
    Document updated =
        mongo.findAndModify(
            Query.query(where("_id").is(id)),
            new Update()
                .inc("failures", 1)
                .set("lastFailureAt", Date.from(now))
                .set("expireAt", Date.from(expireAt))
                .setOnInsert("nextAllowedAt", Date.from(now)),
            FindAndModifyOptions.options().upsert(true).returnNew(true),
            Document.class,
            COLLECTION);
    if (updated == null) {
      throw new IllegalStateException("Upsert of a failure counter returned nothing");
    }
    return state(updated);
  }

  /**
   * Converts a stored counter.
   *
   * @param document the document
   * @return the counter
   */
  private static ThrottleState state(Document document) {
    return new ThrottleState(
        document.getString("_id"),
        document.getInteger("failures"),
        document.getDate("lastFailureAt").toInstant(),
        document.getDate("nextAllowedAt").toInstant(),
        document.getDate("expireAt").toInstant());
  }

  /**
   * Converts a counter for storage.
   *
   * @param state the counter
   * @return the document
   */
  private static Document document(ThrottleState state) {
    return new Document("_id", state.id())
        .append("failures", state.failures())
        .append("lastFailureAt", Date.from(state.lastFailureAt()))
        .append("nextAllowedAt", Date.from(state.nextAllowedAt()))
        .append("expireAt", Date.from(state.expireAt()));
  }
}
