package de.vera.next.retention.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The state after a restore from a backup (spec 004 FR-016; research R12; data-model.md:
 * retention_state.state.restore). The command {@code restored} starts it, an administrator confirms
 * the holds, and the run removes it when no due deletion without hold is left.
 */
@Component
public class RestoreState {

  /** ID of the state document in {@link RetentionCollections#STATE}. */
  static final String STATE = "state";

  private static final String RESTORE = "restore";
  private static final String STARTED_AT = RESTORE + ".startedAt";
  private static final String CONFIRMED_AT = RESTORE + ".holdsConfirmedAt";

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  RestoreState(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Reads the state.
   *
   * @return the restore, or {@code null} without restore
   */
  public @Nullable Restore current() {
    Document state = mongo.findById(STATE, Document.class, RetentionCollections.STATE);
    Document restore = state == null ? null : state.get(RESTORE, Document.class);
    return restore == null ? null : Restore.of(restore);
  }

  /**
   * Starts a restore (command {@code restored}): sets the start and removes an earlier
   * confirmation, so the holds must be confirmed again.
   *
   * @param now the start
   */
  public void start(Instant now) {
    mongo.upsert(
        Query.query(where("_id").is(STATE)),
        new Update().set(RESTORE, new Document("startedAt", Date.from(now))),
        RetentionCollections.STATE);
  }

  /**
   * Confirms the holds in the running transaction; writes only the fields of the confirmation.
   *
   * @param user the administrator
   * @param name the user name of the administrator
   * @param now the time
   * @return the changed restore, or {@code null} if there is no restore or it is already confirmed
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public @Nullable Document confirm(UserId user, String name, Instant now) {
    Document changed =
        mongo.findAndModify(
            Query.query(where("_id").is(STATE).and(STARTED_AT).exists(true))
                .addCriteria(where(CONFIRMED_AT).exists(false)),
            new Update()
                .set(CONFIRMED_AT, Date.from(now))
                .set(RESTORE + ".holdsConfirmedBy", user.value())
                .set(RESTORE + ".holdsConfirmedByName", name),
            FindAndModifyOptions.options().returnNew(true),
            Document.class,
            RetentionCollections.STATE);
    return changed == null ? null : changed.get(RESTORE, Document.class);
  }

  /**
   * Ends the restore in the running transaction, unless a new one was started in the meantime.
   *
   * @param startedAt the start of the restore the run has caught up with
   * @return whether the restore was ended
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean complete(Instant startedAt) {
    return mongo
            .updateFirst(
                Query.query(where("_id").is(STATE).and(STARTED_AT).is(Date.from(startedAt))),
                new Update().unset(RESTORE),
                RetentionCollections.STATE)
            .getModifiedCount()
        == 1;
  }

  /**
   * A restore.
   *
   * @param startedAt the start, set by the command {@code restored}
   * @param holdsConfirmedAt the confirmation of the holds, or {@code null}
   */
  public record Restore(Instant startedAt, @Nullable Instant holdsConfirmedAt) {

    /**
     * Reads the stored form.
     *
     * @param restore the subdocument
     * @return the restore
     */
    static Restore of(Document restore) {
      Date confirmed = restore.getDate("holdsConfirmedAt");
      return new Restore(
          restore.getDate("startedAt").toInstant(),
          confirmed == null ? null : confirmed.toInstant());
    }

    /**
     * Tells whether the holds were confirmed.
     *
     * @return whether confirmed
     */
    public boolean confirmed() {
      return holdsConfirmedAt != null;
    }
  }
}
