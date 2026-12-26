package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The letters of terminations and revocations (030 data-model.md: mandate_letters), encrypted with
 * the data key of the mandate and bound to their ID. A letter is stored and removed in the
 * transaction that changes the reference in the mandate, so no file stays without reference (030
 * FR-031). Letters stay at the reduction of the retention run and go with the mandate (030 FR-030).
 */
@Component
class MandateLetterStore {

  /** Name of the collection. */
  static final String COLLECTION = "mandate_letters";

  /** Data type of the file in the protection context. */
  private static final String CONTENT = "mandate_letters.content";

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the store.
   *
   * @param mongo the template
   * @param protector encryption of the protection module
   */
  MandateLetterStore(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Stores a checked letter; runs in the transaction that stores its reference.
   *
   * @param mandate the mandate, for its ID and data key
   * @param letter the letter
   */
  void insert(MandateDocument mandate, CheckedLetter letter) {
    String id = letter.reference().id();
    mongo.insert(
        new Document("_id", id)
            .append("mandateId", mandate.id())
            .append(
                "content",
                new Binary(protector.encrypt(letter.content(), mandate.dataKey(), context(id))))
            .append("createdAt", Date.from(letter.reference().storedAt())),
        COLLECTION);
  }

  /**
   * Reads and decrypts a letter of a mandate.
   *
   * @param id the ID of the file
   * @param mandate the mandate it must belong to
   * @return the bytes, empty if there is no such letter of this mandate
   */
  Optional<byte[]> read(String id, MandateDocument mandate) {
    Document found =
        mongo.findOne(
            Query.query(where("_id").is(id).and("mandateId").is(mandate.id())),
            Document.class,
            COLLECTION);
    return Optional.ofNullable(found)
        .map(letter ->
            protector.decrypt(
                letter.get("content", Binary.class).getData(), mandate.dataKey(), context(id)));
  }

  /**
   * Removes letters.
   *
   * @param ids the IDs of the files
   */
  void remove(Collection<String> ids) {
    if (!ids.isEmpty()) {
      mongo.remove(Query.query(where("_id").in(ids)), COLLECTION);
    }
  }

  /**
   * Removes all letters of a mandate, with the mandate (030 FR-031).
   *
   * @param mandateId the mandate
   */
  void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Re-encrypts all letters of a mandate with a new data key, for the key maintenance.
   *
   * @param mandateId the mandate
   * @param oldKey the old data key
   * @param newKey the new data key
   */
  void reencrypt(String mandateId, WrappedDataKey oldKey, WrappedDataKey newKey) {
    Query ofMandate = Query.query(where("mandateId").is(mandateId));
    ofMandate.fields().include("_id");
    List<String> ids =
        mongo.find(ofMandate, Document.class, COLLECTION).stream()
            .map(letter -> letter.getString("_id"))
            .toList();
    // One at a time: a letter has up to 10 MB.
    for (String id : ids) {
      Query letter = Query.query(where("_id").is(id));
      Document found = mongo.findOne(letter, Document.class, COLLECTION);
      if (found != null) {
        byte[] plain =
            protector.decrypt(found.get("content", Binary.class).getData(), oldKey, context(id));
        mongo.updateFirst(
            letter,
            new Update().set("content", new Binary(protector.encrypt(plain, newKey, context(id)))),
            COLLECTION);
      }
    }
  }

  /**
   * The associated data of a letter.
   *
   * @param id the ID of the file
   * @return the context
   */
  private static ProtectionContext context(String id) {
    return new ProtectionContext(CONTENT, id);
  }
}
