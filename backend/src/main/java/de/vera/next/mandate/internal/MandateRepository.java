package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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

  /**
   * Counts the changes of the signed documents (044 research R2). Nobody reads it: writing it makes
   * a concurrent deletion, reduction or key change of the mandate collide.
   */
  static final String DOCUMENTS_REVISION = "signedDocumentsRevision";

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
                    .unset("pastTerminations")
                    .unset(DOCUMENTS_REVISION)
                    // 045: an objection or an erroneous creation leaves no trace of versions.
                    .unset(MandateDocument.LIFTED_VERSIONS)
                    .unset(MandateDocument.SUMS_REVIEWED_ON),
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
   * Stores the content of a mandate after the revocation of a direct debit authorisation (027
   * FR-024) or the correction of the handover of a change of policyholder (042 FR-010), also of an
   * archived one. Sets content, version and time only, so status, termination and everything else
   * stay as stored. As soon as the retention run marked the mandate, nothing is changed.
   *
   * @param updated the new state, with the version increased by one and the data key as read
   * @param expectedVersion the version the change is based on
   * @return true if stored, false if changed or marked concurrently
   */
  boolean storeCorrectedContent(MandateDocument updated, long expectedVersion) {
    return mongo
            .updateFirst(
                Query.query(unmarked(updated, expectedVersion)),
                new org.springframework.data.mongodb.core.query.Update()
                    .set("content", new org.bson.types.Binary(updated.content()))
                    .set("version", updated.version())
                    .set("updatedAt", java.util.Date.from(updated.updatedAt())),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Stores the corrected handover of a mandate, also of a terminated or archived one (039 FR-009).
   * Sets date, version and time only, and only where a date is stored. As soon as the retention run
   * marked the mandate, nothing is changed.
   *
   * @param updated the new state, with the version increased by one and the data key as read
   * @param expectedVersion the version the correction is based on
   * @return true if stored, false if changed or marked concurrently
   */
  boolean storeCorrectedHandover(MandateDocument updated, long expectedVersion) {
    LocalDate handover = Objects.requireNonNull(updated.documentsHandedOverOn());
    return mongo
            .updateFirst(
                Query.query(
                    unmarked(updated, expectedVersion).and(HandoverDates.FIELD).exists(true)),
                new org.springframework.data.mongodb.core.query.Update()
                    .set(HandoverDates.FIELD, handover.toString())
                    .set("version", updated.version())
                    .set("updatedAt", java.util.Date.from(updated.updatedAt())),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * An own mandate as it was read, active or archived, that the retention run has not marked.
   *
   * @param read the mandate with ID, owner and data key as read
   * @param expectedVersion the version as read
   * @return the filter
   */
  private static Criteria unmarked(MandateDocument read, long expectedVersion) {
    return unmarked(read).and("version").is(expectedVersion);
  }

  /**
   * Claims an own mandate for a change of its signed documents, in the transaction of the change
   * and after reading the mandate there (044 research R2). Content, version and time stay, so
   * whoever edits the mandate can still save (044 FR-007).
   *
   * @param read the mandate as read in the same transaction
   * @return true if claimed, false once the retention run marked it
   */
  boolean claimForDocuments(MandateDocument read) {
    return mongo
            .updateFirst(
                Query.query(unmarked(read)),
                new org.springframework.data.mongodb.core.query.Update().inc(DOCUMENTS_REVISION, 1),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * An own mandate in any version, active or archived, that the retention run has not marked.
   *
   * @param read the mandate with ID, owner and data key as read
   * @return the filter
   */
  private static Criteria unmarked(MandateDocument read) {
    return where("_id")
        .is(read.id())
        .and("ownerId")
        .is(read.ownerId().value())
        .and("status")
        .in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())
        .and("dataKey")
        .is(new org.bson.types.Binary(read.dataKey().bytes()))
        .and(RetentionMarks.REDUCED_AT)
        .isNull()
        .and(RetentionMarks.RESTRICTED_AT)
        .isNull();
  }

  /**
   * Stores changed terminations with status, version and time (030), and the lifted versions with
   * the content that applies again (045). Sets only these fields, and the content only if it
   * changed, so a content reduced by the retention run meanwhile is never brought back. A mandate
   * changed, archived, restricted or re-encrypted in between is left unchanged.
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
        List.of(
            "status",
            "termination",
            "pastTerminations",
            MandateDocument.LIFTED_VERSIONS,
            "version",
            "updatedAt")) {
      Object value = state.get(field);
      if (value == null) {
        update.unset(field);
      } else {
        update.set(field, value);
      }
    }
    if (!java.util.Arrays.equals(current.content(), updated.content())) {
      update.set("content", new org.bson.types.Binary(updated.content()));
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
   * Finds mandates that may be shown, whoever is responsible for them; only for the notices to the
   * office, which checks its own role (046 research R3).
   *
   * @param ids the public IDs
   * @return the mandates that are neither deleted nor restricted (004 FR-010)
   */
  List<MandateDocument> available(Collection<String> ids) {
    return mongo.find(availableById(where("_id").in(ids)), Document.class, COLLECTION).stream()
        .map(MandateDocument::fromBson)
        .toList();
  }

  /**
   * Finds mandates of a trusted person by ID, for their transfer (049 research R4).
   *
   * @param owner the trusted person
   * @param ids the public IDs
   * @return those that are hers and neither deleted nor restricted, by number
   */
  List<MandateDocument> ownedBy(UserId owner, Collection<String> ids) {
    Query query =
        Query.query(transferable(owner).and("_id").in(ids))
            .with(Sort.by(Sort.Direction.ASC, "mandateNumber"));
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(MandateDocument::fromBson)
        .toList();
  }

  /**
   * Counts the mandates of a trusted person.
   *
   * @param owner the trusted person
   * @return the number of those that are neither deleted nor restricted
   */
  long countOf(UserId owner) {
    return mongo.count(Query.query(transferable(owner)), COLLECTION);
  }

  /**
   * Makes another trusted person responsible for mandates (049 data-model.md: mandates), in the
   * transaction that read them. The only change of {@code ownerId}. The version goes up, so a form
   * opened before can no longer be saved.
   *
   * @param move from whom to whom
   * @param ids the public IDs
   * @param now the time of the change
   * @return how many changed hands; the caller rolls back unless it is all of them
   */
  long changeOwner(TransferableMandates.Move move, Collection<String> ids, Instant now) {
    Criteria selected = transferable(move.from()).and("_id").in(ids);
    if (!move.withOpenVersion()) {
      selected = selected.and("openVersion").isNull();
    }
    return mongo
        .updateMulti(
            Query.query(selected),
            new Update()
                .set("ownerId", move.to().value())
                .set("updatedAt", Date.from(now))
                .inc("version", 1),
            COLLECTION)
        .getModifiedCount();
  }

  /**
   * The mandates of a trusted person that can change hands.
   *
   * @param owner the trusted person
   * @return active and archived ones that are not restricted (004 FR-010)
   */
  private static Criteria transferable(UserId owner) {
    return where("ownerId")
        .is(owner.value())
        .and("status")
        .in(MandateStatus.ACTIVE.name(), MandateStatus.ARCHIVED.name())
        .and(RetentionMarks.RESTRICTED_AT)
        .isNull();
  }

  /** Technical field: when the office asked last; see {@link #markQueried}. */
  static final String QUERY_ASKED_AT = "queryAskedAt";

  /**
   * Marks that the office asks a query, so the transaction collides with a concurrent change of the
   * mandate; the version stays, because nothing a person sees changes (046 T-G14).
   *
   * @param id the public ID
   * @param at the time of the query
   * @return the mandate; empty if it is deleted, restricted or already reduced, after which no text
   *     without retention duty is stored any more
   */
  Optional<MandateDocument> markQueried(String id, Instant at) {
    Query selected =
        availableById(where("_id").is(id))
            .addCriteria(where(RetentionMarks.REDUCED_AT).exists(false));
    return Optional.ofNullable(
            mongo.findAndModify(
                selected,
                new Update().set(QUERY_ASKED_AT, Date.from(at)),
                Document.class,
                COLLECTION))
        .map(MandateDocument::fromBson);
  }

  /**
   * Restricts a selection to mandates that may be shown.
   *
   * @param selected the selection
   * @return the query
   */
  private static Query availableById(Criteria selected) {
    return Query.query(
        selected
            .and("status")
            .ne(MandateStatus.DELETED.name())
            .and(RetentionMarks.RESTRICTED_AT)
            .exists(false));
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
   * Reads the next own mandates by number, for the search and the list over all of them (026
   * research R2, 028 research R2). Going on from the last number instead of skipping entries keeps
   * the order if mandates are created or archived meanwhile.
   *
   * @param owner the trusted person
   * @param status which mandates are read, by their effective status (FR-065)
   * @param firstDayOfYear 1 January of the current year; earlier contract ends are archived
   * @param afterNumber the last number read, 0 at the start
   * @param limit the most mandates to read
   * @return the mandates, never restricted, deleted or foreign ones
   */
  List<MandateDocument> after(
      UserId owner, ListedStatus status, LocalDate firstDayOfYear, int afterNumber, int limit) {
    Query query =
        Query.query(
                new Criteria()
                    .andOperator(
                        where("ownerId").is(owner.value()),
                        where("mandateNumber").gt(afterNumber),
                        where(RetentionMarks.RESTRICTED_AT).exists(false),
                        listed(status, firstDayOfYear.toString())))
            .with(Sort.by(Sort.Direction.ASC, "mandateNumber"))
            .limit(limit);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(MandateDocument::fromBson)
        .toList();
  }

  /**
   * Criteria of a listed status; dates are ISO text, so text order is date order.
   *
   * @param status the listed status
   * @param firstDayOfYear 1 January of the current year as ISO text
   * @return the criteria
   */
  private static Criteria listed(ListedStatus status, String firstDayOfYear) {
    String active = MandateStatus.ACTIVE.name();
    String archived = MandateStatus.ARCHIVED.name();
    return switch (status) {
      case RUNNING ->
          where("status")
              .is(active)
              .orOperator(
                  where("termination").exists(false),
                  where("termination.endsOn").gte(firstDayOfYear));
      case TERMINATED -> where("status").is(active).and("termination.endsOn").gte(firstDayOfYear);
      case ARCHIVED ->
          new Criteria()
              .orOperator(
                  where("status").is(archived),
                  where("status").is(active).and("termination.endsOn").lt(firstDayOfYear));
      case ALL -> where("status").in(active, archived);
    };
  }
}
