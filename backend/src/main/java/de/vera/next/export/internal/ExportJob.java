package de.vera.next.export.internal;

import static org.springframework.data.mongodb.core.query.Criteria.where;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.identity.AccountDirectory;
import de.vera.next.mandate.ExportKind;
import de.vera.next.mandate.ExportScope;
import de.vera.next.mandate.MandateExport;
import de.vera.next.shared.UserId;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Creates the file of an accepted export in the background (005 research R1, R8, R10, R11): reads
 * the mandates of the scope, writes the encrypted archive as {@code .part}, renames it when
 * complete, stores counts and checksum and records {@code EXPORT_CREATED}, both in one transaction,
 * so an export is never available without its event. Any failure leaves no file behind, marks the
 * export {@code FAILED} and records {@code EXPORT_FAILED} without content. One thread, so exports
 * of the instance never run in parallel.
 */
@Component
@ConditionalOnWebApplication
class ExportJob {

  /** Availability of a finished file (FR-013). */
  static final Duration AVAILABLE = Duration.ofHours(24);

  /** Time the document stays after the file is gone (data-model.md: exports.removeAt). */
  static final Duration KEPT = Duration.ofHours(24);

  /** Reason of {@code EXPORT_FAILED}. */
  static final String GENERATION_FAILED = "GENERATION_FAILED";

  private static final Logger LOG = LoggerFactory.getLogger(ExportJob.class);

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Mandates between two pauses (research R10). */
  private static final int GROUP = 100;

