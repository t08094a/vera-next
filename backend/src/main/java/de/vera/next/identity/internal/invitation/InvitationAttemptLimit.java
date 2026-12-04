package de.vera.next.identity.internal.invitation;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.SecurityEvents;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Limit of wrong codes for the whole instance per hour (002 FR-022, research R6; data-model.md:
 * invitation_attempts._id, invitation_attempts.failures, invitation_attempts.limitReported,
 * invitation_attempts.rejectedDuringLimit, invitation_attempts.summaryReported,
 * invitation_attempts.rejectedTotal, invitation_attempts.attackReported,
 * invitation_attempts.expiresAt).
 *
 * <p>Counts only checked wrong codes; from the 100th failure in an hour (UTC hours) every entry is
 * refused unchecked until the hour ends. During that brake no single events are written; the
 * refusals are counted and summarized after the hour. From 10,000 refused entries of an hour one
 * event to be reported to the managing director is written. Counters are removed by TTL 24 hours
 * after the last entry (FR-024). Logins of existing accounts are never affected.
 */
@Component
public class InvitationAttemptLimit implements SmartLifecycle {

  /** Collection of the counters. */
  static final String COLLECTION = "invitation_attempts";

  /** Wrong codes per hour before the brake (FR-022). */
  static final int LIMIT = 100;

  /** Refused entries per hour from which a report is due (FR-022). */
  static final int REPORT = 10_000;

  private static final DateTimeFormatter WINDOW = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH");

  private static final Duration RETENTION = Duration.ofHours(24);

  private final MongoTemplate mongo;
  private final SecurityEvents events;
  private final Clock clock;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param events security events
   * @param clock time source
   */
  InvitationAttemptLimit(MongoTemplate mongo, SecurityEvents events, Clock clock) {
    this.mongo = mongo;
    this.events = events;
    this.clock = clock;
  }

  /** Creates the TTL index at start. */
  @Override
  public void start() {
    mongo
        .indexOps(COLLECTION)
        .createIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    running = true;
  }

  /** Nothing to stop. */
  @Override
  public void stop() {
    running = false;
  }

  /**
   * Tells whether the indexes were created.
   *
   * @return true after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }

  /**
   * Tells whether the brake of the current hour is in force.
   *
   * @return true from the 100th wrong code of the hour
   */
  public boolean braking() {
    Document window = mongo.findById(window(clock.instant()), Document.class, COLLECTION);
    return window != null && window.getInteger("failures", 0) >= LIMIT;
  }

  /**
   * Returns the time until the current hour ends.
   *
   * @return at least one second
   */
  public Duration untilWindowEnd() {
    Instant now = clock.instant();
    Instant end =
        ZonedDateTime.ofInstant(now, ZoneOffset.UTC)
            .truncatedTo(ChronoUnit.HOURS)
            .plusHours(1)
            .toInstant();
    Duration rest = Duration.between(now, end);
    return rest.isNegative() || rest.isZero() ? Duration.ofSeconds(1) : rest;
  }

  /** Counts a wrong code; the first reaching of the limit is recorded. */
  public void wrongCode() {
    Document window = increment(new Update().inc("failures", 1).inc("rejectedTotal", 1));
    if (window.getInteger("failures", 0) >= LIMIT) {
      reportOnce(
          window, "limitReported", SecurityEventType.INVITATION_INSTANCE_LIMIT_REACHED, Map.of());
    }
    reportAttack(window);
  }

  /** Counts an entry refused during the waiting time of a browser. */
  public void refusedByWait() {
    reportAttack(increment(new Update().inc("rejectedTotal", 1)));
  }

  /** Counts an entry refused during the brake, without a single event. */
  public void refusedByBrake() {
    reportAttack(increment(new Update().inc("rejectedDuringLimit", 1).inc("rejectedTotal", 1)));
  }

