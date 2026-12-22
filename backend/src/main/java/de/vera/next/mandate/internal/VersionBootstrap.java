package de.vera.next.mandate.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeActor;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.FieldChange;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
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
  private final ContentProtection protection;
  private final ChangeLog changeLog;
  private final TransactionTemplate transactions;
  private final SecureRandom random = new SecureRandom();

  /**
   * Creates the component.
   *
   * @param mongo database access
   * @param versions the closed versions
   * @param protection the encryption
   * @param changeLog the change log
   * @param transactionManager the MongoDB transaction manager
   */
  VersionBootstrap(
      MongoTemplate mongo,
      MandateVersionStore versions,
      ContentProtection protection,
      ChangeLog changeLog,
      PlatformTransactionManager transactionManager) {
    this.mongo = mongo;
    this.versions = versions;
    this.protection = protection;
    this.changeLog = changeLog;
    this.transactions = new TransactionTemplate(transactionManager);
  }

  /** Runs once the application is ready. */
  @EventListener(ApplicationReadyEvent.class)
  void atStart() {
    run();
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
