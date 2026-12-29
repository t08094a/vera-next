package de.vera.next.mandate.internal;

import de.vera.next.audit.ChangeLogMaintenance;
import de.vera.next.mandate.MandateKeyMaintenance;
import de.vera.next.mandate.internal.draft.DraftKeyMaintenance;
import de.vera.next.protection.WrappedDataKey;
import java.util.Arrays;
import java.util.List;
import org.bson.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Implementation of {@link MandateKeyMaintenance} (FR-046).
 *
 * <p>Per mandate in one transaction: decrypt the content with the old data key, create a new data
 * key, encrypt and check the content for equality, re-encrypt the change log values of the mandate,
 * and store the new key and content only if the version is unchanged. A mandate changed
 * concurrently is skipped and counted, so the run can be repeated.
 */
@Component
class KeyMaintenance implements MandateKeyMaintenance {

  private static final org.slf4j.Logger LOG =
      org.slf4j.LoggerFactory.getLogger(KeyMaintenance.class);

  private final MongoTemplate mongo;
  private final MandateRepository mandates;
  private final ContentProtection protection;
  private final ChangeLogMaintenance changeLog;
  private final TransactionTemplate transactions;
  private final MandatePhotoStore photos;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore documents;
  private final MandateLetterStore letters;
  private final SignedDocumentStore signedDocuments;
  private final MandateQueryStore queries;
  private final DraftKeyMaintenance drafts;

  /**
   * Creates the component.
   *
   * @param mongo the template
   * @param mandates the repository
   * @param protection encryption of the content
   * @param changeLog re-encryption of the change log
   * @param transactionManager the MongoDB transaction manager
   * @param photos the photos, encrypted with the same data key (spec 010 FR-021)
   * @param versions the closed versions, encrypted with the same data key (spec 020 FR-021)
   * @param documents the stored PDFs of the versions, encrypted with the same key (spec 021)
   * @param letters the letters of the terminations, encrypted with the same key (030 FR-021)
   * @param signedDocuments the signed documents, encrypted with the same key (044 FR-031)
   * @param queries the queries of the office, encrypted with the same key (046 FR-024)
   * @param drafts the drafts of the mandate forms, with own data keys (spec 025 FR-015)
   */
  KeyMaintenance(
      MongoTemplate mongo,
      MandateRepository mandates,
      ContentProtection protection,
      ChangeLogMaintenance changeLog,
      PlatformTransactionManager transactionManager,
      MandatePhotoStore photos,
      MandateVersionStore versions,
      MandateVersionDocumentStore documents,
      MandateLetterStore letters,
      SignedDocumentStore signedDocuments,
      MandateQueryStore queries,
      DraftKeyMaintenance drafts) {
    this.mongo = mongo;
    this.photos = photos;
    this.versions = versions;
    this.documents = documents;
    this.letters = letters;
    this.signedDocuments = signedDocuments;
    this.queries = queries;
    this.drafts = drafts;
    this.mandates = mandates;
    this.protection = protection;
    this.changeLog = changeLog;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /**
   * Re-encrypts every mandate that is not deleted.
   *
   * @return the numbers of the run
   */
  @Override
  public Report reencryptAll() {
    List<Document> all =
        mongo.find(
            Query.query(Criteria.where("status").ne(MandateStatus.DELETED.name())),
            Document.class,
            MandateRepository.COLLECTION);
    int done = 0;
    int entries = 0;
    int skipped = 0;
    for (Document found : all) {
      MandateDocument current = MandateDocument.fromBson(found);
      try {
        entries += transactions.execute(status -> reencrypt(current));
        done++;
      } catch (DataAccessException failure) {
        LOG.warn(
            "key_maintenance_skipped mandate={} cause={}",
            current.id(),
            failure.getClass().getSimpleName());
        skipped++;
      }
    }
    DraftKeyMaintenance.Result draftResult = drafts.reencryptAll();
    return new Report(done, entries, draftResult.drafts(), skipped + draftResult.skipped());
  }

  /**
   * Re-encrypts one mandate; runs inside the transaction.
   *
   * @param current the mandate as found
   * @return the number of re-encrypted change log entries
   * @throws DataAccessException if the mandate changed in between; the run counts it as skipped
   */
  private Integer reencrypt(MandateDocument current) {
    byte[] plaintext = protection.decryptRaw(current);
    WrappedDataKey key = protection.newDataKey();
    byte[] content = protection.encryptRaw(plaintext, key, current.id());
    if (!Arrays.equals(protection.decryptRaw(content, key, current.id()), plaintext)) {
      throw new IllegalStateException("Mandate content differs after re-encryption");
    }
    int entries = changeLog.reencryptValues(current.id(), current.dataKey(), key);
    photos.reencrypt(current.id(), current.dataKey(), key);
    versions.reencrypt(protection, current.id(), current.dataKey(), key);
    documents.reencrypt(protection, current.id(), current.dataKey(), key);
    letters.reencrypt(current.id(), current.dataKey(), key);
    signedDocuments.reencrypt(current.id(), current.dataKey(), key);
    queries.reencrypt(current.id(), current.dataKey(), key);
    if (!mandates.replaceKey(current, key, content)) {
      throw new ConcurrentChange();
    }
    return entries;
  }

  /** The mandate changed during the run; the transaction is rolled back and it is skipped. */
  private static final class ConcurrentChange extends DataAccessException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception. */
    ConcurrentChange() {
      super("Mandate changed during key maintenance");
    }
  }
}
