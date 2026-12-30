package de.vera.next.mandate.internal.transfer;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.stereotype.Component;

/**
 * Creates the collection of the transfers and its indexes at start-up (049 data-model.md): one open
 * transfer per mandate, the lists of both people and of the staff, and the expiry of decided ones.
 * Only the web application creates them; the retention process has no rights on the collection.
 */
@Component
@ConditionalOnWebApplication
class TransferIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  TransferIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates collection and indexes; idempotent. */
  @Override
  public void start() {
    // The collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(TransferStore.COLLECTION)) {
      mongo.createCollection(TransferStore.COLLECTION);
    }
    IndexOperations indexes = mongo.indexOps(TransferStore.COLLECTION);
    indexes.createIndex(
        new Index()
            .named("one_open_transfer_per_mandate")
            .on(TransferStore.MANDATE_IDS, Sort.Direction.ASC)
            .unique()
            .partial(
                PartialIndexFilter.of(
                    where(Transfer.STATUS_FIELD).is(TransferStatus.OPEN.name()))));
    for (String field : List.of(Transfer.FROM_FIELD, Transfer.TO_FIELD, Transfer.BY_STAFF)) {
      indexes.createIndex(
          new Index().on(field, Sort.Direction.ASC).on(Transfer.OFFERED_AT, Sort.Direction.DESC));
    }
    indexes.createIndex(
        new Index().on(Transfer.EXPIRES_AT, Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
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
