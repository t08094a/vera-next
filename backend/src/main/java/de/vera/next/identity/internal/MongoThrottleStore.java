package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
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
   * Extends the waiting time with {@code $max}, so a concurrent failure never shortens it and the
   * failures stay as counted.
   *
   * @param id the counter ID
   * @param until the end of the waiting time
   */
  @Override
  public void extendWait(String id, Instant until) {
    mongo.updateFirst(
        Query.query(where("_id").is(id)),
        new Update().max("nextAllowedAt", Date.from(until)),
        COLLECTION);
  }

  /**
   * Claims the path with one upsert whose filter requires no wait and no running claim. If the
   * counter exists but does not match, the upsert collides with its ID: the path is not free. The
   * expiry is raised to the end of the claim, so the TTL index cannot remove a claimed counter.
   *
   * @param id the counter ID
   * @param token identifies the claim
   * @param now the current time
   * @param until end of the claim
   * @return true if claimed
   */
  @Override
  public boolean claim(String id, String token, Instant now, Instant until) {
    Date current = Date.from(now);
    try {
      mongo.upsert(
          Query.query(
              where("_id")
                  .is(id)
                  .and("nextAllowedAt")
                  .lte(current)
                  .orOperator(
                      where("claimedUntil").exists(false), where("claimedUntil").lte(current))),
          new Update()
              .set("claimedUntil", Date.from(until))
              .set("claimToken", token)
              .setOnInsert("failures", 0)
              .setOnInsert("lastFailureAt", current)
              .setOnInsert("nextAllowedAt", current)
              .max("expireAt", Date.from(until)),
          COLLECTION);
      return true;
    } catch (DuplicateKeyException taken) {
      return false;
    }
  }

  /**
   * Releases the claim, only if it is still the given one.
   *
   * @param id the counter ID
   * @param token identifies the claim
   */
  @Override
  public void release(String id, String token) {
    mongo.updateFirst(
        Query.query(where("_id").is(id).and("claimToken").is(token)),
        new Update().unset("claimedUntil").unset("claimToken"),
        COLLECTION);
  }

  /**
   * Sets the failures to zero and ends the waiting time; a running claim stays.
   *
   * @param id the counter ID
   * @param now the current time
   */
  @Override
  public void reset(String id, Instant now) {
    mongo.updateFirst(
        Query.query(where("_id").is(id)),
        new Update().set("failures", 0).set("nextAllowedAt", Date.from(now)),
        COLLECTION);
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
}
