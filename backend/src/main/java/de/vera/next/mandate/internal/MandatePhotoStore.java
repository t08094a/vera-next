package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Collection {@code mandate_photos} (spec 010 FR-021, data-model.md, research R2).
 *
 * <p>Image and thumbnail are encrypted with the data key of the mandate; the ciphertext is bound to
 * the photo ID, so it cannot be moved to another photo. Removing the data key of a mandate makes
 * its photos unreadable at once; the documents are removed as well.
 */
@Component
public class MandatePhotoStore {

  /** Name of the collection. */
  public static final String COLLECTION = "mandate_photos";

  /** Data type of the image in the protection context. */
  private static final String IMAGE = "mandate_photos.image";

  /** Data type of the thumbnail in the protection context. */
  private static final String THUMBNAIL = "mandate_photos.thumbnail";

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the store.
   *
   * @param mongo the template
   * @param protector encryption of the protection module
   */
  MandatePhotoStore(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Stores a processed photo.
   *
   * @param photoId the new photo ID
   * @param mandateId the mandate
   * @param positionId the position
   * @param key the data key of the mandate
   * @param photo the processed photo
   * @param now the time
   */
  void insert(
      String photoId,
      String mandateId,
      String positionId,
      WrappedDataKey key,
      PhotoProcessing.Processed photo,
      Instant now) {
    mongo.insert(
        new Document("_id", photoId)
            .append("mandateId", mandateId)
            .append("positionId", positionId)
            .append(
                "image",
                new Binary(
                    protector.encrypt(photo.image(), key, new ProtectionContext(IMAGE, photoId))))
            .append(
                "thumbnail",
                new Binary(
                    protector.encrypt(
                        photo.thumbnail(), key, new ProtectionContext(THUMBNAIL, photoId))))
            .append("width", photo.width())
            .append("height", photo.height())
            .append("bytes", photo.image().length)
            .append("createdAt", Date.from(now)),
        COLLECTION);
  }

  /**
   * Reads and decrypts a photo of a mandate.
   *
   * @param photoId the photo ID
   * @param mandateId the mandate the photo must belong to
   * @param key the data key of the mandate
   * @param thumbnail whether the thumbnail is wanted
   * @return the JPEG bytes, empty if there is no such photo of this mandate
   */
  Optional<byte[]> read(String photoId, String mandateId, WrappedDataKey key, boolean thumbnail) {
    Document found =
        mongo.findOne(
            Query.query(where("_id").is(photoId).and("mandateId").is(mandateId)),
            Document.class,
            COLLECTION);
    if (found == null) {
      return Optional.empty();
    }
    String field = thumbnail ? "thumbnail" : "image";
    byte[] ciphertext = found.get(field, Binary.class).getData();
    return Optional.of(
        protector.decrypt(
            ciphertext, key, new ProtectionContext(thumbnail ? THUMBNAIL : IMAGE, photoId)));
  }

  /**
   * Removes photos.
   *
   * @param photoIds the photo IDs
   */
  public void remove(Collection<String> photoIds) {
    if (!photoIds.isEmpty()) {
      mongo.remove(Query.query(where("_id").in(photoIds)), COLLECTION);
    }
  }

  /**
   * IDs of the stored photos of a mandate, to keep only existing photos when a version restores a
   * removed position (020 FR-010, FR-017).
   *
   * @param mandateId the mandate
   * @return the IDs
   */
  Set<String> idsOf(String mandateId) {
    Set<String> ids = new java.util.HashSet<>();
    mongo
        .getCollection(COLLECTION)
        .find(new Document("mandateId", mandateId))
        .projection(new Document("_id", 1))
        .forEach(found -> ids.add(found.getString("_id")));
    return ids;
  }

  /**
   * Removes all photos of a mandate, for its deletion.
   *
   * @param mandateId the mandate
   */
  public void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Removes the photos of a mandate that no position refers to any more.
   *
   * @param mandateId the mandate
   * @param referenced the photo IDs the positions refer to
   * @param createdBefore only photos created before this time, so that an upload in progress keeps
   *     its photo
   * @return the number removed
   */
  long removeUnreferenced(String mandateId, Set<String> referenced, Instant createdBefore) {
    return mongo
        .remove(
            Query.query(
                where("mandateId")
                    .is(mandateId)
                    .and("_id")
                    .nin(referenced)
                    .and("createdAt")
                    .lt(Date.from(createdBefore))),
            COLLECTION)
        .getDeletedCount();
  }

  /**
   * The mandates that have photos created before a time.
   *
   * @param createdBefore the time
   * @return the mandate IDs without repetition
   */
  List<String> mandatesWithPhotosBefore(Instant createdBefore) {
    return mongo
        .getCollection(COLLECTION)
        .distinct(
            "mandateId",
            new Document("createdAt", new Document("$lt", Date.from(createdBefore))),
            String.class)
        .into(new java.util.ArrayList<>());
  }

  /**
   * Re-encrypts all photos of a mandate with a new data key, for the key maintenance.
   *
   * @param mandateId the mandate
   * @param oldKey the old data key
   * @param newKey the new data key
   * @return the number of photos
   */
  int reencrypt(String mandateId, WrappedDataKey oldKey, WrappedDataKey newKey) {
    List<Document> photos =
        mongo.find(Query.query(where("mandateId").is(mandateId)), Document.class, COLLECTION);
    for (Document photo : photos) {
      String id = photo.getString("_id");
      mongo.updateFirst(
          Query.query(where("_id").is(id)),
          new Update()
              .set("image", reencrypt(photo, "image", IMAGE, id, oldKey, newKey))
              .set("thumbnail", reencrypt(photo, "thumbnail", THUMBNAIL, id, oldKey, newKey)),
          COLLECTION);
    }
    return photos.size();
  }

  /**
   * Re-encrypts one field.
   *
   * @param photo the document
   * @param field the field
   * @param dataType the data type of the field
   * @param id the photo ID
   * @param oldKey the old data key
   * @param newKey the new data key
   * @return the new ciphertext
   */
  private Binary reencrypt(
      Document photo,
      String field,
      String dataType,
      String id,
      WrappedDataKey oldKey,
      WrappedDataKey newKey) {
    ProtectionContext context = new ProtectionContext(dataType, id);
    byte[] plain = protector.decrypt(photo.get(field, Binary.class).getData(), oldKey, context);
    return new Binary(protector.encrypt(plain, newKey, context));
  }
}
