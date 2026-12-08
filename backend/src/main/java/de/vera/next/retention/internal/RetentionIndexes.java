package de.vera.next.retention.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes and the guard document of the retention module at start (data-model.md 004).
 *
 * <p>The web application may only use its own collections; indexes of the deletion records are
 * created by the retention process, which alone may access them (research R2).
 */
@Component
class RetentionIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private final boolean retentionProcess;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param retentionProcess whether this is the retention process
   */
  RetentionIndexes(
      MongoTemplate mongo, @Value("${vera.retention.process:false}") boolean retentionProcess) {
    this.mongo = mongo;
    this.retentionProcess = retentionProcess;
  }

  /** Creates indexes and the guard; existing ones are kept. */
  @Override
  public void start() {
    mongo
        .indexOps(RetentionCollections.RUNS)
        .createIndex(new Index().on("startedAt", Sort.Direction.DESC));
    mongo.upsert(
        Query.query(where("_id").is(RetentionCollections.GUARD)),
        new Update().setOnInsert("seq", 0L),
        Document.class,
        RetentionCollections.STATE);
    if (retentionProcess) {
      mongo
          .indexOps(RetentionCollections.RECORDS)
          .createIndex(new Index().on("deleteFrom", Sort.Direction.ASC));
    }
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
