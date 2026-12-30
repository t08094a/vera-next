package de.vera.next.question.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.shared.UserId;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The questions (050 data-model.md: office_questions). A change reads the question and replaces it
 * in one transaction, so MongoDB refuses one of two concurrent changes and none is lost (FR-015).
 */
@Component
class QuestionStore {

  /** Name of the collection. */
  static final String COLLECTION = "office_questions";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template; joins a running transaction
   */
  QuestionStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a new question.
   *
   * @param question the question
   */
  void insert(Question question) {
    mongo.insert(question.toBson(), COLLECTION);
  }

  /**
   * Finds a question.
   *
   * @param id the ID
   * @return the question, if there is one
   */
  Optional<Question> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(Question::fromBson);
  }

  /**
   * Opens an own question: marks it as read and returns exactly what is marked, so an answer that
   * arrives at the same time stays unread (FR-014).
   *
   * @param id the ID
   * @param askedBy the trusted person
   * @return the question, if she asked it
   */
  Optional<Question> open(String id, UserId askedBy) {
    return Optional.ofNullable(
            mongo.findAndModify(
                Query.query(where("_id").is(id).and(Question.ASKED_BY).is(askedBy.value())),
                new Update().set(Question.UNREAD_FIELD, false),
                FindAndModifyOptions.options().returnNew(true),
                Document.class,
                COLLECTION))
        .map(Question::fromBson);
  }

  /**
   * Replaces a question that was read in the same transaction.
   *
   * @param question the changed question
   */
  void replace(Question question) {
    mongo.save(question.toBson(), COLLECTION);
  }

  /**
   * Counts the questions of a trusted person.
   *
   * @param askedBy the account
   * @return the number
   */
  long countOf(UserId askedBy) {
    return count(by(askedBy));
  }

  /**
   * Counts the questions with news for a trusted person (FR-014).
   *
   * @param askedBy the account
   * @return the number
   */
  long countUnread(UserId askedBy) {
    return count(by(askedBy).and(Question.UNREAD_FIELD).is(true));
  }

  /**
   * Counts the questions with a status.
   *
   * @param status the status
   * @return the number
   */
  long countIn(QuestionStatus status) {
    return count(in(status));
  }

  /**
   * Reads a page of the questions of a trusted person, the last changed first (FR-004).
   *
   * @param askedBy the account
   * @param page the page, starting at 0
   * @param size the size of a page
   * @return the questions without entries
   */
  List<Question> pageOf(UserId askedBy, int page, int size) {
    Sort sort = Sort.by(Sort.Order.desc(Question.CHANGED_AT), Sort.Order.asc("_id"));
    return page(by(askedBy), sort, page, size);
  }

  /**
   * Reads a page of the questions with a status: waiting ones by waiting time, the others newest
   * first (FR-006).
   *
   * @param status the status
   * @param page the page, starting at 0
   * @param size the size of a page
   * @return the questions without entries
   */
  List<Question> pageIn(QuestionStatus status, int page, int size) {
    Sort.Direction direction =
        status == QuestionStatus.WAITING ? Sort.Direction.ASC : Sort.Direction.DESC;
    return page(in(status), Sort.by(direction, Question.SINCE_FIELD, "_id"), page, size);
  }

  /**
   * The IDs of all questions, for the key maintenance.
   *
   * @return the IDs
   */
  List<String> ids() {
    Query query = new Query();
    query.fields().include("_id");
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(found -> found.getString("_id"))
        .toList();
  }

  /**
   * Removes the questions about a mandate (FR-020).
   *
   * @param mandateId the mandate
   */
  void removeAllAbout(String mandateId) {
    mongo.remove(Query.query(where(Question.MANDATE_ID).is(mandateId)), COLLECTION);
  }

  /**
   * Reads a page without the entries, which a list does not show.
   *
   * @param selected which questions
   * @param sort the order
   * @param page the page, starting at 0
   * @param size the size of a page
   * @return the questions
   */
  private List<Question> page(Criteria selected, Sort sort, int page, int size) {
    Query query = Query.query(selected).with(sort).skip((long) page * size).limit(size);
    query.fields().exclude(Question.ENTRIES_FIELD);
    return mongo.find(query, Document.class, COLLECTION).stream().map(Question::fromBson).toList();
  }

  /**
   * Counts questions.
   *
   * @param selected which ones
   * @return the number
   */
  private long count(Criteria selected) {
    return mongo.count(Query.query(selected), COLLECTION);
  }

  /**
   * Selects the questions of a trusted person.
   *
   * @param askedBy the account
   * @return the criteria
   */
  private static Criteria by(UserId askedBy) {
    return where(Question.ASKED_BY).is(askedBy.value());
  }

  /**
   * Selects the questions with a status.
   *
   * @param status the status
   * @return the criteria
   */
  private static Criteria in(QuestionStatus status) {
    return where(Question.STATUS_FIELD).is(status.name());
  }
}
