package de.vera.next.banking.internal;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import de.vera.next.banking.Bank;
import de.vera.next.banking.internal.DirectoryVersion.Origin;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Downloaded versions of the bank sort code directory in the collection {@value #COLLECTION} (007
 * data-model, research R4). Versions are immutable: one document per version with the SHA-256 of
 * the source as {@code _id}, so several instances store the same version only once (T-B13). The
 * role {@code veraApp} may find, insert and remove, but not update.
 */
@Component
@ConditionalOnWebApplication
public class BankDirectoryVersions {

  /** Name of the collection. */
  public static final String COLLECTION = "bank_directory_versions";

  /** Number of versions kept: the current and the previous one. */
  static final int KEPT = 2;

  private static final Logger LOG = LoggerFactory.getLogger(BankDirectoryVersions.class);

  private final MongoTemplate mongo;

  /**
   * Creates the store.
   *
   * @param mongo database access
   */
  BankDirectoryVersions(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /**
   * Stores a downloaded version.
   *
   * @param version the checked version
   * @param sourceUrl where it was downloaded
   * @param downloadedAt when
   * @return true if stored, false if another instance stored it already
   */
  public boolean insert(DirectoryVersion version, String sourceUrl, Instant downloadedAt) {
    List<Document> banks = new ArrayList<>(version.banks().size());
    for (Bank bank : version.banks().values()) {
      banks.add(
          new Document("bankCode", bank.bankCode())
              .append("name", bank.name())
              .append("place", bank.place())
              .append("bic", bank.bic()));
    }
    Document document =
        new Document("_id", version.checksum())
            .append("validFrom", version.validFrom().toString())
            .append("validUntil", version.validUntil().toString())
            .append("sourceUrl", sourceUrl)
            .append("downloadedAt", Date.from(downloadedAt))
            .append("bankCount", banks.size())
            .append("banks", banks);
    try {
      mongo.getCollection(COLLECTION).insertOne(document);
      return true;
    } catch (MongoWriteException e) {
      if (e.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
        return false;
      }
      throw e;
    }
  }

  /**
   * Reads all stored versions. A version that breaks a rule is skipped and reported, so a damaged
   * document cannot reach the display.
   *
   * @return the versions
   */
  public List<DirectoryVersion> all() {
    List<DirectoryVersion> versions = new ArrayList<>();
    for (Document document : mongo.getCollection(COLLECTION).find()) {
      DirectoryVersion version = version(document);
      if (version != null) {
        versions.add(version);
      }
    }
    return versions;
  }

  /**
   * Tells whether a version with this start of validity is stored.
   *
   * @param validFrom the start of validity
   * @return true if stored
   */
  public boolean containsValidFrom(LocalDate validFrom) {
    return mongo
            .getCollection(COLLECTION)
            .countDocuments(new Document("validFrom", validFrom.toString()))
        > 0;
  }

  /**
   * Removes all but the {@value #KEPT} versions with the latest start of validity.
   *
   * @return the number of removed versions
   */
  public long removeOld() {
    List<String> keep = new ArrayList<>();
    for (Document document :
        mongo
            .getCollection(COLLECTION)
            .find()
            .projection(new Document("_id", 1))
            .sort(new Document("validFrom", -1))
            .limit(KEPT)) {
      keep.add(document.getString("_id"));
    }
    return mongo
        .getCollection(COLLECTION)
        .deleteMany(new Document("_id", new Document("$nin", keep)))
        .getDeletedCount();
  }

  /**
   * Converts and checks a stored document.
   *
   * @param document the document
   * @return the version, or null if it breaks a rule
   */
  private static @Nullable DirectoryVersion version(Document document) {
    try {
      Map<String, Bank> banks = new TreeMap<>();
      for (Document bank : document.getList("banks", Document.class)) {
        Bank checked =
            BankDirectoryParser.bank(
                bank.getString("bankCode"),
                bank.getString("name"),
                bank.getString("place"),
                bank.getString("bic"));
        banks.put(checked.bankCode(), checked);
      }
      return new DirectoryVersion(
          LocalDate.parse(document.getString("validFrom")),
          LocalDate.parse(document.getString("validUntil")),
          document.getString("_id"),
          Origin.DOWNLOADED,
          banks);
    } catch (RuntimeException e) {
      LOG.error("Stored bank directory version skipped: {}", e.getClass().getSimpleName());
      return null;
    }
  }
}
