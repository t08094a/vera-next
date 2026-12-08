package de.vera.next.retention.internal.run;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.retention.internal.RetentionCollections;
import de.vera.next.retention.internal.RetentionCommand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deletion records (spec 004 FR-008; data-model.md: deletion_records; research R8): mandate number,
 * kind, rule and time, without content and without the responsible trusted person. Only the
 * retention process writes and removes them; there is no interface for the web application.
 */
@Component
@ConditionalOnProperty(name = RetentionCommand.PROCESS, havingValue = "true")
class DeletionRecords {

  /** Kind of a record (data-model.md: deletion_records.kind). */
  enum Kind {
    /** Data without retention duty deleted (X+4). */
    REDUCED,
    /** Processing restricted (X+4, only with export). */
    RESTRICTED,
    /** Mandate deleted completely (X+11). */
    ERASED,
    /** Residue of an erroneous or objected mandate removed. */
    RESIDUE_ERASED
  }

  /** Applied rule (data-model.md: deletion_records.rule). */
  enum Rule {
    /** 1.1. X+4. */
    X_PLUS_4,
    /** 1.1. X+11. */
    X_PLUS_11,
    /** 1.1. of the fourth year after the deletion. */
    RESIDUE_PLUS_4
  }

  private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

  /** Full calendar years a record is kept after the year it was created in. */
  private static final int RECORD_YEARS = 4;

  private final MongoTemplate mongo;

  /**
   * Creates the component.
   *
   * @param mongo database access
   */
  DeletionRecords(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Writes a record in the running transaction.
   *
   * @param mandateNumber the mandate number
   * @param kind the kind
   * @param rule the rule
   * @param occurredAt the time of the deletion
   */
  @Transactional(propagation = Propagation.MANDATORY)
  void write(int mandateNumber, Kind kind, Rule rule, Instant occurredAt) {
    mongo.insert(
        new Document("_id", UUID.randomUUID().toString())
            .append("mandateNumber", mandateNumber)
            .append("kind", kind.name())
            .append("rule", rule.name())
            .append("occurredAt", Date.from(occurredAt))
            .append("deleteFrom", deleteFrom(occurredAt).toString()),
        RetentionCollections.RECORDS);
  }

  /**
   * Returns the first day a record may be deleted: 1.1. of the fourth year after its creation, in
   * Europe/Berlin (FR-008).
   *
   * @param occurredAt the creation of the record
   * @return the first day of deletion
   */
  static LocalDate deleteFrom(Instant occurredAt) {
    return LocalDate.of(LocalDate.ofInstant(occurredAt, BERLIN).getYear() + RECORD_YEARS, 1, 1);
  }

  /**
   * Removes the records whose time has come, except those under a hold of the instance or of their
   * mandate number (FR-008); no approval is needed.
   *
   * <p>Runs in the transaction of the caller, which has read the holds after touching the guard.
   *
   * @param today today in Europe/Berlin
   * @param held the holds read in the same transaction
   * @return the number of removed records
   */
  @Transactional(propagation = Propagation.MANDATORY)
  int expire(LocalDate today, HoldGuard.HeldScope held) {
    if (held.instance()) {
      return 0;
    }
    Query due = Query.query(where("deleteFrom").lte(today.toString()));
    due.fields().include("_id", "mandateNumber");
    List<Object> ids = new java.util.ArrayList<>();
    for (Document record : mongo.find(due, Document.class, RetentionCollections.RECORDS)) {
      if (!held.holds(record.getInteger("mandateNumber"))) {
        ids.add(record.get("_id"));
      }
    }
    if (ids.isEmpty()) {
      return 0;
    }
    return Math.toIntExact(
        mongo
            .remove(Query.query(where("_id").in(ids)), RetentionCollections.RECORDS)
            .getDeletedCount());
  }
}
