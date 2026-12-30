package de.vera.next.mandate.internal.draft;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The stored drafts (data-model.md: {@code mandate_drafts}). Every query of the web requests
 * filters by the account, so a foreign draft is never loaded (FR-016).
 */
@Component
public class DraftStore {

  /** Name of the collection. */
  public static final String COLLECTION = "mandate_drafts";

  /** Field of the account. */
  private static final String ACCOUNT = "accountId";

  /** Field of the mandate. */
  private static final String MANDATE = "mandateId";

  /** Field of the last save. */
  private static final String SAVED_AT = "savedAt";

  /** Field of the encrypted values. */
  private static final String VALUES = "values";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template
   */
  DraftStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Creates the collection and its indexes (data-model.md: Indizes); existing ones are kept.
   *
   * @param mongo the template
   */
  public static void createIndexes(MongoTemplate mongo) {
    if (!mongo.collectionExists(COLLECTION)) {
      mongo.createCollection(COLLECTION);
    }
    var indexes = mongo.indexOps(COLLECTION);
    indexes.createIndex(
        new Index().on(ACCOUNT, Sort.Direction.ASC).on("targetKey", Sort.Direction.ASC).unique());
    indexes.createIndex(
        new Index().on(ACCOUNT, Sort.Direction.ASC).on(SAVED_AT, Sort.Direction.DESC));
    indexes.createIndex(new Index().on(MANDATE, Sort.Direction.ASC));
  }

  /**
   * The draft of an account for a target.
   *
   * @param accountId the account
   * @param target the target
   * @return the draft, if any
   */
  Optional<DraftDocument> find(String accountId, DraftTarget target) {
    return one(Query.query(where(ACCOUNT).is(accountId).and("targetKey").is(target.key())));
  }

  /**
   * An own draft by ID.
   *
   * @param accountId the account
   * @param id the ID
   * @return the draft, if it exists and belongs to the account
   */
  Optional<DraftDocument> findOwn(String accountId, String id) {
    return one(Query.query(where("_id").is(id).and(ACCOUNT).is(accountId)));
  }

  /**
   * All drafts of an account without their values, newest first, for the list.
   *
   * @param accountId the account
   * @return the drafts, with empty values
   */
  List<DraftDocument> findSummariesOf(String accountId) {
    Query query =
        Query.query(where(ACCOUNT).is(accountId)).with(Sort.by(Sort.Direction.DESC, SAVED_AT));
    query.fields().exclude(VALUES);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(DraftDocument::fromBson)
        .toList();
  }

  /**
   * Number of drafts of an account.
   *
   * @param accountId the account
   * @return the number
   */
  long countOf(String accountId) {
    return mongo.count(Query.query(where(ACCOUNT).is(accountId)), COLLECTION);
  }

  /**
   * Number of drafts of an account for one form.
   *
   * @param accountId the account
   * @param form the form
   * @return the number
   */
  long countOf(String accountId, DraftForm form) {
    return mongo.count(
        Query.query(where(ACCOUNT).is(accountId).and("form").is(form.name())), COLLECTION);
  }

  /**
   * Number of drafts of an account in the stored state OPEN.
   *
   * @param accountId the account
   * @return the number
   */
  long countOpenOf(String accountId) {
    return mongo.count(
        Query.query(
            where(ACCOUNT).is(accountId).and("state").is(DraftDocument.StoredState.OPEN.name())),
        COLLECTION);
  }

  /**
   * Inserts a new draft; a second one for the same account and target is refused by the index.
   *
   * @param draft the draft
   */
  void insert(DraftDocument draft) {
    mongo.insert(draft.toBson(), COLLECTION);
  }

  /**
   * Replaces a stored draft with the same ID, account and data key; a draft that the key
   * maintenance re-encrypted meanwhile is not replaced, so its new key is never overwritten.
   *
   * @param draft the new state, encrypted with the data key as read
   * @return true if replaced, false if it was removed or re-encrypted meanwhile
   */
  boolean replace(DraftDocument draft) {
    return mongo
            .replace(
                Query.query(
                    where("_id")
                        .is(draft.id())
                        .and(ACCOUNT)
                        .is(draft.accountId())
                        .and("dataKey")
                        .is(new org.bson.types.Binary(draft.dataKey().bytes()))),
                draft.toBson(),
                COLLECTION)
            .getMatchedCount()
        == 1;
  }

  /**
   * Removes an own draft.
   *
   * @param accountId the account
   * @param id the ID
   * @return true if removed
   */
  boolean removeOwn(String accountId, String id) {
    return mongo
            .remove(Query.query(where("_id").is(id).and(ACCOUNT).is(accountId)), COLLECTION)
            .getDeletedCount()
        == 1;
  }

  /**
   * Removes all drafts of a mandate, inside the transaction that reduces, restricts or deletes it
   * (FR-011, research R10).
   *
   * @param mandateId the mandate
   */
  public void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where(MANDATE).is(mandateId)), COLLECTION);
  }

  /**
   * The mandates for which an account has a draft with input that was not saved in the mandate (049
   * FR-004); drafts in the state SAVED hold nothing back.
   *
   * @param accountId the account
   * @return the IDs of the mandates
   */
  public Set<String> mandatesWithOpenDraftOf(String accountId) {
    Query query =
        Query.query(
            where(ACCOUNT)
                .is(accountId)
                .and("state")
                .is(DraftDocument.StoredState.OPEN.name())
                .and(MANDATE)
                .ne(null));
    query.fields().include(MANDATE);
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(draft -> draft.getString(MANDATE))
        .collect(Collectors.toUnmodifiableSet());
  }

  /**
   * Removes all drafts of mandates that change hands, in the transaction of the transfer (049
   * FR-017): they belong to the former trusted person.
   *
   * @param mandateIds the mandates
   */
  public void removeAllOf(Collection<String> mandateIds) {
    mongo.remove(Query.query(where(MANDATE).in(mandateIds)), COLLECTION);
  }

  /**
   * All drafts, for the key maintenance.
   *
   * @return the IDs of all drafts
   */
  List<String> allIds() {
    Query query = new Query();
    query.fields().include("_id");
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(d -> d.getString("_id"))
        .toList();
  }

  /**
   * One draft by ID, for the key maintenance.
   *
   * @param id the ID
   * @return the draft, if it still exists
   */
  Optional<DraftDocument> findById(String id) {
    return one(Query.query(where("_id").is(id)));
  }

  /**
   * Stores new ciphertexts and key of a draft if it did not change meanwhile, for the key
   * maintenance.
   *
   * @param before the draft as read
   * @param after the re-encrypted draft
   * @return true if stored
   */
  boolean replaceUnchanged(DraftDocument before, DraftDocument after) {
    Update update =
        new Update()
            .set("dataKey", new org.bson.types.Binary(after.dataKey().bytes()))
            .set("values", new org.bson.types.Binary(after.values()));
    if (after.hasLabel()) {
      update.set("label", new org.bson.types.Binary(after.label()));
    }
    return mongo
            .updateFirst(
                Query.query(
                    where("_id")
                        .is(before.id())
                        .and(SAVED_AT)
                        .is(java.util.Date.from(before.savedAt()))),
                update,
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * Finds one document.
   *
   * @param query the query
   * @return the draft, if any
   */
  private Optional<DraftDocument> one(Query query) {
    return Optional.ofNullable(mongo.findOne(query, Document.class, COLLECTION))
        .map(DraftDocument::fromBson);
  }
}
