package de.vera.next.office.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Creates the collection of the notices and its indexes at start-up (046 data-model.md): both lists
 * in their order, the notices of a mandate and the expiry of completed ones. Only the web
 * application creates them; the retention process has no rights on the collection.
 */
@Component
@ConditionalOnWebApplication
class NoticeIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  NoticeIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates collection and indexes; idempotent. */
  @Override
  public void start() {
    // The collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(NoticeStore.COLLECTION)) {
      mongo.createCollection(NoticeStore.COLLECTION);
    }
    IndexOperations indexes = mongo.indexOps(NoticeStore.COLLECTION);
    for (NoticeFilter filter : NoticeFilter.values()) {
      indexes.createIndex(
          new Index()
              .on(Notice.STATUS_FIELD, Sort.Direction.ASC)
              .on(filter.sortField(), Sort.Direction.DESC)
              .on("_id", Sort.Direction.ASC));
    }
    indexes.createIndex(new Index().on(Notice.MANDATE_ID, Sort.Direction.ASC));
    indexes.createIndex(
        new Index().on(Notice.EXPIRES_AT, Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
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
