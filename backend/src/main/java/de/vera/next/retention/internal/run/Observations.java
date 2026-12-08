package de.vera.next.retention.internal.run;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * What only the retention run knows and the web application can neither read nor change
 * (data-model.md: retention_observations; research R2, R10): the first approval, the first run with
 * restriction and when the run first saw a requested lifting of a hold.
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class Observations {

  private static final String RUN = "run";

  /** Field of the observed liftings. */
  private static final String LIFTS = "liftObservations";

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  Observations(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Returns when the first approval was executed (FR-005a).
   *
   * @return the time, or {@code null} before the first approved run
   */
  @Nullable Instant firstApprovalAt() {
    return instant("firstApprovalAt");
  }

  /**
   * Records the first executed approval, once.
   *
   * @param now the time
   */
  void firstApprovalExecuted(Instant now) {
    setOnce("firstApprovalAt", now);
  }

  /**
   * Returns when the first run with restriction switched on took place (FR-010a).
   *
   * @return the time, or {@code null}
   */
  @Nullable Instant restrictionEnabledAt() {
    return instant("restrictionEnabledAt");
  }

  /**
   * Records the first run with restriction, once.
   *
   * @param now the time
   */
  void restrictionEnabled(Instant now) {
    setOnce("restrictionEnabledAt", now);
  }

  /**
   * The requested liftings the run has seen, by hold ID (research R10).
   *
   * @return hold ID to observation
   */
  Map<String, Lift> lifts() {
    Document run = mongo.findById(RUN, Document.class, RetentionCollections.OBSERVATIONS);
    Document lifts = run == null ? null : run.get(LIFTS, Document.class);
    Map<String, Lift> result = new HashMap<>();
    if (lifts != null) {
      for (String id : lifts.keySet()) {
        Document lift = lifts.get(id, Document.class);
        result.put(
            id,
            new Lift(
                lift.getDate("requestedAt").toInstant(), lift.getDate("firstSeenAt").toInstant()));
      }
    }
    return result;
  }

  /**
   * Records that the run sees a requested lifting for the first time.
   *
   * @param holdId the hold
   * @param requestedAt the time of the request as stored by the web application
   * @param now the time of the run
   */
  void liftSeen(String holdId, Instant requestedAt, Instant now) {
    mongo.upsert(
        Query.query(where("_id").is(RUN)),
        new Update()
            .set(
                LIFTS + "." + holdId,
                new Document("requestedAt", Date.from(requestedAt))
                    .append("firstSeenAt", Date.from(now))),
        RetentionCollections.OBSERVATIONS);
  }

  /**
   * Forgets a lifting that took effect or was revoked.
   *
   * @param holdId the hold
   */
  void forgetLift(String holdId) {
    mongo.updateFirst(
        Query.query(where("_id").is(RUN)),
        new Update().unset(LIFTS + "." + holdId),
        RetentionCollections.OBSERVATIONS);
  }

  /**
   * One requested lifting as seen by the run.
   *
   * @param requestedAt the request it belongs to
   * @param firstSeenAt when the run first saw it
   */
  record Lift(Instant requestedAt, Instant firstSeenAt) {}

  /**
   * Reads a time of the observation document.
   *
   * @param field the field
   * @return the time, or {@code null}
   */
  private @Nullable Instant instant(String field) {
    Document run = mongo.findById(RUN, Document.class, RetentionCollections.OBSERVATIONS);
    Date value = run == null ? null : run.getDate(field);
    return value == null ? null : value.toInstant();
  }

  /**
   * Sets a time if it is not set yet.
   *
   * @param field the field
   * @param now the time
   */
  private void setOnce(String field, Instant now) {
    if (instant(field) == null) {
      mongo.upsert(
          Query.query(where("_id").is(RUN)),
          new Update().set(field, Date.from(now)),
          RetentionCollections.OBSERVATIONS);
    }
  }
}
