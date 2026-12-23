package de.vera.next.trustedperson.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The collection {@code trusted_person_details} (023 data-model.md, research R2): one document per
 * account, the details encrypted as JSON with a data key of the account, bound to the data type and
 * the account. In plain text only version, completeness, the wrapped key and the time of the last
 * change. Writes are conditional on the version read before (FR-010).
 */
@Component
public class TrustedPersonDetailsStore {

  /** The collection. */
  static final String COLLECTION = "trusted_person_details";

  /** Data type of the ciphertext, part of the associated data. */
  static final String DATA_TYPE = "TRUSTED_PERSON_DETAILS";

  /** JSON of the details; only records of strings are written. */
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  private final MongoTemplate mongo;
  private final DataProtector protector;

  /**
   * Creates the store.
   *
   * @param mongo database access
   * @param protector encryption of the details
   */
  TrustedPersonDetailsStore(MongoTemplate mongo, DataProtector protector) {
    this.mongo = mongo;
    this.protector = protector;
  }

  /**
   * Reads the stored document of an account, still encrypted.
   *
   * @param account the account
   * @return the document, or empty if nothing was stored yet
   */
  Optional<Stored> find(UserId account) {
    Document found =
        mongo.findOne(Query.query(where("_id").is(id(account))), Document.class, COLLECTION);
    return Optional.ofNullable(found).map(TrustedPersonDetailsStore::stored);
  }

  /**
   * Reads the stored documents of several accounts, still encrypted.
   *
   * @param accounts the accounts
   * @return the document per account that has one
   */
  Map<UserId, Stored> findAll(Set<UserId> accounts) {
    List<String> ids = accounts.stream().map(TrustedPersonDetailsStore::id).toList();
    Map<UserId, Stored> found = new HashMap<>();
    for (Document document :
        mongo.find(Query.query(where("_id").in(ids)), Document.class, COLLECTION)) {
      Stored stored = stored(document);
      found.put(UserId.parse(stored.id()), stored);
    }
    return found;
  }

  /**
   * Reads all stored documents, for the key maintenance.
   *
   * @return the documents
   */
  List<Stored> all() {
    return mongo.findAll(Document.class, COLLECTION).stream()
        .map(TrustedPersonDetailsStore::stored)
        .toList();
  }

  /**
   * Decrypts the details of a document.
   *
   * @param stored the document
   * @return the details
   * @throws de.vera.next.protection.DataProtectionException if they cannot be decrypted
   */
  TrustedPersonDetails decrypt(Stored stored) {
    byte[] plaintext = protector.decrypt(stored.content(), stored.dataKey(), context(stored.id()));
    return JSON.readValue(plaintext, TrustedPersonDetails.class);
  }

  /**
   * Encrypts details for an account.
   *
   * @param account the account ID as stored
   * @param details the details
   * @param key the data key
   * @return the ciphertext
   */
  byte[] encrypt(String account, TrustedPersonDetails details, WrappedDataKey key) {
    return protector.encrypt(JSON.writeValueAsBytes(details), key, context(account));
  }

  /**
   * Creates a new data key.
   *
   * @return the wrapped key
   */
  WrappedDataKey newDataKey() {
    return protector.newDataKey();
  }

  /**
   * Inserts the first details of an account with version 1, in the running transaction.
   *
   * @param account the account
   * @param details the details
   * @param key the new data key
   * @param now the time of the change
   * @throws org.springframework.dao.DuplicateKeyException if details were stored concurrently
   */
  void insert(UserId account, TrustedPersonDetails details, WrappedDataKey key, Instant now) {
    String id = id(account);
    mongo.insert(
        new Document("_id", id)
            .append("version", 1L)
            .append("complete", true)
            .append("dataKey", new Binary(key.bytes()))
            .append("content", new Binary(encrypt(id, details, key)))
            .append("updatedAt", Date.from(now)),
        COLLECTION);
  }

