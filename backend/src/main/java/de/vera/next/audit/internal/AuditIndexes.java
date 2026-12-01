package de.vera.next.audit.internal;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of the audit collections at start (data-model.md): change log by mandate and
 * time, security events by mandate and time (read accesses, FR-045).
 */
@Component
class AuditIndexes {

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  AuditIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Ensures the indexes exist; existing identical indexes are left unchanged. */
  @EventListener(ApplicationReadyEvent.class)
  void createIndexes() {
    mongo
        .indexOps(MongoChangeLog.COLLECTION)
        .createIndex(
            new Index().on("subjectId", Sort.Direction.ASC).on("occurredAt", Sort.Direction.ASC));
    mongo
        .indexOps(MongoSecurityEventLog.COLLECTION)
        .createIndex(
            new Index().on("subjectIds", Sort.Direction.ASC).on("occurredAt", Sort.Direction.ASC));
  }
}
