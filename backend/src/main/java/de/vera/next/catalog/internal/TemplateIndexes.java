package de.vera.next.catalog.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of the catalog at start-up (037 data-model.md): valid templates are unique by
 * sum, group and title, adopted ones by article; the history ends through a TTL index. Only the web
 * application creates them; the retention process may not touch these collections.
 */
@Component
@ConditionalOnWebApplication
class TemplateIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  TemplateIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; idempotent. */
  @Override
  public void start() {
    for (String field : new String[] {StoredTemplate.ACTIVE_KEY, StoredTemplate.LEGACY_ARTICLE}) {
      mongo
          .indexOps(TemplateStore.COLLECTION)
          .createIndex(new Index().on(field, Sort.Direction.ASC).unique().sparse());
    }
    mongo
        .indexOps(TemplateHistory.COLLECTION)
        .createIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps(TemplateHistory.COLLECTION)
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
