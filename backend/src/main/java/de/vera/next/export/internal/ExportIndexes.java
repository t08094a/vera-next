package de.vera.next.export.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of {@code exports} at start of the web application (005 data-model.md:
 * exports.status, exports.removeAt): at most one running export in the instance, and removal of the
 * documents 24 hours after their file expired.
 */
@Component
@ConditionalOnWebApplication
class ExportIndexes implements SmartLifecycle {

  /** Name of the unique index of the running export. */
  static final String ONE_RUNNING = "oneRunningExport";

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  ExportIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; existing ones are kept. */
  @Override
  public void start() {
    mongo
        .indexOps(ExportCollections.EXPORTS)
        .createIndex(
            new Index()
                .on("status", Sort.Direction.ASC)
                .unique()
                .named(ONE_RUNNING)
                .partial(
                    PartialIndexFilter.of(Criteria.where("status").is(ExportCollections.RUNNING))));
    mongo
        .indexOps(ExportCollections.EXPORTS)
        .createIndex(new Index().on("removeAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    mongo
        .indexOps(ExportCollections.EXPORTS)
        .createIndex(
            new Index()
                .on("requestedBy", Sort.Direction.ASC)
                .on("requestedAt", Sort.Direction.DESC));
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
   * @return whether started
   */
  @Override
  public boolean isRunning() {
    return running;
  }
}
