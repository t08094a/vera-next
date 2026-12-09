package de.vera.next.export.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ends exports (005 FR-013, FR-015; research R2, R9, R11): every 15 minutes a ready export past
 * {@code expiresAt} becomes {@code EXPIRED} and its file is deleted, and files of exports that are
 * neither running nor ready are deleted. At the start of the web application every export ends:
 * {@code RUNNING} becomes {@code FAILED}, {@code READY} becomes {@code EXPIRED}, and every file of
 * an export in the directory is deleted. That also covers a restore, for which the application is
 * stopped. Only in the web application, never in the processes of retention and maintenance.
 */
@Component
@ConditionalOnWebApplication
class ExportCleanup implements ApplicationRunner {

  private static final Logger LOG = LoggerFactory.getLogger(ExportCleanup.class);

  private final MongoTemplate mongo;
  private final ExportStore store;
  private final Clock clock;

  /**
   * Creates the cleanup.
   *
   * @param mongo database access
   * @param store the export directory
   * @param clock time source
   */
  ExportCleanup(MongoTemplate mongo, ExportStore store, Clock clock) {
    this.mongo = mongo;
    this.store = store;
    this.clock = clock;
  }

  /**
   * Ends all exports at the start.
   *
   * @param args the application arguments
   */
  @Override
  public void run(ApplicationArguments args) {
    endAll();
  }

  /** Ends all exports and deletes all files (research R9). */
  void endAll() {
    Instant now = clock.instant();
    Date removeAt = Date.from(now.plus(ExportJob.KEPT));
    long failed =
        mongo
            .updateMulti(
                Query.query(where("status").is(ExportCollections.RUNNING)),
                new Update()
                    .set("status", ExportCollections.FAILED)
                    .set("finishedAt", Date.from(now))
                    .set("removeAt", removeAt)
                    .set("failure", "Restart"),
                ExportCollections.EXPORTS)
            .getModifiedCount();
    long expired =
        mongo
            .updateMulti(
                Query.query(where("status").is(ExportCollections.READY)),
                new Update()
                    .set("status", ExportCollections.EXPIRED)
                    .set("expiresAt", Date.from(now))
                    .set("removeAt", removeAt),
                ExportCollections.EXPORTS)
            .getModifiedCount();
    int files = store.deleteAll();
    LOG.info("exports_ended failed={} expired={} files={}", failed, expired, files);
  }

  /**
   * Expires ready exports past their end and deletes their files, then deletes files left behind,
   * every 15 minutes.
   */
  @Scheduled(fixedDelayString = "PT15M", initialDelayString = "PT15M")
  void expire() {
    Instant now = clock.instant();
    Query due =
        Query.query(
            where("status").is(ExportCollections.READY).and("expiresAt").lte(Date.from(now)));
    due.fields().include("_id", "expiresAt");
    for (Document export : mongo.find(due, Document.class, ExportCollections.EXPORTS)) {
      UUID id = export.get("_id", UUID.class);
      // The file goes first: if deleting fails, the export stays READY and the next run tries
      // again; a download checks expiresAt itself.
      if (delete(id)) {
        mongo.updateFirst(
            Query.query(where("_id").is(id).and("status").is(ExportCollections.READY)),
            new Update().set("status", ExportCollections.EXPIRED),
            ExportCollections.EXPORTS);
      }
    }
    sweep();
  }

  /**
   * Deletes the files of exports that are neither running nor ready (security-review.md, second
   * review): left behind when another instance ended the export at its start, when the document was
   * removed, or when deleting failed before. A running export inserts its document before it writes
   * a file and stays {@code RUNNING} until its file is published, so its files are kept.
   */
  void sweep() {
    Set<UUID> files = store.ids();
    if (files.isEmpty()) {
      return;
    }
    Query alive =
        Query.query(
            where("_id")
                .in(files)
                .and("status")
                .in(ExportCollections.RUNNING, ExportCollections.READY));
    alive.fields().include("_id");
    Set<UUID> kept = new HashSet<>();
    for (Document export : mongo.find(alive, Document.class, ExportCollections.EXPORTS)) {
      kept.add(export.get("_id", UUID.class));
    }
    files.removeAll(kept);
    for (UUID id : files) {
      if (delete(id)) {
        LOG.info("export_orphan_deleted exportId={}", id);
      }
    }
  }

  /**
   * Deletes the files of an export; a failure is logged, the next run tries again.
   *
   * @param id the export
   * @return whether the files are gone
   */
  private boolean delete(UUID id) {
    try {
      store.delete(id);
      return true;
    } catch (UncheckedIOException notDeleted) {
      LOG.warn("export_file_not_deleted exportId={}", id);
      return false;
    }
  }
}
