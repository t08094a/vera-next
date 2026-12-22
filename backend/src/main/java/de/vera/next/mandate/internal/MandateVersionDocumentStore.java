package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.WrappedDataKey;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The stored PDFs of the closed versions (021 research R3, FR-015). The application inserts, reads
 * and removes them with their mandate, never changes them; only the key maintenance updates them.
 */
@Component
class MandateVersionDocumentStore {

  /** Name of the collection. */
  static final String COLLECTION = "mandate_version_documents";

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template
   */
  MandateVersionDocumentStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Inserts the PDF of a version; a second one for the same version is rejected by the index.
   *
   * @param document the stored PDF
   */
  void insert(VersionDocument document) {
    mongo.insert(document.toBson(), COLLECTION);
  }

  /**
   * The PDF of a version.
   *
   * @param mandateId the mandate
   * @param number the version number
   * @return the stored PDF, if any
   */
  Optional<VersionDocument> find(String mandateId, int number) {
    return Optional.ofNullable(
            mongo.findOne(
                Query.query(where("mandateId").is(mandateId).and("number").is(number)),
                Document.class,
                COLLECTION))
        .map(VersionDocument::fromBson);
  }

  /**
   * Whether a version has its PDF.
   *
   * @param mandateId the mandate
   * @param number the version number
   * @return true if stored
   */
  boolean exists(String mandateId, int number) {
    return mongo.exists(
        Query.query(where("mandateId").is(mandateId).and("number").is(number)), COLLECTION);
  }

  /**
   * Removes all PDFs of a mandate, with the mandate (021 FR-015).
   *
   * @param mandateId the mandate
   */
  void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Re-encrypts all PDFs of a mandate with a new data key, for the key maintenance.
   *
   * @param protection the encryption
   * @param mandateId the mandate
   * @param oldKey the old data key
   * @param newKey the new data key
   * @return the number of re-encrypted documents
   */
  int reencrypt(
      ContentProtection protection,
      String mandateId,
      WrappedDataKey oldKey,
      WrappedDataKey newKey) {
    List<VersionDocument> documents =
        mongo
            .find(Query.query(where("mandateId").is(mandateId)), Document.class, COLLECTION)
            .stream()
            .map(VersionDocument::fromBson)
            .toList();
    for (VersionDocument document : documents) {
      byte[] content =
          protection.reencryptVersion(
              document.content(),
              ContentProtection.VERSION_DOCUMENT,
              mandateId,
              document.number(),
              oldKey,
              newKey);
      mongo.updateFirst(
          Query.query(where("_id").is(document.id())),
          new Update().set("content", new Binary(content)),
          COLLECTION);
    }
    return documents.size();
  }
}
