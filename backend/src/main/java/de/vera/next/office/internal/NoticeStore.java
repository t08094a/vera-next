package de.vera.next.office.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.mandate.OfficeQuery;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The notices (046 data-model.md: office_notices). Every change of the progress is conditional on
 * the status it starts from, so a concurrent change is never overwritten (FR-013, T-G8).
 */
@Component
@ConditionalOnWebApplication
class NoticeStore {

  /** Name of the collection. */
  static final String COLLECTION = "office_notices";

  /** Time a completed notice is kept: two years like read accesses (docs/data-retention.md, D5). */
  static final Duration KEPT = Duration.ofDays(731);

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template
   */
  NoticeStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a new notice.
   *
   * @param notice the notice
   */
  void insert(Notice notice) {
    mongo.insert(notice.toBson(), COLLECTION);
  }

  /**
   * Finds a notice.
   *
   * @param id the ID
   * @return the notice, if there is one
   */
  Optional<Notice> find(String id) {
    return Optional.ofNullable(mongo.findById(id, Document.class, COLLECTION))
        .map(Notice::fromBson);
  }

  /**
   * Counts the notices of a list.
   *
   * @param filter which list
   * @return the number
   */
  long count(NoticeFilter filter) {
    return mongo.count(Query.query(where(Notice.STATUS_FIELD).in(filter.statuses())), COLLECTION);
  }

  /**
   * Counts the new notices.
   *
   * @return the number
   */
  long countNew() {
    return mongo.count(
        Query.query(where(Notice.STATUS_FIELD).is(NoticeStatus.NEW.name())), COLLECTION);
  }

  /**
   * Reads a page of a list, the newest first; the ID decides between equal times.
   *
   * @param filter which list
   * @param page the page, starting at 0
   * @param size the size of a page
   * @return the notices
   */
  List<Notice> page(NoticeFilter filter, int page, int size) {
    Query query =
        Query.query(where(Notice.STATUS_FIELD).in(filter.statuses()))
            .with(Sort.by(Sort.Order.desc(filter.sortField()), Sort.Order.asc("_id")))
            .skip((long) page * size)
            .limit(size);
    return mongo.find(query, Document.class, COLLECTION).stream().map(Notice::fromBson).toList();
  }

  /**
   * Marks a new notice as seen; who saw it first stays.
   *
   * @param id the notice
   * @param by the Geschäftsführer
   * @param at the time
   */
  void markSeen(String id, UserId by, Instant at) {
    Update seen = new Update().set(Notice.STATUS_FIELD, NoticeStatus.SEEN.name());
    boolean first =
        change(
            in(id, NoticeStatus.NEW).and(Notice.SEEN_BY).exists(false),
            new Update()
                .set(Notice.STATUS_FIELD, NoticeStatus.SEEN.name())
                .set(Notice.SEEN_BY, by.value())
                .set(Notice.SEEN_AT, Date.from(at)));
    if (!first) {
      change(in(id, NoticeStatus.NEW), seen);
    }
  }

  /**
   * Completes a seen notice; an open query of it is closed (FR-023).
   *
   * @param id the notice
   * @param by the Geschäftsführer
   * @param at the time
   */
  void complete(String id, UserId by, Instant at) {
    change(
        where("_id").is(id).and(Notice.QUERY_FIELD).is(OfficeQuery.Status.OPEN.name()),
        new Update().set(Notice.QUERY_FIELD, OfficeQuery.Status.CLOSED.name()));
    change(
        in(id, NoticeStatus.SEEN),
        new Update()
            .set(Notice.STATUS_FIELD, NoticeStatus.DONE.name())
            .set(Notice.DONE_BY, by.value())
            .set(Notice.DONE_AT, Date.from(at))
            .set(Notice.EXPIRES_AT, Date.from(at.plus(KEPT))));
  }

  /**
   * Opens a completed notice again; it no longer expires.
   *
   * @param id the notice
   */
  void reopen(String id) {
    change(
        in(id, NoticeStatus.DONE),
        new Update()
            .set(Notice.STATUS_FIELD, NoticeStatus.SEEN.name())
            .unset(Notice.DONE_BY)
            .unset(Notice.DONE_AT)
            .unset(Notice.EXPIRES_AT));
  }

  /**
   * Notes that a seen notice has an open query.
   *
   * @param id the notice
   */
  void asked(String id) {
    change(
        in(id, NoticeStatus.SEEN),
        new Update().set(Notice.QUERY_FIELD, OfficeQuery.Status.OPEN.name()));
  }

  /**
   * Notes that the open query of a notice was answered, which makes the notice new (FR-022).
   *
   * @param id the notice
   */
  void answered(String id) {
    change(
        where("_id").is(id).and(Notice.QUERY_FIELD).is(OfficeQuery.Status.OPEN.name()),
        new Update()
            .set(Notice.QUERY_FIELD, OfficeQuery.Status.ANSWERED.name())
            .set(Notice.STATUS_FIELD, NoticeStatus.NEW.name()));
  }

  /**
   * Removes all notices of a mandate.
   *
   * @param mandateId the mandate
   * @return whether there were any
   */
  boolean removeAllOf(String mandateId) {
    return mongo
            .remove(Query.query(where(Notice.MANDATE_ID).is(mandateId)), COLLECTION)
            .getDeletedCount()
        > 0;
  }

  /**
   * Selects a notice in a status.
   *
   * @param id the notice
   * @param status the status it must have
   * @return the criteria
   */
  private static Criteria in(String id, NoticeStatus status) {
    return where("_id").is(id).and(Notice.STATUS_FIELD).is(status.name());
  }

  /**
   * Changes the selected notice.
   *
   * @param selected the criteria
   * @param update the change
   * @return whether it was changed
   */
  private boolean change(Criteria selected, Update update) {
    return mongo.updateFirst(Query.query(selected), update, COLLECTION).getModifiedCount() == 1;
  }
}