  /**
   * Stores details of an account that has none yet, without change log; only for local test data
   * and integration tests, never for a change by the person (023 research R10).
   *
   * @param account the account
   * @param details the details
   * @param now the time
   * @return whether they were stored; {@code false} if the account already has details
   */
  public boolean seedIfAbsent(UserId account, TrustedPersonDetails details, Instant now) {
    if (find(account).isPresent()) {
      return false;
    }
    try {
      insert(account, details, newDataKey(), now);
      return true;
    } catch (org.springframework.dao.DuplicateKeyException concurrent) {
      return false;
    }
  }

  /**
   * Replaces the details if the version is still the one read before, in the running transaction.
   *
   * @param stored the document read before
   * @param details the new details
   * @param now the time of the change
   * @return whether the details were replaced; {@code false} if changed concurrently
   */
  boolean update(Stored stored, TrustedPersonDetails details, Instant now) {
    long modified =
        mongo
            .updateFirst(
                Query.query(where("_id").is(stored.id()).and("version").is(stored.version())),
                new Update()
                    .set("version", stored.version() + 1)
                    .set("complete", true)
                    .set("content", new Binary(encrypt(stored.id(), details, stored.dataKey())))
                    .set("updatedAt", Date.from(now)),
                COLLECTION)
            .getModifiedCount();
    return modified == 1;
  }

  /**
   * Stores a new data key and the content encrypted with it, if the version is unchanged; for the
   * key maintenance. The version goes up, so a change by the person that read the old key fails
   * with a stale version instead of encrypting with the retired key.
   *
   * @param stored the document read before
   * @param key the new data key
   * @param content the content encrypted with the new key
   * @return whether the key was replaced
   */
  boolean replaceKey(Stored stored, WrappedDataKey key, byte[] content) {
    return mongo
            .updateFirst(
                Query.query(where("_id").is(stored.id()).and("version").is(stored.version())),
                new Update()
                    .set("version", stored.version() + 1)
                    .set("dataKey", new Binary(key.bytes()))
                    .set("content", new Binary(content)),
                COLLECTION)
            .getModifiedCount()
        == 1;
  }

  /**
   * The ID of the document of an account.
   *
   * @param account the account
   * @return the account ID as text
   */
  static String id(UserId account) {
    return account.value().toString();
  }

  /**
   * The associated data of the ciphertext of an account.
   *
   * @param account the account ID as stored
   * @return the context
   */
  private static ProtectionContext context(String account) {
    return new ProtectionContext(DATA_TYPE, account);
  }

  /**
   * Reads a stored document.
   *
   * @param document the BSON document
   * @return the stored details, still encrypted
   */
  private static Stored stored(Document document) {
    return new Stored(
        Objects.requireNonNull(document.getString("_id"), "_id"),
        document.get("version", Number.class).longValue(),
        Boolean.TRUE.equals(document.getBoolean("complete")),
        WrappedDataKey.of(document.get("dataKey", Binary.class).getData()),
        document.get("content", Binary.class).getData(),
        document.getDate("updatedAt").toInstant());
  }

  /**
   * A stored document, still encrypted.
   *
   * @param id the account ID as text
   * @param version the version
   * @param complete whether name and phone are stored
   * @param dataKey the wrapped data key
   * @param content the encrypted details
   * @param updatedAt the time of the last change
   */
  @SuppressWarnings("ArrayRecordComponent") // ciphertext, never exposed outside the module
  record Stored(
      String id,
      long version,
      boolean complete,
      WrappedDataKey dataKey,
      byte[] content,
      Instant updatedAt) {

    @Override
    public boolean equals(@org.jspecify.annotations.Nullable Object other) {
      return other instanceof Stored that && id.equals(that.id) && version == that.version;
    }

    @Override
    public int hashCode() {
      return Objects.hash(id, version);
    }

    @Override
    public String toString() {
      return "Stored[" + id + ", version " + version + "]";
    }
  }
}
