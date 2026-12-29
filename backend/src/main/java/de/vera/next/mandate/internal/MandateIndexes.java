package de.vera.next.mandate.internal;

import de.vera.next.mandate.internal.draft.DraftStore;
import de.vera.next.mandate.internal.transfer.TransferStore;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

/**
 * Creates the indexes of data-model.md: mandates at start, before requests are accepted.
 *
 * <p>Unique mandate number (FR-020) and unique creation request per trusted person (FR-021);
 * further indexes for the list and the archiving.
 */
@Component
class MandateIndexes implements SmartLifecycle {

  private final MongoTemplate mongo;
  private volatile boolean running;

  /**
   * Creates the component.
   *
   * @param mongo the template
   */
  MandateIndexes(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  /** Creates the indexes; existing ones are kept. */
  @Override
  public void start() {
    var indexes = mongo.indexOps(MandateRepository.COLLECTION);
    indexes.createIndex(new Index().on("mandateNumber", Sort.Direction.ASC).unique());
    indexes.createIndex(
        new Index()
            .on("ownerId", Sort.Direction.ASC)
            .on("creationRequestId", Sort.Direction.ASC)
            .unique());
    indexes.createIndex(
        new Index()
            .on("ownerId", Sort.Direction.ASC)
            .on("status", Sort.Direction.ASC)
            .on("mandateNumber", Sort.Direction.ASC));
    indexes.createIndex(
        new Index().on("status", Sort.Direction.ASC).on("termination.endsOn", Sort.Direction.ASC));
    // Feature 004 (data-model.md: mandates, Neue Indizes): residues of erroneous and objected
    // mandates by deletion time, and the sparse mark of the deleted data without retention duty.
    indexes.createIndex(
        new Index().on("status", Sort.Direction.ASC).on("deletedAt", Sort.Direction.ASC));
    indexes.createIndex(new Index().on(RetentionMarks.REDUCED_AT, Sort.Direction.ASC).sparse());
    // Feature 010 (data-model.md: mandate_photos): photos by mandate; the collection exists before
    // the first transaction writes to it.
    if (!mongo.collectionExists(MandatePhotoStore.COLLECTION)) {
      mongo.createCollection(MandatePhotoStore.COLLECTION);
    }
    mongo
        .indexOps(MandatePhotoStore.COLLECTION)
        .createIndex(new Index().on("mandateId", Sort.Direction.ASC));
    // Feature 030 (data-model.md: MandateLetter.mandateId): letters by mandate.
    if (!mongo.collectionExists(MandateLetterStore.COLLECTION)) {
      mongo.createCollection(MandateLetterStore.COLLECTION);
    }
    mongo
        .indexOps(MandateLetterStore.COLLECTION)
        .createIndex(new Index().on("mandateId", Sort.Direction.ASC));
    // Feature 044 (data-model.md: SignedDocument): signed documents by mandate.
    if (!mongo.collectionExists(SignedDocumentStore.COLLECTION)) {
      mongo.createCollection(SignedDocumentStore.COLLECTION);
    }
    mongo
        .indexOps(SignedDocumentStore.COLLECTION)
        .createIndex(new Index().on("mandateId", Sort.Direction.ASC));
    // Feature 046 (data-model.md: mandate_queries): queries of the office.
    MandateQueryStore.createIndexes(mongo);
    // Feature 021 (data-model.md: MandateVersionDocument.mandateId, .number): one PDF per version.
    if (!mongo.collectionExists(MandateVersionDocumentStore.COLLECTION)) {
      mongo.createCollection(MandateVersionDocumentStore.COLLECTION);
    }
    mongo
        .indexOps(MandateVersionDocumentStore.COLLECTION)
        .createIndex(
            new Index()
                .on("mandateId", Sort.Direction.ASC)
                .on("number", Sort.Direction.ASC)
                .unique());
    // Feature 020 (data-model.md: MandateVersion.number): one version per number and mandate; the
    // collection exists before the first transaction writes to it.
    if (!mongo.collectionExists(MandateVersionStore.COLLECTION)) {
      mongo.createCollection(MandateVersionStore.COLLECTION);
    }
    mongo
        .indexOps(MandateVersionStore.COLLECTION)
        .createIndex(
            new Index()
                .on("mandateId", Sort.Direction.ASC)
                .on("number", Sort.Direction.ASC)
                .unique());
    // Feature 025 (data-model.md: mandate_drafts): one draft per account and form target.
    DraftStore.createIndexes(mongo);
    // Feature 049 (data-model.md: mandate_transfers): one open transfer per mandate.
    TransferStore.createIndexes(mongo);
    if (!mongo.collectionExists(MandateNumberAllocator.COLLECTION)) {
      mongo.createCollection(MandateNumberAllocator.COLLECTION);
    }
    running = true;
  }

  /** Nothing to stop. */
  @Override
  public void stop() {
    running = false;
  }

  /**
   * Tells whether the indexes were created.
   *
   * @return true after start
   */
  @Override
  public boolean isRunning() {
    return running;
  }
}
