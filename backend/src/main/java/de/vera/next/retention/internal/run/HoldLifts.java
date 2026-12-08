package de.vera.next.retention.internal.run;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.retention.internal.RetentionEvents;
import de.vera.next.shared.TransactionRetries;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Lets requested liftings of holds take effect (spec 004 FR-011, US2 scenario 3; research R10; plan
 * T-L4).
 *
 * <p>A hold is removed only when its {@code liftEffectiveAt} has passed and the run has itself seen
 * the same request for at least 7 days (data-model.md: retention_observations.liftObservations).
 * The web application cannot read or write these observations, so a time it writes cannot shorten
 * the period. A revoked or newly requested lifting starts again. Removing the hold, the guard and
 * the event form one transaction; the hold is removed only if the request is still the observed
 * one.
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class HoldLifts {

  /** Period of own observation before a lifting takes effect. */
  static final Duration LIFT_DELAY = Duration.ofDays(7);

  /** Attempts after write conflicts. */
  private static final int MAX_ATTEMPTS = 5;

  private final MongoTemplate mongo;
  private final HoldGuard guard;
  private final Observations observations;
  private final RetentionEvents events;
  private final TransactionTemplate transactions;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param guard the guard
   * @param observations what only the run knows
   * @param events the security events
   * @param transactionManager the MongoDB transaction manager
   */
  HoldLifts(
      MongoTemplate mongo,
      HoldGuard guard,
      Observations observations,
      RetentionEvents events,
      PlatformTransactionManager transactionManager) {
    this.mongo = mongo;
    this.guard = guard;
    this.observations = observations;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /**
   * Observes requested liftings and removes the holds whose lifting takes effect.
   *
   * @param now the start of the run
   * @return the number of removed holds
   */
  int apply(Instant now) {
    Map<String, Observations.Lift> seen = observations.lifts();
    Set<String> requested = new HashSet<>();
    int lifted = 0;
    for (Document hold :
        mongo.find(
            Query.query(where("liftRequestedAt").exists(true)),
            Document.class,
            RetentionCollections.HOLDS)) {
      String id = hold.getString("_id");
      requested.add(id);
      Instant requestedAt = hold.getDate("liftRequestedAt").toInstant();
      Date claimed = hold.getDate("liftEffectiveAt");
      Instant effectiveAt = claimed == null ? requestedAt.plus(LIFT_DELAY) : claimed.toInstant();
      Observations.Lift lift = seen.get(id);
      if (lift == null || !lift.requestedAt().equals(requestedAt)) {
        observations.liftSeen(id, requestedAt, now);
      } else if (!now.isBefore(effectiveAt)
          && !now.isBefore(lift.firstSeenAt().plus(LIFT_DELAY))
          && remove(hold, requestedAt)) {
        observations.forgetLift(id);
        lifted++;
      }
    }
    for (String id : seen.keySet()) {
      if (!requested.contains(id)) {
        observations.forgetLift(id);
      }
    }
    return lifted;
  }

  /**
   * Removes a hold if its lifting is still the observed one, with guard and event.
   *
   * @param hold the hold
   * @param requestedAt the observed request
   * @return whether removed
   */
  private boolean remove(Document hold, Instant requestedAt) {
    for (int attempt = 1; ; attempt++) {
      try {
        return Boolean.TRUE.equals(
            transactions.execute(status -> {
              guard.touch();
              long removed =
                  mongo
                      .remove(
                          Query.query(
                              where("_id")
                                  .is(hold.getString("_id"))
                                  .and("liftRequestedAt")
                                  .is(Date.from(requestedAt))),
                          RetentionCollections.HOLDS)
                      .getDeletedCount();
              if (removed == 1) {
                events.systemInTransaction(SecurityEventType.DELETION_HOLD_LIFTED, details(hold));
              }
              return removed == 1;
            }));
      } catch (DataIntegrityViolationException | TransientDataAccessException conflict) {
        if (attempt == MAX_ATTEMPTS) {
          throw conflict;
        }
        TransactionRetries.pauseAfter(attempt);
      }
    }
  }

  /**
   * The details of the event: scope and, for a mandate, its number; never the note.
   *
   * @param hold the hold
   * @return the details
   */
  private static Map<String, String> details(Document hold) {
    Map<String, String> details = new LinkedHashMap<>();
    details.put(SecurityEvent.DETAIL_SCOPE, hold.getString("scope"));
    Integer number = hold.getInteger("mandateNumber");
    if (number != null) {
      details.put(SecurityEvent.DETAIL_MANDATE_NUMBER, Integer.toString(number));
    }
    return details;
  }
}
