package de.vera.next.catalog.internal;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of the catalog at start-up (037 data-model.md): valid templates are unique by
 * sum, group and title, adopted ones by article; a position has at most one open proposal (048);
 * history and proposals end through a TTL index. Only the web application creates them; the
 * retention process may not touch these collections.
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
        .createIndex(new Index().on("occurredAt", Sort.Direction.DESC));
    for (String collection : List.of(TemplateHistory.COLLECTION, ProposalStore.COLLECTION)) {
      mongo
          .indexOps(collection)
          .createIndex(
              new Index()
                  .on(ProposalStore.EXPIRES_AT, Sort.Direction.ASC)
                  .expire(0, TimeUnit.SECONDS));
    }
    mongo
        .indexOps(ProposalStore.COLLECTION)
        .createIndex(
            new Index().on(ProposalStore.OPEN_POSITION, Sort.Direction.ASC).unique().sparse());
    for (String field : List.of(ProposalStore.STATUS, ProposalStore.PROPOSED_BY)) {
      mongo
          .indexOps(ProposalStore.COLLECTION)
          .createIndex(
              new Index()
                  .on(field, Sort.Direction.ASC)
                  .on(ProposalStore.PROPOSED_AT, Sort.Direction.ASC));
    }
    mongo
        .indexOps(AssignmentStore.COLLECTION)
        .createIndex(new Index().on(AssignmentStore.MANDATE_ID, Sort.Direction.ASC));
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
