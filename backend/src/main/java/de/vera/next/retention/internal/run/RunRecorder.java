package de.vera.next.retention.internal.run;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * Records of the retention runs, without contents (spec 004 FR-009; data-model.md:
 * retention_runs.startedAt, retention_runs.finishedAt, retention_runs.outcome,
 * retention_runs.counts, retention_runs.deferredByHold, retention_runs.errorCode; research R13).
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class RunRecorder {

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  RunRecorder(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores the record of a finished run and removes records older than 400 days.
   *
   * @param result the result of the run
   */
  void record(RunResult result) {
    Document counts =
        new Document("reduced", result.reduced())
            .append("restricted", result.restricted())
            .append("erased", result.erased())
            .append("residuesErased", result.residuesErased())
            .append("recordsExpired", result.recordsExpired())
            .append("holdsLifted", result.holdsLifted());
    Document run =
        new Document("_id", UUID.randomUUID().toString())
            .append("startedAt", Date.from(result.startedAt()))
            .append("finishedAt", Date.from(result.finishedAt()))
            .append("outcome", result.outcome().name())
            .append("counts", counts)
            .append("deferredByHold", result.deferredByHold())
            .append("pendingRestrictions", result.pendingRestrictions())
            .append("restrictionEnabled", result.restrictionEnabled());
    if (result.errorCode() != null) {
      run.append("errorCode", result.errorCode());
    }
    mongo.insert(run, RetentionCollections.RUNS);
    mongo.remove(
        Query.query(
            where("startedAt").lt(Date.from(result.finishedAt().minus(RetentionApprovals.KEPT)))),
        RetentionCollections.RUNS);
  }

  /**
   * Returns the last recorded run.
   *
   * @return the record, or {@code null} before the first run
   */
  @Nullable Document last() {
    return mongo.findOne(
        new Query().with(Sort.by(Sort.Direction.DESC, "startedAt")).limit(1),
        Document.class,
        RetentionCollections.RUNS);
  }

  /**
   * Returns the start of the last successful run.
   *
   * @return the time, or {@code null}
   */
  @Nullable Instant lastSuccessful() {
    Document run =
        mongo.findOne(
            Query.query(where("outcome").is(RunResult.Outcome.SUCCEEDED.name()))
                .with(Sort.by(Sort.Direction.DESC, "startedAt"))
                .limit(1),
            Document.class,
            RetentionCollections.RUNS);
    return run == null ? null : run.getDate("startedAt").toInstant();
  }
}