  private final MongoTemplate mongo;
  private final MandateExport mandates;
  private final AccountDirectory directory;
  private final ExportStore store;
  private final ExportEvents events;
  private final TransactionTemplate transactions;
  private final Clock clock;
  private final Duration pause;
  private final ExecutorService executor =
      Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "vera-export");
        thread.setDaemon(true);
        return thread;
      });

  /**
   * An accepted export.
   *
   * @param id the export
   * @param requestedBy the requesting person
   * @param kind the kind
   * @param scope the scope
   * @param trustedPerson user name of the trusted person of the scope, if any
   * @param password the password; cleared by the job
   */
  @SuppressWarnings("ArrayRecordComponent") // a char array, so the job can clear the password
  record Order(
      UUID id,
      UserId requestedBy,
      ExportKind kind,
      ExportScope scope,
      @Nullable String trustedPerson,
      char[] password) {

    /**
     * Hides the password.
     *
     * @return the ID and kind only
     */
    @Override
    public String toString() {
      return "Order[" + id + ", " + kind + "]";
    }
  }

  /**
   * Creates the job.
   *
   * @param mongo database access
   * @param mandates reading of the mandates
   * @param directory user names of the responsible trusted persons
   * @param store the export directory
   * @param events security events
   * @param transactionManager transactions of MongoDB
   * @param clock time source
   * @param pause pause after each group of mandates ({@code vera.export.pause})
   */
  @SuppressWarnings("TooManyParameters") // collaborators of the job and one setting
  ExportJob(
      MongoTemplate mongo,
      MandateExport mandates,
      AccountDirectory directory,
      ExportStore store,
      ExportEvents events,
      PlatformTransactionManager transactionManager,
      Clock clock,
      @Value("${vera.export.pause:PT0.05S}") Duration pause) {
    this.mongo = mongo;
    this.mandates = mandates;
    this.directory = directory;
    this.store = store;
    this.events = events;
    this.transactions = new TransactionTemplate(transactionManager);
    this.clock = clock;
    this.pause = pause;
  }

  /**
   * Starts the creation of the file in the background.
   *
   * @param order the accepted export
   */
  void start(Order order) {
    executor.execute(() -> run(order));
  }

  /** Stops the thread when the application ends; a running export ends as failed at restart. */
  @PreDestroy
  void stop() {
    executor.shutdownNow();
  }

  /**
   * Creates the file of an export.
   *
   * @param order the accepted export
   */
  void run(Order order) {
    UUID id = order.id();
    try {
      ExportWriter.Counts counts;
      try (EncryptedArchive archive = EncryptedArchive.create(store.part(id), order.password());
          ExportWriter writer =
              new ExportWriter(
                  archive,
                  store.history(id),
                  JSON,
                  new ExportWriter.Header(
                      order.kind(), clock.instant(), order.scope(), order.trustedPerson()))) {
        Map<UserId, String> owners = new HashMap<>();
        int[] written = {0};
        mandates.forEach(
            order.scope(),
            order.kind(),
            mandate -> {
              writer.mandate(mandate, ownerName(mandate.owner(), owners));
              written[0]++;
              if (written[0] % GROUP == 0) {
                pause();
              }
            });
        counts = writer.finish();
      }
      String checksum = sha256(store.part(id));
      store.publish(id);
      finished(order, counts, checksum);
    } catch (IOException | RuntimeException failure) {
      failed(id, failure);
    } finally {
      Arrays.fill(order.password(), '\0');
    }
  }

  /**
   * Stores the finished export together with its event; a file of an export that ended meanwhile
   * (restart) is removed. If the event cannot be written, the export stays {@code RUNNING} and the
   * caller marks it as failed.
   *
   * @param order the export
   * @param counts the checksums
   * @param checksum SHA-256 of the file
   */
  private void finished(Order order, ExportWriter.Counts counts, String checksum) {
    boolean available =
        Boolean.TRUE.equals(
            transactions.execute(status -> {
              if (!makeReady(order.id(), counts, checksum)) {
                return false;
              }
              events.created(
                  order.requestedBy(), subjects(order), details(order, counts, checksum));
              return true;
            }));
    if (!available) {
      store.delete(order.id());
      return;
    }
    LOG.info(
        "export_created exportId={} mandates={} history={}",
        order.id(),
        counts.mandates(),
        counts.history());
  }

  /**
   * Marks a running export as ready with its counts, checksum and end of availability.
   *
   * @param id the export
   * @param counts the checksums
   * @param checksum SHA-256 of the file
   * @return {@code false} if the export is no longer running
   */
  private boolean makeReady(UUID id, ExportWriter.Counts counts, String checksum) {
    Instant now = clock.instant();
    Instant expiresAt = now.plus(AVAILABLE);
    return mongo
            .updateFirst(
                running(id),
                new Update()
                    .set("status", ExportCollections.READY)
                    .set("finishedAt", Date.from(now))
                    .set("expiresAt", Date.from(expiresAt))
                    .set("removeAt", Date.from(expiresAt.plus(KEPT)))
                    .set(
                        "counts",
                        new Document("mandates", counts.mandates())
                            .append("history", counts.history())
                            .append("insuredSumTotal", counts.insuredSumTotal().toPlainString()))
                    .set("sha256", checksum),
                ExportCollections.EXPORTS)
            .getModifiedCount()
        > 0;
  }

  /**
   * Marks a failed export and removes its files; the reason contains the exception class only. The
   * event comes first, so whoever sees the failure finds it recorded; the export ends as failed
   * even if the event cannot be written, because a running export blocks every further one.
   *
   * @param id the export
   * @param failure the failure
   */
  private void failed(UUID id, Exception failure) {
    try {
      store.delete(id);
    } catch (RuntimeException notDeleted) {
      LOG.warn("export_file_not_deleted exportId={}", id);
    }
    try {
      events.failed(id.toString(), GENERATION_FAILED);
    } finally {
      Instant now = clock.instant();
      mongo.updateFirst(
          running(id),
          new Update()
              .set("status", ExportCollections.FAILED)
              .set("finishedAt", Date.from(now))
              .set("removeAt", Date.from(now.plus(KEPT)))
              .set("failure", failure.getClass().getSimpleName()),
          ExportCollections.EXPORTS);
      LOG.warn("export_failed exportId={} failure={}", id, failure.getClass().getSimpleName());
    }
  }

  /**
   * The user name of the responsible trusted person, read once per person.
   *
   * @param owner the person, only set for a full export
   * @param owners the names read so far
   * @return the user name, or {@code null}
   */
  private @Nullable String ownerName(@Nullable UserId owner, Map<UserId, String> owners) {
    if (owner == null) {
      return null;
    }
    String name = owners.get(owner);
    if (name == null) {
      name = directory.usernames(Set.of(owner)).get(owner);
      if (name != null) {
        owners.put(owner, name);
      }
    }
    return name;
  }

  /** Waits between two groups of mandates so other users are not slowed down (research R10). */
  private void pause() {
    if (pause.isZero() || pause.isNegative()) {
      return;
    }
    try {
      Thread.sleep(pause);
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("export interrupted", interrupted);
    }
  }

  /**
   * The affected IDs of {@code EXPORT_CREATED}.
   *
   * @param order the export
   * @return the export ID and, for the scope of one person, her account ID
   */
  private static List<String> subjects(Order order) {
    List<String> subjects = new ArrayList<>(List.of(order.id().toString()));
    UserId owner = order.scope().owner();
    if (owner != null) {
      subjects.add(owner.value().toString());
    }
    return subjects;
  }

  /**
   * The details of {@code EXPORT_CREATED} (data-model.md: security_events).
   *
   * @param order the export
   * @param counts the checksums
   * @param checksum SHA-256 of the file
   * @return the details
   */
  private static Map<String, String> details(
      Order order, ExportWriter.Counts counts, String checksum) {
    Map<String, String> details = new HashMap<>();
    details.put(SecurityEvent.DETAIL_KIND, order.kind().name());
    details.put(SecurityEvent.DETAIL_SCOPE, order.scope().type().name());
    LocalDate from = order.scope().from();
    LocalDate to = order.scope().to();
    if (from != null && to != null) {
      details.put(SecurityEvent.DETAIL_FROM, from.format(DateTimeFormatter.BASIC_ISO_DATE));
      details.put(SecurityEvent.DETAIL_TO, to.format(DateTimeFormatter.BASIC_ISO_DATE));
    }
    details.put(SecurityEvent.DETAIL_COUNT, Integer.toString(counts.mandates()));
    details.put(SecurityEvent.DETAIL_HISTORY_COUNT, Integer.toString(counts.history()));
    details.put(SecurityEvent.DETAIL_CHECKSUM, checksum);
    return details;
  }

  /**
   * The query of a running export.
   *
   * @param id the export
   * @return the query
   */
  private static Query running(UUID id) {
    return Query.query(where("_id").is(id).and("status").is(ExportCollections.RUNNING));
  }

  /**
   * Computes the checksum of a file.
   *
   * @param file the file
   * @return SHA-256 in lower-case hexadecimal
   * @throws IOException if the file cannot be read
   */
  static String sha256(Path file) throws IOException {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      try (InputStream in = new DigestInputStream(Files.newInputStream(file), digest)) {
        in.transferTo(java.io.OutputStream.nullOutputStream());
      }
      return HexFormat.of().formatHex(digest.digest());
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException("SHA-256 not available", missing);
    }
  }
}
