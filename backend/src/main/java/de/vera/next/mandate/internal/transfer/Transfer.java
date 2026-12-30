package de.vera.next.mandate.internal.transfer;

import de.vera.next.mandate.TransferReason;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;

/**
 * A stored transfer (049 data-model.md: mandate_transfers). Names mandates by ID and number only,
 * never a name or any other content (FR-022).
 *
 * @param id random ID
 * @param from the former trusted person
 * @param to the new trusted person
 * @param offer who offered it, when and why
 * @param mandates the offered mandates, by number
 * @param status where it stands
 * @param decision who decided it and what stayed behind; {@code null} while open
 */
record Transfer(
    String id,
    UserId from,
    UserId to,
    Offer offer,
    List<Item> mandates,
    TransferStatus status,
    @Nullable Decision decision) {

  static final String FROM_FIELD = "from";
  static final String TO_FIELD = "to";
  static final String BY_STAFF = "byStaff";
  static final String MANDATES_FIELD = "mandates";
  static final String STATUS_FIELD = "status";
  static final String OFFERED_AT = "offeredAt";
  static final String DECIDED_AT = "decidedAt";
  static final String DECIDED_BY = "decidedBy";
  static final String KEPT_BACK = "keptBack";
  static final String EXPIRES_AT = "expiresAt";

  private static final String OFFERED_BY = "offeredBy";
  private static final String REASON = "reason";
  private static final String NUMBER = "number";
  private static final String OBSTACLE = "obstacle";

  /**
   * Copies the list.
   *
   * @param id random ID
   * @param from the former trusted person
   * @param to the new trusted person
   * @param offer who offered it
   * @param mandates the offered mandates
   * @param status where it stands
   * @param decision who decided it
   */
  Transfer {
    mandates = List.copyOf(mandates);
  }

  /**
   * Who offered the mandates, when and why.
   *
   * @param by the account
   * @param byStaff whether a Geschäftsführer or administrator did so for a locked account
   * @param reason why
   * @param at when
   */
  record Offer(UserId by, boolean byStaff, TransferReason reason, Instant at) {}

  /**
   * An offered mandate.
   *
   * @param id the public ID
   * @param number the number
   */
  record Item(String id, int number) {}

  /**
   * How an offer ended.
   *
   * @param by who decided
   * @param at when
   * @param keptBack what did not change hands although accepted
   */
  record Decision(UserId by, Instant at, List<Kept> keptBack) {

    /**
     * Copies the list.
     *
     * @param by who decided
     * @param at when
     * @param keptBack what stayed behind
     */
    Decision {
      keptBack = List.copyOf(keptBack);
    }
  }

  /**
   * A mandate that did not change hands.
   *
   * @param number the number
   * @param obstacle why
   */
  record Kept(int number, Obstacle obstacle) {}

  /**
   * The IDs of the offered mandates.
   *
   * @return the public IDs
   */
  List<String> mandateIds() {
    return mandates.stream().map(Item::id).toList();
  }

  /**
   * Converts a new, open transfer to a MongoDB document.
   *
   * @return the document
   */
  Document toBson() {
    return new Document("_id", id)
        .append(FROM_FIELD, from.value())
        .append(TO_FIELD, to.value())
        .append(OFFERED_BY, offer.by().value())
        .append(BY_STAFF, offer.byStaff())
        .append(REASON, offer.reason().name())
        .append(
            MANDATES_FIELD,
            mandates.stream()
                .map(item -> new Document("id", item.id()).append(NUMBER, item.number()))
                .toList())
        .append(STATUS_FIELD, status.name())
        .append(OFFERED_AT, Date.from(offer.at()));
  }

  /**
   * Converts what stayed behind.
   *
   * @param keptBack the mandates
   * @return a document for each
   */
  static List<Document> toBson(List<Kept> keptBack) {
    return keptBack.stream()
        .map(kept -> new Document(NUMBER, kept.number()).append(OBSTACLE, kept.obstacle().name()))
        .toList();
  }

  /**
   * Reads a MongoDB document.
   *
   * @param document the document
   * @return the transfer
   */
  static Transfer fromBson(Document document) {
    return new Transfer(
        document.getString("_id"),
        new UserId(document.get(FROM_FIELD, UUID.class)),
        new UserId(document.get(TO_FIELD, UUID.class)),
        new Offer(
            new UserId(document.get(OFFERED_BY, UUID.class)),
            document.getBoolean(BY_STAFF),
            TransferReason.valueOf(document.getString(REASON)),
            document.getDate(OFFERED_AT).toInstant()),
        document.getList(MANDATES_FIELD, Document.class).stream()
            .map(item -> new Item(item.getString("id"), item.getInteger(NUMBER)))
            .toList(),
        TransferStatus.valueOf(document.getString(STATUS_FIELD)),
        decision(document));
  }

  /**
   * Reads how an offer ended.
   *
   * @param document the document
   * @return the decision, or {@code null} while open
   */
  private static @Nullable Decision decision(Document document) {
    UUID by = document.get(DECIDED_BY, UUID.class);
    Date at = document.getDate(DECIDED_AT);
    if (by == null || at == null) {
      return null;
    }
    return new Decision(
        new UserId(by),
        at.toInstant(),
        document.getList(KEPT_BACK, Document.class, List.of()).stream()
            .map(kept ->
                new Kept(kept.getInteger(NUMBER), Obstacle.valueOf(kept.getString(OBSTACLE))))
            .toList());
  }
}
