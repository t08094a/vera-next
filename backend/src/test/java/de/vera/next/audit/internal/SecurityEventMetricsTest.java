package de.vera.next.audit.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.UserId;
import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Counters of the security events (035 FR-001, FR-003, FR-004, data-model.md). */
class SecurityEventMetricsTest {

  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private final MongoTemplate mongo = mock(MongoTemplate.class);
  private final MongoSecurityEventLog events =
      new MongoSecurityEventLog(mongo, new SecurityEventMetrics(meters));

  /** Ends the simulated transaction. */
  @AfterEach
  void endTransaction() {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.clear();
    }
  }

  /**
   * An event with user and source address.
   *
   * @param type the type
   * @return the event
   */
  private static SecurityEvent event(SecurityEventType type) {
    return new SecurityEvent(
        Instant.parse("2026-12-27T10:00:00Z"),
        type,
        UserId.random(),
        "203.0.113.7",
        "corr-1",
        List.of("m-1"),
        null);
  }

  /**
   * The count of a type.
   *
   * @param type the type
   * @return the count
   */
  private double count(SecurityEventType type) {
    return meters.get("vera.security.events").tag("type", type.name()).counter().count();
  }

  /**
   * The number of events that could not be stored.
   *
   * @return the count
   */
  private double unrecorded() {
    return meters.get("vera.security.events.unrecorded").counter().count();
  }

  /** The first event of a type is visible as an increase only if the counter existed before. */
  @Test
  @DisplayName("jede Ereignisart ist ab Start mit 0 vorhanden, nur mit ihrer Art bezeichnet")
  void startsAtZero() {
    assertThat(meters.get("vera.security.events").counters())
        .hasSize(SecurityEventType.values().length)
        .allMatch(counter -> counter.count() == 0);
    assertThat(unrecorded()).isZero();
    assertThat(meters.getMeters())
        .flatExtracting(meter -> meter.getId().getTags())
        .extracting(Tag::getKey)
        .containsOnly("type");
  }

  /** A stored event counts once, for its type only, and adds no series. */
  @Test
  @DisplayName("gespeichertes Ereignis zählt bei seiner Art, ohne neue Messreihe")
  void countsStoredEvent() {
    List<Meter> before = meters.getMeters();

    events.record(event(SecurityEventType.LOGIN_FAILED));

    assertThat(count(SecurityEventType.LOGIN_FAILED)).isEqualTo(1);
    assertThat(count(SecurityEventType.LOGIN_SUCCEEDED)).isZero();
    assertThat(meters.getMeters()).hasSameSizeAs(before);
  }

  /** An event of a transaction counts after the commit, never after a rollback. */
  @Test
  @DisplayName("Ereignis einer Transaktion zählt erst nach dem Commit")
  void countsAfterCommit() {
    TransactionSynchronizationManager.initSynchronization();
    TransactionSynchronizationManager.setActualTransactionActive(true);

    events.recordInTransaction(event(SecurityEventType.ROLE_GRANTED));

    assertThat(count(SecurityEventType.ROLE_GRANTED)).isZero();
    TransactionSynchronizationManager.getSynchronizations()
        .forEach(TransactionSynchronization::afterCommit);
    assertThat(count(SecurityEventType.ROLE_GRANTED)).isEqualTo(1);
  }

  /** An event the database refused counts as lost, not as event. */
  @Test
  @DisplayName("nicht gespeichertes Ereignis zählt getrennt")
  void countsUnrecordedEvent() {
    when(mongo.insert(any(Document.class), anyString()))
        .thenThrow(new DataAccessResourceFailureException("down"));

    assertThatThrownBy(() -> events.record(event(SecurityEventType.LOGIN_FAILED)))
        .isInstanceOf(SecurityEventNotRecordedException.class);

    assertThat(unrecorded()).isEqualTo(1);
    assertThat(count(SecurityEventType.LOGIN_FAILED)).isZero();
  }
}
