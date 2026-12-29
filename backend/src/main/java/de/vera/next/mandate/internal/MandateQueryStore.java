package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.OfficeQueries.Question;
import de.vera.next.mandate.OfficeQuery;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The queries of the office to a mandate and their answers (046 data-model.md: mandate_queries).
 * Both texts are encrypted with the data key of the mandate and bound to their ID and field. They
 * go at the reduction of the retention run and with the mandate (046 FR-024), and expire with their
 * completed notice.
 */
@Component
class MandateQueryStore {

  /** Name of the collection. */
  static final String COLLECTION = "mandate_queries";

  private static final String MANDATE_ID = "mandateId";
  private static final String NOTICE_ID = "noticeId";
  private static final String STATUS = "status";
  private static final String QUESTION = "question";
  private static final String ASKED_AT = "askedAt";
  private static final String ANSWER = "answer";
  private static final String EXPIRES_AT = "expiresAt";

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the store.
   *
   * @param mongo the template
   * @param protector encryption of the protection module
   */
  MandateQueryStore(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Creates the collection and its indexes; idempotent.
   *
   * @param mongo the template
   */
  static void createIndexes(MongoTemplate mongo) {
    // The collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(COLLECTION)) {
      mongo.createCollection(COLLECTION);
    }
    IndexOperations indexes = mongo.indexOps(COLLECTION);
    indexes.createIndex(
        new Index().on(MANDATE_ID, Sort.Direction.ASC).on(ASKED_AT, Sort.Direction.DESC));
    indexes.createIndex(
        new Index().on(STATUS, Sort.Direction.ASC).on(MANDATE_ID, Sort.Direction.ASC));
    indexes.createIndex(new Index().on(NOTICE_ID, Sort.Direction.ASC));
    indexes.createIndex(
        new Index()
            .named("one_open_query_per_notice")
            .on(NOTICE_ID, Sort.Direction.ASC)
            .unique()
            .partial(PartialIndexFilter.of(where(STATUS).is(OfficeQuery.Status.OPEN.name()))));
    indexes.createIndex(new Index().on(EXPIRES_AT, Sort.Direction.ASC).expire(0, TimeUnit.SECONDS));
  }

  /**
   * Stores a new query.
   *
   * @param mandate the mandate, for its ID and data key
   * @param question the query with its checked text
   */
  void insert(MandateDocument mandate, Question question) {
    String id = RandomIds.next();
    mongo.insert(
        new Document("_id", id)
            .append(MANDATE_ID, mandate.id())
            .append(NOTICE_ID, question.noticeId())
            .append(STATUS, OfficeQuery.Status.OPEN.name())
            .append(QUESTION, encrypt(question.text(), mandate.dataKey(), QUESTION, id))
            .append("askedBy", question.askedBy().value())
            .append(ASKED_AT, Date.from(question.askedAt())),
        COLLECTION);
  }

  /**
   * Counts the queries of a notice.
   *
   * @param noticeId the notice
   * @return the number
   */
  long count(String noticeId) {
    return mongo.count(Query.query(where(NOTICE_ID).is(noticeId)), COLLECTION);
  }

  /**
   * Tells whether a notice has an open query.
   *
   * @param noticeId the notice
   * @return true if so
   */
  boolean hasOpen(String noticeId) {
    return mongo.exists(Query.query(open(where(NOTICE_ID).is(noticeId))), COLLECTION);
  }

  /**
   * The queries of a notice.
   *
   * @param mandate its mandate
   * @param noticeId the notice
   * @return the decrypted queries, newest first
   */
  List<OfficeQuery> ofNotice(MandateDocument mandate, String noticeId) {
    return find(mandate, where(MANDATE_ID).is(mandate.id()).and(NOTICE_ID).is(noticeId));
  }

  /**
   * The queries of a mandate.
   *
   * @param mandate the mandate
   * @return the decrypted queries, newest first
   */
  List<OfficeQuery> ofMandate(MandateDocument mandate) {
    return find(mandate, where(MANDATE_ID).is(mandate.id()));
  }

  /**
   * The mandates with an open query, whoever is responsible for them; the caller selects the own
   * ones.
   *
   * @return time of the oldest open query per mandate, the oldest first
   */
  Map<String, Instant> mandatesWithOpen() {
    Query query = Query.query(open(new Criteria())).with(Sort.by(ASKED_AT, "_id"));
    query.fields().include(MANDATE_ID, ASKED_AT);
    Map<String, Instant> oldest = new LinkedHashMap<>();
    for (Document found : mongo.find(query, Document.class, COLLECTION)) {
      oldest.putIfAbsent(found.getString(MANDATE_ID), found.getDate(ASKED_AT).toInstant());
    }
    return oldest;
  }

