package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/**
 * Collection {@code mandates} (data-model.md: mandates).
 *
 * <p>Every read filters by the responsible trusted person, so a foreign mandate is never loaded
 * (FR-010, FR-013). There is no remove operation.
 */
@Repository
class MandateRepository {

  /** Name of the collection. */
  static final String COLLECTION = "mandates";

  private final MongoTemplate mongo;

  /**
   * Creates the repository.
   *
   * @param mongo the template; joins a running transaction
   */
  MandateRepository(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a new mandate.
   *
   * @param mandate the mandate
   * @throws org.springframework.dao.DuplicateKeyException if number or creation request exist
   */
  void insert(MandateDocument mandate) {
    mongo.insert(mandate.toBson(), COLLECTION);
  }

  /**
   * Finds the mandate with a mandate number, whoever owns it and in any status (024 FR-010).
   *
   * @param mandateNumber the number
   * @return the mandate, if the number is taken
   */
  Optional<MandateDocument> findByNumber(int mandateNumber) {
    Document found =
        mongo.findOne(
            Query.query(where("mandateNumber").is(mandateNumber)), Document.class, COLLECTION);
    return Optional.ofNullable(found).map(MandateDocument::fromBson);
  }

  /**
   * Finds the mandate created by a form of the trusted person, in any status.
   *
   * @param owner the trusted person
   * @param creationRequestId the ID of the form
   * @return the mandate, if any
   */
  Optional<MandateDocument> findByCreationRequest(UserId owner, UUID creationRequestId) {
    Document found =
        mongo.findOne(
            Query.query(
                where("ownerId")
                    .is(owner.value())
                    .and("creationRequestId")
                    .is(creationRequestId)
                    .and("status")
                    .ne(MandateStatus.DELETED.name())
                    .and(RetentionMarks.RESTRICTED_AT)
                    .exists(false)),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(found).map(MandateDocument::fromBson);
  }

  /**
   * Replaces data key and content of a mandate of unchanged version, without changing its version,
   * for the key maintenance (FR-046). A change read before is rejected by the data key in the
   * filter of {@link #replaceIfCurrent}.
   *
   * @param current the mandate as read
   * @param key the new data key
   * @param content the content encrypted with it
   * @return true if replaced, false if the mandate changed in between
   */
  boolean replaceKey(MandateDocument current, WrappedDataKey key, byte[] content) {
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(current.id())
                        .and("version")
                        .is(current.version())
                        .and("status")
                        .ne(MandateStatus.DELETED.name())),
                new org.springframework.data.mongodb.core.query.Update()
                    .set("dataKey", new org.bson.types.Binary(key.bytes()))
                    .set("content", new org.bson.types.Binary(content)),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Tells whether the form already created a mandate that was deleted since (FR-021, FR-067).
   *
   * @param owner the trusted person
   * @param creationRequestId the ID of the form
   * @return true if a deleted mandate of this form exists
   */
  boolean createdAndDeleted(UserId owner, UUID creationRequestId) {
    return mongo.exists(
        Query.query(
            where("ownerId")
                .is(owner.value())
                .and("creationRequestId")
                .is(creationRequestId)
                .and("status")
                .is(MandateStatus.DELETED.name())),
        COLLECTION);
  }

  /**
   * Deletes an active mandate of the expected version: status {@code DELETED}, time of deletion,
   * content and data key removed (FR-067, research R19, R20). Number, owner and creation request
   * stay, so the number is never handed out again and the form creates nothing new.
   *
   * @param current the mandate the deletion is based on
   * @param now the time of the deletion
   * @return true if deleted, false if changed concurrently
   */
  boolean markDeleted(MandateDocument current, java.time.Instant now) {
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(current.id())
                        .and("ownerId")
                        .is(current.ownerId().value())
                        .and("status")
                        .is(MandateStatus.ACTIVE.name())
                        .and("version")
                        .is(current.version())),
                new org.springframework.data.mongodb.core.query.Update()
                    .set("status", MandateStatus.DELETED.name())
                    .set("deletedAt", java.util.Date.from(now))
                    .set("updatedAt", java.util.Date.from(now))
                    .inc("version", 1)
                    .unset("content")
                    .unset("dataKey")
                    // 030 FR-030: earlier terminations go with the mandate.
                    .unset("pastTerminations"),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Replaces an active mandate if it still has the expected version (optimistic lock, research R8).
   * The filter includes owner and status, so neither a foreign nor an archived mandate is ever
   * changed. It also includes the data key: the key maintenance keeps the version, and a change
   * read before it must not restore the old key (FR-046).
   *
   * @param updated the new state, with the version increased by one and the data key as read
   * @param expectedVersion the version the change is based on
   * @return true if replaced, false if changed concurrently
   */
  boolean replaceIfCurrent(MandateDocument updated, long expectedVersion) {
    Document replaced =
        mongo.findAndReplace(
            Query.query(
                where("_id")
                    .is(updated.id())
                    .and("ownerId")
                    .is(updated.ownerId().value())
                    .and("status")
                    .is(MandateStatus.ACTIVE.name())
                    .and("version")
                    .is(expectedVersion)
                    .and("dataKey")
                    .is(new org.bson.types.Binary(updated.dataKey().bytes()))),
            updated.toBson(),
            COLLECTION);
    return replaced != null;
  }

  /**
   * Stores the content of a mandate after the revocation of its direct debit authorisation, the
   * only change an archived mandate allows (027 FR-024). Sets content, version and time only, so
   * status, termination and everything else stay as stored. As soon as the retention run marked the
   * mandate, nothing is changed.
   *
   * @param updated the new state, with the version increased by one and the data key as read
   * @param expectedVersion the version the change is based on
   * @return true if stored, false if changed or marked concurrently
   */
  boolean storeRevokedDirectDebit(MandateDocument updated, long expectedVersion) {
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(updated.id())
                        .and("ownerId")
                        .is(updated.ownerId().value())
                        .and("status")
                        .in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())
                        .and("version")
                        .is(expectedVersion)
                        .and("dataKey")
                        .is(new org.bson.types.Binary(updated.dataKey().bytes()))
                        .and(RetentionMarks.REDUCED_AT)
                        .isNull()
                        .and(RetentionMarks.RESTRICTED_AT)
                        .isNull()),
                new org.springframework.data.mongodb.core.query.Update()
                    .set("content", new org.bson.types.Binary(updated.content()))
                    .set("version", updated.version())
                    .set("updatedAt", java.util.Date.from(updated.updatedAt())),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Stores changed terminations with status, version and time (030). Sets only these fields, so
   * content and marks of the retention run stay as stored. A mandate changed, archived, restricted
   * or re-encrypted in between is left unchanged.
   *
   * @param current the mandate the change is based on
   * @param updated the new state, with the version increased by one
   * @return true if stored, false if changed concurrently
   */
  boolean storeTerminations(MandateDocument current, MandateDocument updated) {
    Document state = updated.toBson();
    org.springframework.data.mongodb.core.query.Update update =
        new org.springframework.data.mongodb.core.query.Update();
    for (String field :
        List.of("status", "termination", "pastTerminations", "version", "updatedAt")) {
      Object value = state.get(field);
      if (value == null) {
        update.unset(field);
      } else {
        update.set(field, value);
      }
    }
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(current.id())
                        .and("ownerId")
                        .is(current.ownerId().value())
                        .and("status")
                        .is(current.status().name())
                        .and("version")
                        .is(current.version())
                        .and("dataKey")
                        .is(new org.bson.types.Binary(current.dataKey().bytes()))
                        .and(RetentionMarks.RESTRICTED_AT)
                        .isNull()),
                update,
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Finds an own mandate that is not deleted. Foreign, deleted and unknown IDs give the same empty
   * result through the same query (FR-013).
   *
   * @param owner the trusted person
   * @param id the public ID
   * @return the mandate, if it is an own one and neither deleted nor restricted (spec 004 FR-010)
   */
  Optional<MandateDocument> findOwn(UserId owner, String id) {
    Document found =
        mongo.findOne(
            Query.query(
                where("_id")
                    .is(id)
                    .and("ownerId")
                    .is(owner.value())
                    .and("status")
                    .ne(MandateStatus.DELETED.name())
                    .and(RetentionMarks.RESTRICTED_AT)
                    .exists(false)),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(found).map(MandateDocument::fromBson);
  }

  /**
   * Finds a mandate that is neither deleted nor erased, whoever owns it; for maintenance runs that
   * never show the content (010 orphan photos).
   *
   * @param id the public ID
   * @return the mandate, if it still has content
   */
  Optional<MandateDocument> findWithContent(String id) {
    Document found =
        mongo.findOne(
            Query.query(
                where("_id")
                    .is(id)
                    .and("status")
                    .ne(MandateStatus.DELETED.name())
                    .and("erased")
                    .exists(false)),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(found).map(MandateDocument::fromBson);
  }

  /**
   * Reads one page of own mandates with an effective status, sorted by mandate number (FR-023).
   *
   * @param owner the trusted person
   * @param status {@code ACTIVE} or {@code ARCHIVED}, as effective status (FR-065)
   * @param firstDayOfYear 1 January of the current year; earlier contract ends are archived
   * @param page the page, starting at 0
   * @param size the page size
   * @return the mandates of the page and the number of all matching mandates
   */
  Page page(UserId owner, MandateStatus status, LocalDate firstDayOfYear, int page, int size) {
    Query query = Query.query(effective(owner, status, firstDayOfYear.toString()));
    long total = mongo.count(query, COLLECTION);
    query.with(Sort.by(Sort.Direction.ASC, "mandateNumber")).skip((long) page * size).limit(size);
    List<MandateDocument> items =
        mongo.find(query, Document.class, COLLECTION).stream()
            .map(MandateDocument::fromBson)
            .toList();
    return new Page(items, total);
  }

  /**
   * Reads the next own mandates by number, for the search over all of them (026 research R2). Going
   * on from the last number instead of skipping entries keeps the order if mandates are created or
   * archived meanwhile.
   *
   * @param owner the trusted person
   * @param includeArchived whether effectively archived mandates are read too
   * @param firstDayOfYear 1 January of the current year; earlier contract ends are archived
   * @param afterNumber the last number read, 0 at the start
   * @param limit the most mandates to read
   * @return the mandates, never restricted, deleted or foreign ones
   */
  List<MandateDocument> after(
      UserId owner, boolean includeArchived, LocalDate firstDayOfYear, int afterNumber, int limit) {
    String day = firstDayOfYear.toString();
    Criteria status = effective(owner, MandateStatus.ACTIVE, day);
    if (includeArchived) {
      status = new Criteria().orOperator(status, effective(owner, MandateStatus.ARCHIVED, day));
    }
    Query query =
        Query.query(
                new Criteria()
                    .andOperator(
                        where("ownerId").is(owner.value()),
                        where("mandateNumber").gt(afterNumber),
                        status))
            .with(Sort.by(Sort.Direction.ASC, "mandateNumber"))
            .limit(limit);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(MandateDocument::fromBson)
        .toList();
  }

  /**
   * Criteria of an effective status; dates are ISO text, so text order is date order.
   *
   * @param owner the trusted person
   * @param status {@code ACTIVE} or {@code ARCHIVED}
   * @param firstDayOfYear 1 January of the current year as ISO text
   * @return the criteria
   */
  private static Criteria effective(UserId owner, MandateStatus status, String firstDayOfYear) {
    Criteria own = where("ownerId").is(owner.value());
    String active = MandateStatus.ACTIVE.name();
    if (status == MandateStatus.ACTIVE) {
      return own.and("status")
          .is(active)
          .orOperator(
              where("termination").exists(false), where("termination.endsOn").gte(firstDayOfYear));
    }
    if (status == MandateStatus.ARCHIVED) {
      return own.and(RetentionMarks.RESTRICTED_AT)
          .exists(false)
          .orOperator(
              where("status").is(MandateStatus.ARCHIVED.name()),
              where("status").is(active).and("termination.endsOn").lt(firstDayOfYear));
    }
    throw new IllegalArgumentException("Deleted mandates are never listed");
  }

  /**
   * A page of mandates.
   *
   * @param items the mandates of the page
   * @param total the number of all matching mandates
   */
  record Page(List<MandateDocument> items, long total) {}
}
