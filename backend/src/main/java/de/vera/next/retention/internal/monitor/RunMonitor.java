package de.vera.next.retention.internal.monitor;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import de.vera.next.retention.internal.RetentionEvents;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Watches the retention runs from the web application (spec 004 FR-009, edge case "Ausfall der
 * täglichen Prüfung"; research R13; plan T-L9).
 *
 * <p>If no successful or waiting run started for more than 36 hours, it records {@code
 * RETENTION_RUN_MISSED} at most once per calendar day and writes an ERROR line for the separate log
 * system. Before the first run, the time since the monitor first looked counts.
 */
@Component
@ConditionalOnProperty(
    name = RetentionCommand.PROCESS,
    havingValue = "false",
    matchIfMissing = true)
public class RunMonitor {

  private static final Logger LOG = LoggerFactory.getLogger(RunMonitor.class);

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** A run is missing after this time (FR-009). */
  static final Duration MISSED_AFTER = Duration.ofHours(36);

  private final MongoTemplate mongo;
  private final RetentionEvents events;
  private final Clock clock;

  /**
   * Creates the monitor.
   *
   * @param mongo database access
   * @param events the security events
   * @param clock time source
   */
  RunMonitor(MongoTemplate mongo, RetentionEvents events, Clock clock) {
    this.mongo = mongo;
    this.events = events;
    this.clock = clock;
  }

  /** Checks every hour. */
  @Scheduled(cron = "0 15 * * * *", zone = "Europe/Berlin")
  void scheduled() {
    check();
  }

  /**
   * Checks once and reports a missing run.
   *
   * @return whether a missing run was reported now
   */
  public boolean check() {
    Instant now = clock.instant();
    mongo.upsert(
        Query.query(where("_id").is("state")),
        new Update().setOnInsert("monitorSince", Date.from(now)),
        RetentionCollections.STATE);
    // `restored` may have created the state without the start of the watch.
    mongo.updateFirst(
        Query.query(where("_id").is("state").and("monitorSince").exists(false)),
        new Update().set("monitorSince", Date.from(now)),
        RetentionCollections.STATE);
    Document state = mongo.findById("state", Document.class, RetentionCollections.STATE);
    Date monitorSince = state == null ? null : state.getDate("monitorSince");
    Instant since = monitorSince == null ? now : monitorSince.toInstant();
    Document last =
        mongo.findOne(
            Query.query(
                    where("outcome")
                        .in("SUCCEEDED", "WAITING_FOR_APPROVAL", "WAITING_FOR_HOLD_CONFIRMATION"))
                .with(Sort.by(Sort.Direction.DESC, "startedAt"))
                .limit(1),
            Document.class,
            RetentionCollections.RUNS);
    Instant base = last == null ? since : last.getDate("startedAt").toInstant();
    if (!now.isAfter(base.plus(MISSED_AFTER))) {
      return false;
    }
    String today = LocalDate.ofInstant(now, BERLIN).toString();
    // Claimed with one conditional write, so of several instances exactly one reports per day.
    long claimed =
        mongo
            .updateFirst(
                Query.query(where("_id").is("state").and("lastMissedReportOn").ne(today)),
                new Update().set("lastMissedReportOn", today),
                RetentionCollections.STATE)
            .getModifiedCount();
    if (claimed != 1) {
      return false;
    }
    LOG.error(
        "Löschlauf ausgeblieben: kein erfolgreicher oder wartender Lauf seit mehr als 36 Stunden");
    events.system(SecurityEventType.RETENTION_RUN_MISSED, Map.of());
    return true;
  }
}
