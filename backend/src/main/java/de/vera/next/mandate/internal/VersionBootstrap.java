package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import de.vera.next.organisation.Letterhead;
import de.vera.next.organisation.LetterheadCompleted;
import de.vera.next.shared.StateConflictException;
import de.vera.next.trustedperson.TrustedPersonDetailsCompleted;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gives every mandate that existed before the versioning a closed version 1 from its current
 * content (020 research R8, Assumptions): closing time and start are the creation of the mandate,
 * valid from is the valid-from date of the mandate. Repeatable: a mandate with a version or an open
 * version is left alone, and the unique index allows version 1 only once, also with several
 * instances. Only the web application runs it; the other processes have no right to insert
 * versions.
 */
@ConditionalOnWebApplication
@Component
class VersionBootstrap {

  private static final Logger LOG = LoggerFactory.getLogger(VersionBootstrap.class);

  /** Random bytes of a version ID. */
  private static final int ID_BYTES = 16;

  private final MongoTemplate mongo;
  private final MandateVersionStore versions;
  private final MandateVersionDocumentStore documentStore;
  private final VersionDocuments documents;
  private final Letterhead letterhead;
  private final ContentProtection protection;
  private final ChangeLog changeLog;
  private final TransactionTemplate transactions;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param versions the closed versions
   * @param documentStore the stored PDFs (021)
   * @param documents the creation of the PDFs (021)
   * @param letterhead the letterhead; documents are created only once it is complete (021)
   * @param protection the encryption
   * @param changeLog the change log
   * @param transactionManager the MongoDB transaction manager
   */
  VersionBootstrap(
      MongoTemplate mongo,
      MandateVersionStore versions,
      MandateVersionDocumentStore documentStore,
      VersionDocuments documents,
      Letterhead letterhead,
      ContentProtection protection,
      ChangeLog changeLog,
      PlatformTransactionManager transactionManager) {
    this.mongo = mongo;
    this.versions = versions;
    this.documentStore = documentStore;
    this.documents = documents;
    this.letterhead = letterhead;
    this.protection = protection;
    this.changeLog = changeLog;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /** Runs once the application is ready. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    run();
    createMissingDocuments();
  }

  /**
   * Creates version 1 for every mandate without versions and without open version.
   *
   * @return the number of versions created by this run
   */
  int run() {
    List<Document> candidates =
        mongo.find(
            Query.query(
                where("status").ne(MandateStatus.DELETED.name()).and("openVersion").exists(false)),
            Document.class,
            MandateRepository.COLLECTION);
    int created = 0;
    for (Document found : candidates) {
      MandateDocument mandate = MandateDocument.fromBson(found);
      if (versions.hasAny(mandate.id())) {
        continue;
      }
      try {
        transactions.executeWithoutResult(status -> createFirst(mandate));
        created++;
      } catch (DuplicateKeyException concurrent) {
        // Another instance created version 1 in between.
      }
    }
    if (created > 0) {
      LOG.info("version_bootstrap created={}", created);
    }
    return created;
  }

  /**
   * Creates the documents after an administrator stored a complete letterhead (021 FR-015a), in the
   * background so that the change of the letterhead is answered right away.
   *
   * @param completed the event
   */
  @EventListener
  void afterLetterhead(LetterheadCompleted completed) {
    Thread.ofVirtual().name("version-documents").start(this::createMissingDocuments);
  }

  /**
   * Creates the documents that waited for the details of a trusted person after she stored name and
   * phone (023 FR-008), in the background so that her change is answered right away.
   *
   * @param completed the event
   */
  @EventListener
  void afterTrustedPersonDetails(TrustedPersonDetailsCompleted completed) {
    Thread.ofVirtual().name("version-documents").start(this::createMissingDocuments);
  }

  /**
   * Creates the PDF of every closed version that has none, in the layout of today (021 FR-015a):
   * versions closed before 021 and the versions 1 created above. Waits while the letterhead lacks a
   * required part, since a stored document never changes, and per mandate while its trusted person
   * lacks name or phone (023 FR-008); the document then shows her details at its creation. Reduced
   * versions get none: their snapshot no longer holds what the document showed. A failure is logged
   * and retried at the next start.
   *
   * @return the number of documents created by this run
   */
  synchronized int createMissingDocuments() {
    if (letterhead.current().incomplete()) {
      LOG.info("version_document_bootstrap_waiting reason=letterhead_incomplete");
      return 0;
    }
    Query keys = Query.query(where("reducedAt").exists(false));
    keys.fields().include("mandateId").include("number");
    int created = 0;
    try (Stream<Document> found =
        mongo.stream(keys, Document.class, MandateVersionStore.COLLECTION)) {
      for (Document key : (Iterable<Document>) found::iterator) {
        String mandateId = key.getString("mandateId");
        int number = key.getInteger("number");
        if (!documentStore.exists(mandateId, number) && createDocument(mandateId, number)) {
          created++;
        }
      }
    }
    if (created > 0) {
      LOG.info("version_document_bootstrap created={}", created);
    }
    return created;
  }

  /**
   * Creates and stores the document of one version. The insert updates the mandate on the condition
   * that its data key is still the one used, so a key rotation running at the same time either sees
   * the document or makes the insert fail (write conflict); a document encrypted with a retired key
   * is never stored.
   *
   * @param mandateId the mandate
   * @param number the version
   * @return whether a document was stored
   */
  private boolean createDocument(String mandateId, int number) {
    Document mandateFound =
        mongo.findOne(
            Query.query(where("_id").is(mandateId).and("status").ne(MandateStatus.DELETED.name())),
            Document.class,
            MandateRepository.COLLECTION);
    Optional<MandateVersion> version = versions.find(mandateId, number);
    if (mandateFound == null || version.isEmpty()) {
      return false;
    }
    MandateDocument mandate = MandateDocument.fromBson(mandateFound);
    try {
      StoredContent snapshot = protection.decryptVersion(version.get(), mandate.dataKey());
      VersionDocument document = documents.create(mandate, version.get(), snapshot);
      Boolean stored =
          transactions.execute(status -> {
            long sameKey =
                mongo
                    .updateFirst(
                        Query.query(
                            where("_id")
                                .is(mandateId)
                                .and("dataKey")
                                .is(mandateFound.get("dataKey"))),
                        new Update().currentDate("documentsCreatedAt"),
                        MandateRepository.COLLECTION)
                    .getMatchedCount();
            if (sameKey != 1) {
              return false;
            }
            documentStore.insert(document);
            return true;
          });
      return Boolean.TRUE.equals(stored);
    } catch (DuplicateKeyException concurrent) {
      // Another instance created the document in between.
      return false;
    } catch (StateConflictException waiting) {
      // The trusted person has not stored name and phone yet (023 FR-008); tried again at the next
      // start or after she stored them.
      LOG.info(
          "version_document_bootstrap_waiting mandate={} version={} reason={}",
          mandateId,
          number,
          waiting.code());
      return false;
    } catch (RuntimeException failure) {
      LOG.warn(
          "version_document_bootstrap_failed mandate={} version={} cause={}",
          mandateId,
          number,
          failure.getClass().getSimpleName());
      return false;
    }
  }

  /**
   * Creates the closed version 1 of a mandate; runs inside the transaction.
   *
   * @param found the mandate as listed
   */
  private void createFirst(MandateDocument found) {
    // Read again inside the transaction: a mandate opened, changed or deleted since the list was
    // read is left alone.
    Document current =
        mongo.findOne(
            Query.query(
                where("_id")
                    .is(found.id())
                    .and("version")
                    .is(found.version())
                    .and("status")
                    .ne(MandateStatus.DELETED.name())
                    .and("openVersion")
                    .exists(false)),
            Document.class,
            MandateRepository.COLLECTION);
    if (current == null) {
      return;
    }
    MandateDocument mandate = MandateDocument.fromBson(current);
    StoredContent stored = protection.decrypt(mandate);
    VersionSummary summary = VersionChanges.between(null, stored.content());
    versions.insert(
        new MandateVersion(
            newId(),
            mandate.id(),
            1,
            mandate.createdAt(),
            mandate.createdAt(),
            stored.content().validFrom(),
            VersionKind.NEW,
            summary.totals().after(),
            summary.totals().before(),
            protection.encryptVersion(stored, mandate.dataKey(), mandate.id(), 1),
            protection.encryptSummary(summary, mandate.dataKey(), mandate.id(), 1),
            null));
    changeLog.record(
        new ChangeRecord(
            ChangeActor.system(),
            "MANDATE",
            mandate.id(),
            ChangeAction.VERSION_CLOSED,
            List.of(
                new FieldChange("versionNumber", null, "1"),
                new FieldChange("versionValidFrom", null, stored.content().validFrom().toString())),
            mandate.dataKey(),
            Map.of(),
            mandate.createdAt()));
  }

  /**
   * Creates a version ID.
   *
   * @return 128 random bits in Base64url without padding
   */
  private String newId() {
    byte[] bytes = new byte[ID_BYTES];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
