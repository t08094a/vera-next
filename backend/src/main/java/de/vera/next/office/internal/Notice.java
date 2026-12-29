package de.vera.next.office.internal;

import de.vera.next.mandate.OfficeQuery;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * A notice to the office (046 data-model.md: office_notices): a reference to a mandate, what
 * happened, and the progress. It holds no contents of the mandate (FR-008).
 *
 * @param id random ID
 * @param mandateId the mandate; never handed out
 * @param versionNumber the reported version; missing after the deletion of the mandate
 * @param mandateNumber the number, only after the deletion of the mandate
 * @param kind what is reported
 * @param occurredAt when it happened
 * @param status the progress
 * @param seen who opened it first
 * @param query the state of its last query, if any
 * @param done who completed it last; only if completed
 */
record Notice(
    String id,
    String mandateId,
    @Nullable Integer versionNumber,
    @Nullable Integer mandateNumber,
    NoticeKind kind,
    Instant occurredAt,
    NoticeStatus status,
    @Nullable Mark seen,
    OfficeQuery.@Nullable Status query,
    @Nullable Mark done) {

  static final String MANDATE_ID = "mandateId";
  static final String OCCURRED_AT = "occurredAt";
  static final String STATUS_FIELD = "status";
  static final String QUERY_FIELD = "query";
  static final String SEEN_BY = "seenBy";
  static final String SEEN_AT = "seenAt";
  static final String DONE_BY = "doneBy";
  static final String DONE_AT = "doneAt";
  static final String EXPIRES_AT = "expiresAt";

  /**
   * A new notice.
   *
   * @param id random ID
   * @param mandateId the mandate
   * @param versionNumber the reported version
   * @param kind what is reported
   * @param occurredAt when it happened
   * @return the notice
   */
  static Notice ofVersion(
      String id, String mandateId, int versionNumber, NoticeKind kind, Instant occurredAt) {
    return new Notice(
        id, mandateId, versionNumber, null, kind, occurredAt, NoticeStatus.NEW, null, null, null);
  }

  /**
   * The notice that a mandate was deleted (FR-007).
   *
   * @param id random ID
   * @param mandateId the mandate
   * @param mandateNumber its number
   * @param removedAt when it was deleted
   * @return the notice
   */
  static Notice ofRemoval(String id, String mandateId, int mandateNumber, Instant removedAt) {
    return new Notice(
        id,
        mandateId,
        null,
        mandateNumber,
        NoticeKind.MANDATE_REMOVED,
        removedAt,
        NoticeStatus.NEW,
        null,
        null,
        null);
  }

  /**
   * Converts a new notice to a MongoDB document.
   *
   * @return the document, without fields that have no value yet
   */
  Document toBson() {
    Document document = new Document("_id", id).append(MANDATE_ID, mandateId);
    if (versionNumber != null) {
      document.append("versionNumber", versionNumber);
    }
    if (mandateNumber != null) {
      document.append("mandateNumber", mandateNumber);
    }
    return document
        .append("kind", kind.name())
        .append(OCCURRED_AT, Date.from(occurredAt))
        .append(STATUS_FIELD, status.name());
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the notice
   */
  static Notice fromBson(Document document) {
    String query = document.getString(QUERY_FIELD);
    return new Notice(
        document.getString("_id"),
        document.getString(MANDATE_ID),
        document.getInteger("versionNumber"),
        document.getInteger("mandateNumber"),
        NoticeKind.valueOf(document.getString("kind")),
        document.getDate(OCCURRED_AT).toInstant(),
        NoticeStatus.valueOf(document.getString(STATUS_FIELD)),
        Mark.of(document.get(SEEN_BY, UUID.class), document.getDate(SEEN_AT)),
        query == null ? null : OfficeQuery.Status.valueOf(query),
        Mark.of(document.get(DONE_BY, UUID.class), document.getDate(DONE_AT)));
  }

  /**
   * Who did something and when.
   *
   * @param by the account
   * @param at the time
   */
  record Mark(UserId by, Instant at) {

    /**
     * Reads a mark.
     *
     * @param by the stored account
     * @param at the stored time
     * @return the mark, or {@code null} if there is none
     */
    static @Nullable Mark of(@Nullable UUID by, @Nullable Date at) {
      return by == null || at == null ? null : new Mark(new UserId(by), at.toInstant());
    }
  }
}
