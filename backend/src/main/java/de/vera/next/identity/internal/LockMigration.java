package de.vera.next.identity.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.time.Clock;
import java.util.Date;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Replaces the unused status {@code DISABLED} by a lock (003 research R2, data-model.md:
 * accounts.status, accounts.lock): such accounts become {@code ACTIVE} with a lock by {@code
 * SYSTEM}, so no disabled account is unlocked by the update. Idempotent; runs at every start before
 * requests are served.
 */
@Component
public class LockMigration {

  /** Note of a lock taken over from the former status. */
  static final String NOTE = "aus früherem Stand übernommen";

  private final MongoTemplate mongo;
  private final Clock clock;

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param clock time source
   */
  LockMigration(MongoTemplate mongo, Clock clock) {
    this.mongo = mongo;
    this.clock = clock;
  }

  /**
   * Migrates all accounts that still carry the status {@code DISABLED}.
   *
   * @return the number of migrated accounts
   */
  public long migrate() {
    Document lock =
        new Document("lockedAt", Date.from(clock.instant()))
            .append("lockedBy", AccountLock.SYSTEM)
            .append("note", NOTE);
    return mongo
        .updateMulti(
            Query.query(where("status").is("DISABLED")),
            new Update().set("status", AccountStatus.ACTIVE.name()).set("lock", lock),
            AccountRepository.COLLECTION)
        .getModifiedCount();
  }
}
