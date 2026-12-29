package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The signed documents of the mandates (044 data-model.md: SignedDocument), one entry per file.
 * Content and label are encrypted with the data key of the mandate and bound to the ID of the
 * document (044 FR-031). Every query names the mandate, so an ID alone never finds a document.
 */
@Component
class SignedDocumentStore {

  /** Name of the collection. */
  static final String COLLECTION = "signed_documents";

  /** Data type of the file in the protection context. */
  private static final String CONTENT = "signed_documents.content";

  /** Data type of the label in the protection context. */
  private static final String LABEL = "signed_documents.label";

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the store.
   *
   * @param mongo the template
   * @param protector encryption of the protection module
   */
  SignedDocumentStore(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Stores a document; runs in the transaction that claims the mandate.
   *
   * @param mandate the mandate, for its ID and data key
   * @param document the details
   * @param content the checked bytes
   */
  void insert(MandateDocument mandate, SignedDocument document, byte[] content) {
    String id = document.id();
    Document entry =
        new Document("_id", id)
            .append("mandateId", mandate.id())
            .append("kind", document.kind().name())
            .append("mediaType", document.mediaType().value())
            .append("bytes", document.bytes())
            .append("storedAt", Date.from(document.storedAt()))
            .append("content", encrypted(content, mandate.dataKey(), CONTENT, id));
    if (document.versionNumber() != null) {
      entry.append("versionNumber", document.versionNumber());
    }
    if (document.label() != null) {
      byte[] label = document.label().getBytes(StandardCharsets.UTF_8);
      entry.append("label", encrypted(label, mandate.dataKey(), LABEL, id));
    }
    if (document.addedToArchived()) {
      entry.append("addedToArchived", true);
    }
    mongo.insert(entry, COLLECTION);
  }

  /**
   * The documents of a mandate without their content.
   *
   * @param mandate the mandate
   * @return the documents, the newest first
   */
  List<SignedDocument> all(MandateDocument mandate) {
    Query query =
        Query.query(where("mandateId").is(mandate.id()))
            .with(Sort.by(Sort.Direction.DESC, "storedAt").and(Sort.by("_id")));
    query.fields().exclude("content");
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(entry -> details(entry, mandate.dataKey()))
        .toList();
  }

  /**
   * One document of a mandate without its content.
   *
   * @param mandate the mandate it must belong to
   * @param id the ID
   * @return the document, empty if the mandate has no such one
   */
  Optional<SignedDocument> find(MandateDocument mandate, String id) {
    Query query = one(mandate.id(), id);
    query.fields().exclude("content");
    return Optional.ofNullable(mongo.findOne(query, Document.class, COLLECTION))
        .map(entry -> details(entry, mandate.dataKey()));
  }

  /**
   * Reads and decrypts the content of a document.
   *
   * @param mandate the mandate it must belong to
   * @param id the ID
   * @return the bytes, empty if the mandate has no such document
   */
  Optional<byte[]> read(MandateDocument mandate, String id) {
    return Optional.ofNullable(mongo.findOne(one(mandate.id(), id), Document.class, COLLECTION))
        .map(
            entry -> decrypted(entry.get("content", Binary.class), mandate.dataKey(), CONTENT, id));
  }

  /**
   * What the documents of a mandate take up.
   *
   * @param count the number of documents
   * @param bytes the total size of the files
   */
  record Usage(int count, long bytes) {}

  /**
   * Counts and sums up the documents of a mandate.
   *
   * @param mandateId the mandate
   * @return number and total size
   */
  Usage usage(String mandateId) {
    Query query = Query.query(where("mandateId").is(mandateId));
    query.fields().include("bytes");
    List<Document> entries = mongo.find(query, Document.class, COLLECTION);
    return new Usage(
        entries.size(),
        entries.stream().mapToLong(entry -> entry.get("bytes", Number.class).longValue()).sum());
  }

  /**
   * Removes a document.
   *
   * @param mandateId the mandate it must belong to
   * @param id the ID
   */
  void remove(String mandateId, String id) {
    mongo.remove(one(mandateId, id), COLLECTION);
  }

  /**
   * Removes the documents of some kinds, at the reduction of the retention run (044 FR-040).
   *
   * @param mandateId the mandate
   * @param kinds the kinds
   */
  void removeAllOf(String mandateId, Collection<SignedDocumentKind> kinds) {
    mongo.remove(
        Query.query(
            where("mandateId")
                .is(mandateId)
                .and("kind")
                .in(kinds.stream().map(SignedDocumentKind::name).toList())),
        COLLECTION);
  }

  /**
   * Removes all documents of a mandate, with the mandate (044 FR-041).
   *
   * @param mandateId the mandate
   */
  void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Re-encrypts all documents of a mandate with a new data key, for the key maintenance.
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
            .map(entry -> entry.getString("_id"))
            .toList();
    // One at a time: a document has up to 10 MB.
    for (String id : ids) {
      Document found = mongo.findOne(one(mandateId, id), Document.class, COLLECTION);
      if (found == null) {
        continue;
      }
      byte[] content = decrypted(found.get("content", Binary.class), oldKey, CONTENT, id);
      Update update = new Update().set("content", encrypted(content, newKey, CONTENT, id));
      Binary label = found.get("label", Binary.class);
      if (label != null) {
        update.set("label", encrypted(decrypted(label, oldKey, LABEL, id), newKey, LABEL, id));
      }
      mongo.updateFirst(one(mandateId, id), update, COLLECTION);
    }
  }

  /**
   * Reads the details of an entry.
   *
   * @param entry the stored entry, with or without content
   * @param key the data key of the mandate
   * @return the details
   */
  private SignedDocument details(Document entry, WrappedDataKey key) {
    String id = entry.getString("_id");
    return new SignedDocument(
        id,
        SignedDocumentKind.valueOf(entry.getString("kind")),
        entry.getInteger("versionNumber"),
        label(entry.get("label", Binary.class), key, id),
        LetterReference.MediaType.of(entry.getString("mediaType")),
        entry.get("bytes", Number.class).intValue(),
        entry.getDate("storedAt").toInstant(),
        entry.getBoolean("addedToArchived", false));
  }

  /**
   * Decrypts a label.
   *
   * @param stored the stored label, or null
   * @param key the data key
   * @param id the ID of the document
   * @return the label, or null
   */
  private @Nullable String label(@Nullable Binary stored, WrappedDataKey key, String id) {
    return stored == null
        ? null
        : new String(decrypted(stored, key, LABEL, id), StandardCharsets.UTF_8);
  }

  /**
   * Encrypts a value of a document.
   *
   * @param plain the value
   * @param key the data key
   * @param type the data type
   * @param id the ID of the document
   * @return the value to store
   */
  private Binary encrypted(byte[] plain, WrappedDataKey key, String type, String id) {
    return new Binary(protector.encrypt(plain, key, new ProtectionContext(type, id)));
  }

  /**
   * Decrypts a value of a document.
   *
   * @param stored the stored value
   * @param key the data key
   * @param type the data type
   * @param id the ID of the document
   * @return the value
   */
  private byte[] decrypted(Binary stored, WrappedDataKey key, String type, String id) {
    return protector.decrypt(stored.getData(), key, new ProtectionContext(type, id));
  }

  /**
   * Selects one document of a mandate.
   *
   * @param mandateId the mandate
   * @param id the ID of the document
   * @return the query
   */
  private static Query one(String mandateId, String id) {
    return Query.query(where("_id").is(id).and("mandateId").is(mandateId));
  }
}
