package de.vera.next.audit.internal;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Security events in MongoDB collection {@code security_events} plus a structured log line (FR-037,
 * FR-061, research R17).
 *
 * <p>Runs outside any business transaction ({@link Propagation#NOT_SUPPORTED}), so the event stays
 * when the business change is rolled back. The log line carries type, user, correlation ID and the
 * number of affected mandates, never content.
 */
@Component
class MongoSecurityEventLog implements SecurityEventLog {

  /** Collection of the security events. */
  static final String COLLECTION = "security_events";

  /** Logger for the structured security log; forwarded by the platform in production. */
  private static final Logger SECURITY_LOG = LoggerFactory.getLogger("vera.security");

  /** Logger for technical failures. */
  private static final Logger LOG = LoggerFactory.getLogger(MongoSecurityEventLog.class);

  private final MongoTemplate mongo;

  /**
   * Creates the log.
   *
   * @param mongo database access
   */
  MongoSecurityEventLog(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores the event and writes the log line.
   *
   * @param event the event
   */
  @Override
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public void record(SecurityEvent event) {
    try {
      mongo.insert(document(event), COLLECTION);
    } catch (DataAccessException e) {
      LOG.error(
          "security_event_not_recorded type={} correlationId={} cause={}",
          event.type(),
          event.correlationId(),
          e.getClass().getSimpleName());
      throw new SecurityEventNotRecordedException(event.type(), e);
    }
    SECURITY_LOG
        .atInfo()
        .setMessage("security_event type={} userId={} correlationId={} subjects={}")
        .addArgument(event.type())
        .addArgument(event.userId())
        .addArgument(event.correlationId())
        .addArgument(event.subjectIds().size())
        .addKeyValue("event.type", event.type().name())
        .addKeyValue("user.id", event.userId())
        .addKeyValue("correlation.id", event.correlationId())
        .log();
  }

  /**
   * Builds the stored document; absent values are left out.
   *
   * @param event the event
   * @return the document
   */
  private static Document document(SecurityEvent event) {
    Document document =
        new Document("_id", UUID.randomUUID())
            .append("occurredAt", Date.from(event.occurredAt()))
            .append("type", event.type().name());
    if (event.userId() != null) {
      document.append("userId", event.userId().value());
    }
    if (event.sourceAddress() != null) {
      document.append("sourceAddress", event.sourceAddress());
    }
    if (event.correlationId() != null) {
      document.append("correlationId", event.correlationId());
    }
    if (!event.subjectIds().isEmpty()) {
      document.append("subjectIds", event.subjectIds());
    }
    if (event.factor() != null) {
      document.append("factor", event.factor().name());
    }
    if (!event.details().isEmpty()) {
      document.append("details", new Document(event.details()));
    }
    if (event.expiresAt() != null) {
      document.append("expiresAt", Date.from(event.expiresAt()));
    }
    return document;
  }
}
