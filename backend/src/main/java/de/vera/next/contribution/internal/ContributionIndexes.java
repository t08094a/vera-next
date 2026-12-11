package de.vera.next.contribution.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of the contribution module at start-up (009 research R6): TTL on {@code
 * expiresAt} of history and runs, the order of the history and the lookup of runs per fiscal year.
 * Only the web application creates them.
 */
@Component
@ConditionalOnWebApplication
class ContributionIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  ContributionIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; idempotent. */
  @Override
  public void start() {
    for (String collection :
        new String[] {ContributionCollections.HISTORY, ContributionCollections.RUNS}) {
      mongo
          .indexOps(collection)
          .createIndex(new Index().on("expiresAt", Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
    }
    mongo
        .indexOps(ContributionCollections.HISTORY)
        .createIndex(new Index().on("occurredAt", Sort.Direction.DESC));
    mongo
        .indexOps(ContributionCollections.RUNS)
        .createIndex(
            new Index()
                .on("fiscalYearStart", Sort.Direction.ASC)
                .on("createdAt", Sort.Direction.DESC));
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