  /**
   * Writes the summary of every ended hour with a brake, once (FR-022).
   *
   * @return the number of written summaries
   */
  public int summarizeEndedWindows() {
    String current = window(clock.instant());
    List<Document> ended = new ArrayList<>();
    mongo
        .find(
            Query.query(
                new Criteria()
                    .orOperator(where("limitReported").is(true), where("failures").gte(LIMIT))
                    .and("summaryReported")
                    .ne(true)
                    .and("_id")
                    .lt(current)),
            Document.class,
            COLLECTION)
        .forEach(ended::add);
    int written = 0;
    for (Document window : ended) {
      Document claimed =
          mongo.findAndModify(
              Query.query(where("_id").is(window.get("_id")).and("summaryReported").ne(true)),
              new Update().set("summaryReported", true),
              Document.class,
              COLLECTION);
      if (claimed != null) {
        try {
          events.require(
              SecurityEventType.INVITATION_INSTANCE_LIMIT_ENDED,
              null,
              List.of(),
              Map.of(
                  SecurityEvent.DETAIL_ACTOR,
                  "SYSTEM",
                  SecurityEvent.DETAIL_COUNT,
                  Integer.toString(claimed.getInteger("rejectedDuringLimit", 0))),
              null,
              null);
          written++;
        } catch (SecurityEventNotRecordedException lost) {
          // Released again, so a later run writes the summary (second code review of
          // 2026-12-04, finding 5).
          mongo.updateFirst(
              Query.query(where("_id").is(window.get("_id"))),
              new Update().unset("summaryReported"),
              COLLECTION);
        }
      }
    }
    return written;
  }

  /**
   * Applies an update to the counter of the current hour.
   *
   * @param update the update
   * @return the counter after the update
   */
  private Document increment(Update update) {
    Instant now = clock.instant();
    Document window =
        mongo.findAndModify(
            Query.query(where("_id").is(window(now))),
            update.set("expiresAt", Date.from(now.plus(RETENTION))),
            FindAndModifyOptions.options().upsert(true).returnNew(true),
            Document.class,
            COLLECTION);
    return window == null ? new Document() : window;
  }

  /**
   * Writes the report of an attack once per hour from 10,000 refused entries.
   *
   * @param window the counter of the hour
   */
  private void reportAttack(Document window) {
    if (window.getInteger("rejectedTotal", 0) >= REPORT) {
      reportOnce(
          window, "attackReported", SecurityEventType.INVITATION_ATTACK_REPORTABLE, Map.of());
    }
  }

  /**
   * Writes an event for an hour once, marked by a flag of its counter. The hour is the one just
   * counted, not read again from the clock; if the event cannot be written, the flag is released,
   * so a later entry writes it (review of PR #3).
   *
   * @param window the counter of the hour, as just updated
   * @param flag the flag of the counter
   * @param type the event type
   * @param details details of the event
   */
  private void reportOnce(
      Document window, String flag, SecurityEventType type, Map<String, String> details) {
    Object id = window.get("_id");
    if (id == null) {
      return;
    }
    Document claimed =
        mongo.findAndModify(
            Query.query(where("_id").is(id).and(flag).ne(true)),
            new Update().set(flag, true),
            Document.class,
            COLLECTION);
    if (claimed == null) {
      return;
    }
    try {
      events.require(type, null, List.of(), details, null, null);
    } catch (SecurityEventNotRecordedException lost) {
      mongo.updateFirst(Query.query(where("_id").is(id)), new Update().unset(flag), COLLECTION);
    }
  }

  /**
   * Returns the key of the hour of a time.
   *
   * @param time the time
   * @return for example {@code 2026-12-01T14}
   */
  static String window(Instant time) {
    // UTC, so the repeated hour when clocks go back is a window of its own (second code review of
    // 2026-12-04, finding 6).
    return WINDOW.format(ZonedDateTime.ofInstant(time, ZoneOffset.UTC));
  }
}
