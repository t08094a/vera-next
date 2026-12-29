package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.bson.Document;
import org.bson.types.Binary;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * The closed versions of the insurance certificate (020 research R2; data-model.md:
 * MandateVersion). The application inserts, reads and removes them with their mandate, but never
 * changes them; its database role has no update right on the collection. Only the key maintenance
 * (maintenance role) and the retention run change them.
 */
@Component
class MandateVersionStore {

  /** Name of the collection. */
  static final String COLLECTION = "mandate_versions";

  /** Snapshots the search holds in memory at once (026). */
  private static final int SNAPSHOTS_AT_ONCE = 5;

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo the template
   */
  MandateVersionStore(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Inserts a closed version; a second version with the same number of the same mandate is rejected
   * by the unique index.
   *
   * @param version the version
   * @throws org.springframework.dao.DuplicateKeyException if the number is taken
   */
  void insert(MandateVersion version) {
    mongo.insert(version.toBson(), COLLECTION);
  }

  /**
   * All closed versions of a mandate by number.
   *
   * @param mandateId the mandate
   * @return the versions, oldest first
   */
  List<MandateVersion> all(String mandateId) {
    return mongo
        .find(
            Query.query(where("mandateId").is(mandateId))
                .with(Sort.by(Sort.Direction.ASC, "number")),
            Document.class,
            COLLECTION)
        .stream()
        .map(MandateVersion::fromBson)
        .toList();
  }

  /**
   * Numbers and valid-from dates of the closed versions of several mandates, without any content
   * (026 research R2).
   *
   * @param mandateIds the mandates
   * @return the heads by mandate and descending number
   */
  List<VersionHead> heads(Collection<String> mandateIds) {
    Query query =
        Query.query(where("mandateId").in(mandateIds))
            .with(
                Sort.by(Sort.Direction.ASC, "mandateId")
                    .and(Sort.by(Sort.Direction.DESC, "number")));
    query.fields().include("mandateId", "number", "validFrom");
    return mongo.find(query, Document.class, COLLECTION).stream()
        .map(document ->
            new VersionHead(
                document.getString("mandateId"),
                document.get("number", Number.class).intValue(),
                LocalDate.parse(document.getString("validFrom"))))
        .toList();
  }

  /**
   * When the last version of each mandate was closed, without any content (040 research R1).
   *
   * @param mandateIds the mandates
   * @return the closings by mandate; mandates without a closed version are missing
   */
  Map<String, VersionClosing> lastClosings(Collection<String> mandateIds) {
    Query query = Query.query(where("mandateId").in(mandateIds));
    query.fields().include("mandateId", "number", "closedAt");
    return mongo.find(query, Document.class, COLLECTION).stream()
        .collect(
            Collectors.toMap(
                document -> document.getString("mandateId"),
                document ->
                    new VersionClosing(
                        document.get("number", Number.class).intValue(),
                        document.getDate("closedAt").toInstant()),
                BinaryOperator.maxBy(Comparator.comparingInt(VersionClosing::number))));
  }

  /**
   * The encrypted snapshots of chosen versions of a mandate, without their summaries (026 research
   * R2). They are read from the database batch by batch while the stream is used, so never all of
   * them are in memory because of this read.
   *
   * @param mandateId the mandate
   * @param numbers the numbers of the versions
   * @return the snapshots by descending number, to be closed by the caller
   */
  Stream<VersionSnapshot> snapshots(String mandateId, Collection<Integer> numbers) {
    Query query =
        Query.query(where("mandateId").is(mandateId).and("number").in(numbers))
            .with(Sort.by(Sort.Direction.DESC, "number"))
            .cursorBatchSize(SNAPSHOTS_AT_ONCE);
    query.fields().include("number", "content");
    return mongo.stream(query, Document.class, COLLECTION)
        .map(document ->
            new VersionSnapshot(
                document.get("number", Number.class).intValue(),
                document.get("content", Binary.class)));
  }

  /**
   * Head of a closed version.
   *
   * @param mandateId the mandate
   * @param number the number
   * @param validFrom from when it applies
   */
  record VersionHead(String mandateId, int number, LocalDate validFrom) {}

  /**
   * Closing of a version.
   *
   * @param number the number
   * @param closedAt when it was closed
   */
  record VersionClosing(int number, Instant closedAt) {}

  /**
   * Encrypted snapshot of a closed version.
   *
   * @param number the number
   * @param content the ciphertext
   */
  record VersionSnapshot(int number, Binary content) {}

  /**
   * One closed version.
   *
   * @param mandateId the mandate
   * @param number the number
   * @return the version, if closed
   */
  Optional<MandateVersion> find(String mandateId, int number) {
    return Optional.ofNullable(
            mongo.findOne(
                Query.query(where("mandateId").is(mandateId).and("number").is(number)),
                Document.class,
                COLLECTION))
        .map(MandateVersion::fromBson);
  }

  /**
   * The closed version with the highest number.
   *
   * @param mandateId the mandate
   * @return the latest version, if any
   */
  Optional<MandateVersion> latest(String mandateId) {
    return Optional.ofNullable(
            mongo.findOne(
                Query.query(where("mandateId").is(mandateId))
                    .with(Sort.by(Sort.Direction.DESC, "number"))
                    .limit(1),
                Document.class,
                COLLECTION))
        .map(MandateVersion::fromBson);
  }

  /**
   * Whether a mandate has any closed version.
   *
   * @param mandateId the mandate
   * @return true with at least version 1 closed
   */
  boolean hasAny(String mandateId) {
    return mongo.exists(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Removes all versions of a mandate, with the mandate (erroneous creation, objection; 020
   * FR-014).
   *
   * @param mandateId the mandate
   */
  void removeAllOf(String mandateId) {
    mongo.remove(Query.query(where("mandateId").is(mandateId)), COLLECTION);
  }

  /**
   * Re-encrypts all versions of a mandate with a new data key, for the key maintenance; needs the
   * update right of the maintenance role.
   *
   * @param protection the encryption
   * @param mandateId the mandate
   * @param oldKey the old data key
   * @param newKey the new data key
   * @return the number of re-encrypted versions
   */
  int reencrypt(
      ContentProtection protection,
      String mandateId,
      WrappedDataKey oldKey,
      WrappedDataKey newKey) {
    List<MandateVersion> versions = all(mandateId);
    for (MandateVersion version : versions) {
      byte[] content =
          protection.reencryptVersion(
              version.content(),
              ContentProtection.VERSION_CONTENT,
              mandateId,
              version.number(),
              oldKey,
              newKey);
      byte[] summary =
          protection.reencryptVersion(
              version.summary(),
              ContentProtection.VERSION_SUMMARY,
              mandateId,
              version.number(),
              oldKey,
              newKey);
      mongo.updateFirst(
          Query.query(where("_id").is(version.id())),
          new Update().set("content", new Binary(content)).set("summary", new Binary(summary)),
          COLLECTION);
    }
    return versions.size();
  }

  /**
   * Stores the reduced snapshot and summary of a version (004 FR-003, 020 FR-014); only the
   * retention run, whose role may update the collection, calls it.
   *
   * @param version the version as read
   * @param content the reduced snapshot, encrypted
   * @param summary the reduced summary, encrypted
   * @param now the time of the reduction
   */
  void storeReduced(MandateVersion version, byte[] content, byte[] summary, Instant now) {
    mongo.updateFirst(
        Query.query(where("_id").is(version.id())),
        new Update()
            .set("content", new Binary(content))
            .set("summary", new Binary(summary))
            .set("reducedAt", java.util.Date.from(now)),
        COLLECTION);
  }
}
