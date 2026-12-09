package de.vera.next.organisation.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of the change history at start-up (006 data-model.md: Indizes): TTL on {@code
 * expiresAt} (FR-016) and the order of the list. Only the web application creates them; the
 * retention process runs with a database role that may not touch these collections.
 */
@Component
@ConditionalOnWebApplication
class OrganisationIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  OrganisationIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; idempotent. */
  @Override
  public void start() {
    mongo
        .indexOps(OrganisationCollections.HISTORY)
        .createIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps(OrganisationCollections.HISTORY)
        .createIndex(new Index().on("occurredAt", Sort.Direction.DESC));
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
   * @return {@code true} after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }
}
