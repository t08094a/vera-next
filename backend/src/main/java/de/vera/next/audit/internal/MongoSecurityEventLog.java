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
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Security events in MongoDB collection {@code security_events} plus a structured log line (FR-037,
 * FR-061, research R17).
 *
 * <p>{@link #record} runs outside any business transaction ({@link Propagation#NOT_SUPPORTED}), so
 * the event stays when the business change is rolled back (for example refused actions). {@link
 * #recordInTransaction} joins the running transaction, for events that describe a change which took
 * effect (002 FR-021). The log line carries type, correlation ID and the number of affected
 * mandates, never the user or content; the correlation ID leads to the stored event (035 FR-017).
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
  private final SecurityEventMetrics metrics;

  /**
   * Creates the log.
   *
   * @param mongo database access
   * @param metrics counters of the events
   */
  MongoSecurityEventLog(MongoTemplate mongo, SecurityEventMetrics metrics) {
    this.mongo = mongo;
    this.metrics = metrics;
  }

  /**
   * Stores the event and writes the log line.
   *
   * @param event the event
   */
  @Override
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  public void record(SecurityEvent event) {
    store(event);
    stored(event);
  }

  /**
   * Stores the event in the running transaction; the log line follows the commit.
   *
   * @param event the event
   */
  @Override
  public void recordInTransaction(SecurityEvent event) {
    // Checked here instead of @Transactional(MANDATORY), so test spies can stub the method; the
    // insert joins the running transaction through the template.
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      throw new IllegalTransactionStateException("recordInTransaction needs a running transaction");
    }
    store(event);
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            stored(event);
          }
        });
  }

  /**
   * Inserts the document of the event.
   *
   * @param event the event
   * @throws SecurityEventNotRecordedException if the database refuses it
   */
  private void store(SecurityEvent event) {
    try {
      mongo.insert(document(event), COLLECTION);
    } catch (DataAccessException e) {
      metrics.notRecorded();
      LOG.error(
          "security_event_not_recorded type={} correlationId={} cause={}",
          event.type(),
          event.correlationId(),
          e.getClass().getSimpleName());
      throw new SecurityEventNotRecordedException(event.type(), e);
    }
  }

  /**
   * Counts a stored event and writes its log line.
   *
   * @param event the event
   */
  private void stored(SecurityEvent event) {
    metrics.recorded(event.type());
    logLine(event);
  }

  /**
   * Writes the structured log line of a stored event.
   *
   * @param event the event
   */
  private static void logLine(SecurityEvent event) {
    SECURITY_LOG
        .atInfo()
        .setMessage("security_event type={} correlationId={} subjects={}")
        .addArgument(event.type())
        .addArgument(event.correlationId())
        .addArgument(event.subjectIds().size())
        .addKeyValue("event.type", event.type().name())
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
