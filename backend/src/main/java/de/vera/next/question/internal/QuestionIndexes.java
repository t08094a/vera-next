package de.vera.next.question.internal;

import java.util.concurrent.TimeUnit;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.stereotype.Component;

/**
 * Creates the collection of the questions and its indexes at start-up (050 data-model.md): the
 * lists of both sides in their order, the news, the questions about a mandate and the expiry. Only
 * the web application creates them; the retention process has no rights on the collection.
 */
@Component
@ConditionalOnWebApplication
class QuestionIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  QuestionIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates collection and indexes; idempotent. */
  @Override
  public void start() {
    // The collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(QuestionStore.COLLECTION)) {
      mongo.createCollection(QuestionStore.COLLECTION);
    }
    IndexOperations indexes = mongo.indexOps(QuestionStore.COLLECTION);
    indexes.createIndex(
        ascending(Question.ASKED_BY)
            .on(Question.CHANGED_AT, Sort.Direction.DESC)
            .on("_id", Sort.Direction.ASC));
    indexes.createIndex(
        ascending(Question.STATUS_FIELD)
            .on(Question.SINCE_FIELD, Sort.Direction.ASC)
            .on("_id", Sort.Direction.ASC));
    indexes.createIndex(ascending(Question.ASKED_BY).on(Question.UNREAD_FIELD, Sort.Direction.ASC));
    indexes.createIndex(ascending(Question.MANDATE_ID));
    indexes.createIndex(ascending(Question.EXPIRES_AT).expire(0, TimeUnit.SECONDS));
    running = true;
  }

  /**
   * Starts an index.
   *
   * @param field its first field
   * @return the index
   */
  private static Index ascending(String field) {
    return new Index().on(field, Sort.Direction.ASC);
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