  /**
   * Stores the answer of an open query.
   *
   * @param mandate the mandate, for its ID and data key
   * @param id the query
   * @param answer the checked answer
   * @return the notice of the query; empty if the query is no longer open or unknown
   */
  Optional<String> answer(MandateDocument mandate, String id, Answer answer) {
    Document before =
        mongo.findAndModify(
            Query.query(open(where("_id").is(id).and(MANDATE_ID).is(mandate.id()))),
            new Update()
                .set(STATUS, OfficeQuery.Status.ANSWERED.name())
                .set(ANSWER, encrypt(answer.text(), mandate.dataKey(), ANSWER, id))
                .set("answeredBy", answer.by().value())
                .set("answeredAt", Date.from(answer.at())),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(before).map(found -> found.getString(NOTICE_ID));
  }

  /**
   * Tells whether a mandate has a query.
   *
   * @param mandateId the mandate
   * @param id the query
   * @return true if so
   */
  boolean exists(String mandateId, String id) {
    return mongo.exists(Query.query(where("_id").is(id).and(MANDATE_ID).is(mandateId)), COLLECTION);
  }

  /**
   * Closes the open query of a notice and lets all of its queries expire.
   *
   * @param noticeId the notice
   * @param expiresAt when they are removed
   */
  void close(String noticeId, Instant expiresAt) {
    mongo.updateFirst(
        Query.query(open(where(NOTICE_ID).is(noticeId))),
        new Update().set(STATUS, OfficeQuery.Status.CLOSED.name()),
        COLLECTION);
    mongo.updateMulti(
        Query.query(where(NOTICE_ID).is(noticeId)),
        new Update().set(EXPIRES_AT, Date.from(expiresAt)),
        COLLECTION);
  }

  /**
   * Keeps the queries of a notice.
   *
   * @param noticeId the notice
   */
  void keep(String noticeId) {
    mongo.updateMulti(
        Query.query(where(NOTICE_ID).is(noticeId)), new Update().unset(EXPIRES_AT), COLLECTION);
  }

  /**
   * Removes all queries of a mandate (046 FR-024).
   *
   * @param mandateId the mandate
   */
  void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where(MANDATE_ID).is(mandateId)), COLLECTION);
  }

  /**
   * Re-encrypts all queries of a mandate with a new data key, for the key maintenance.
   *
   * @param mandateId the mandate
   * @param oldKey the old data key
   * @param newKey the new data key
   */
  void reencrypt(String mandateId, WrappedDataKey oldKey, WrappedDataKey newKey) {
    Query ofMandate = Query.query(where(MANDATE_ID).is(mandateId));
    for (Document found : mongo.find(ofMandate, Document.class, COLLECTION)) {
      String id = found.getString("_id");
      Update update = new Update();
      for (String field : List.of(QUESTION, ANSWER)) {
        String text = decrypt(found, oldKey, field);
        if (text != null) {
          update.set(field, encrypt(text, newKey, field, id));
        }
      }
      mongo.updateFirst(Query.query(where("_id").is(id)), update, COLLECTION);
    }
  }

  /**
   * Restricts a selection to open queries.
   *
   * @param selected the selection
   * @return the criteria
   */
  private static Criteria open(Criteria selected) {
    return selected.and(STATUS).is(OfficeQuery.Status.OPEN.name());
  }

  /**
   * Reads and decrypts queries.
   *
   * @param mandate the mandate, for its data key
   * @param selected the selection
   * @return the queries, newest first
   */
  private List<OfficeQuery> find(MandateDocument mandate, Criteria selected) {
    Query query =
        Query.query(selected).with(Sort.by(Sort.Order.desc(ASKED_AT), Sort.Order.asc("_id")));
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(found -> query(found, mandate.dataKey()))
        .toList();
  }

  /**
   * Converts and decrypts a stored query.
   *
   * @param found the document
   * @param key the data key of the mandate
   * @return the query
   */
  private OfficeQuery query(Document found, WrappedDataKey key) {
    String question = decrypt(found, key, QUESTION);
    if (question == null) {
      throw new IllegalStateException("Query without text");
    }
    Date answeredAt = found.getDate("answeredAt");
    return new OfficeQuery(
        found.getString("_id"),
        question,
        new UserId(found.get("askedBy", UUID.class)),
        found.getDate(ASKED_AT).toInstant(),
        OfficeQuery.Status.valueOf(found.getString(STATUS)),
        decrypt(found, key, ANSWER),
        answeredAt == null ? null : answeredAt.toInstant());
  }

  /**
   * Encrypts a text.
   *
   * @param text the text
   * @param key the data key of the mandate
   * @param field the field it is stored in
   * @param id the query
   * @return the ciphertext
   */
  private Binary encrypt(String text, WrappedDataKey key, String field, String id) {
    return new Binary(
        protector.encrypt(text.getBytes(StandardCharsets.UTF_8), key, context(field, id)));
  }

  /**
   * Decrypts a text.
   *
   * @param found the stored query
   * @param key the data key of the mandate
   * @param field the field
   * @return the text, or {@code null} if there is none
   */
  private @Nullable String decrypt(Document found, WrappedDataKey key, String field) {
    Binary stored = found.get(field, Binary.class);
    return stored == null
        ? null
        : new String(
            protector.decrypt(stored.getData(), key, context(field, found.getString("_id"))),
            StandardCharsets.UTF_8);
  }

  /**
   * The associated data of a text, so it cannot be moved to another query or field.
   *
   * @param field the field
   * @param id the query
   * @return the context
   */
  private static ProtectionContext context(String field, String id) {
    return new ProtectionContext(COLLECTION + "." + field, id);
  }

  /**
   * An answer. {@link #toString()} names no contents.
   *
   * @param text the checked text
   * @param by the trusted person
   * @param at when
   */
  record Answer(String text, UserId by, Instant at) {

    @Override
    public String toString() {
      return "Answer[at=" + at + "]";
    }
  }
}
