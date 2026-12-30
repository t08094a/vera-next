package de.vera.next.office.internal;

import de.vera.next.mandate.OfficeQuery;
import de.vera.next.mandate.TransferReason;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * A notice to the office (046 data-model.md: office_notices): a reference to a mandate, what
 * happened, and the progress. It holds no contents of the mandate (FR-008). A notice about a
 * transfer refers to all its mandates instead of one (049 data-model.md).
 *
 * @param id random ID
 * @param mandateId the mandate; never handed out; missing for a transfer
 * @param versionNumber the reported version; missing after the deletion of the mandate and for a
 *     transfer
 * @param mandateNumber the number, only after the deletion of the mandate
 * @param transfer the transfer, only for {@link NoticeKind#TRANSFERRED}
 * @param kind what is reported
 * @param occurredAt when it happened
 * @param status the progress
 * @param seen who opened it first
 * @param query the state of its last query, if any
 * @param done who completed it last; only if completed
 */
record Notice(
    String id,
    @Nullable String mandateId,
    @Nullable Integer versionNumber,
    @Nullable Integer mandateNumber,
    @Nullable Transfer transfer,
    NoticeKind kind,
    Instant occurredAt,
    NoticeStatus status,
    @Nullable Mark seen,
    OfficeQuery.@Nullable Status query,
    @Nullable Mark done) {

  static final String MANDATE_ID = "mandateId";
  static final String TRANSFER_FIELD = "transfer";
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
        id,
        mandateId,
        versionNumber,
        null,
        null,
        kind,
        occurredAt,
        NoticeStatus.NEW,
        null,
        null,
        null);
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
        null,
        NoticeKind.MANDATE_REMOVED,
        removedAt,
        NoticeStatus.NEW,
        null,
        null,
        null);
  }

  /**
   * The notice that mandates were handed over (049 FR-019).
   *
   * @param id random ID
   * @param transfer who handed which mandates over to whom
   * @param transferredAt when they changed hands
   * @return the notice
   */
  static Notice ofTransfer(String id, Transfer transfer, Instant transferredAt) {
    return new Notice(
        id,
        null,
        null,
        null,
        transfer,
        NoticeKind.TRANSFERRED,
        transferredAt,
        NoticeStatus.NEW,
        null,
        null,
        null);
  }

  /**
   * The mandates the notice is about, for the log of security events.
   *
   * @return their IDs
   */
  List<String> mandateIds() {
    if (transfer != null) {
      return transfer.mandates().stream().map(TransferredMandate::id).toList();
    }
    return mandateId == null ? List.of() : List.of(mandateId);
  }

  /**
   * Converts a new notice to a MongoDB document.
   *
   * @return the document, without fields that have no value yet
   */
  Document toBson() {
    Document document = new Document("_id", id);
    if (mandateId != null) {
      document.append(MANDATE_ID, mandateId);
    }
    if (versionNumber != null) {
      document.append("versionNumber", versionNumber);
    }
    if (mandateNumber != null) {
      document.append("mandateNumber", mandateNumber);
    }
    if (transfer != null) {
      document.append(TRANSFER_FIELD, transfer.toBson());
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
    Document transfer = document.get(TRANSFER_FIELD, Document.class);
    return new Notice(
        document.getString("_id"),
        document.getString(MANDATE_ID),
        document.getInteger("versionNumber"),
        document.getInteger("mandateNumber"),
        transfer == null ? null : Transfer.fromBson(transfer),
        NoticeKind.valueOf(document.getString("kind")),
        document.getDate(OCCURRED_AT).toInstant(),
        NoticeStatus.valueOf(document.getString(STATUS_FIELD)),
        Mark.of(document.get(SEEN_BY, UUID.class), document.getDate(SEEN_AT)),
        query == null ? null : OfficeQuery.Status.valueOf(query),
        Mark.of(document.get(DONE_BY, UUID.class), document.getDate(DONE_AT)));
  }

  /**
   * What was handed over (049 data-model.md: office_notices.transfer).
   *
   * @param from the former trusted person
   * @param to the new trusted person
   * @param reason why
   * @param mandates the mandates that changed hands
   */
  record Transfer(
      UserId from, UserId to, TransferReason reason, List<TransferredMandate> mandates) {

    /**
     * Copies the list.
     *
     * @param from the former trusted person
     * @param to the new trusted person
     * @param reason why
     * @param mandates the mandates
     */
    Transfer {
      mandates = List.copyOf(mandates);
    }

    /**
     * Converts the transfer.
     *
     * @return the part of the MongoDB document
     */
    private Document toBson() {
      return new Document("from", from.value())
          .append("to", to.value())
          .append("reason", reason.name())
          .append(
              "mandates",
              mandates.stream()
                  .map(mandate ->
                      new Document("id", mandate.id()).append("number", mandate.number()))
                  .toList());
    }

    /**
     * Reads the transfer.
     *
     * @param document the part of the MongoDB document
     * @return the transfer
     */
    private static Transfer fromBson(Document document) {
      return new Transfer(
          new UserId(document.get("from", UUID.class)),
          new UserId(document.get("to", UUID.class)),
          TransferReason.valueOf(document.getString("reason")),
          document.getList("mandates", Document.class).stream()
              .map(mandate ->
                  new TransferredMandate(mandate.getString("id"), mandate.getInteger("number")))
              .toList());
    }
  }

  /**
   * A mandate that changed hands.
   *
   * @param id the mandate; never handed out
   * @param number its number
   */
  record TransferredMandate(String id, int number) {}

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
