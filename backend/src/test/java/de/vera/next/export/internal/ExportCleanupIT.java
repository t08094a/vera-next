package de.vera.next.export.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.export.ExportWebTest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * Expiry and restart (005 tasks.md T031; FR-013, FR-015; research R2, R9): downloads until {@code
 * expiresAt}, then 404, file deleted, status {@code EXPIRED}; at a restart every export ends.
 */
class ExportCleanupIT extends ExportWebTest {

  @Autowired private ExportCleanup cleanup;

  @Value("${vera.export.directory}")
  private Path directory;

  /**
   * Any number of downloads until the end, then nothing.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("beliebig oft bis expiresAt, danach 404, Datei gelöscht, EXPIRED, removeAt")
  void expiry() throws Exception {
    TrustedPerson person = exporter();
    Finished finished = export(person, TAX_AUDIT_ALL);
    UUID id = UUID.fromString(finished.id());

    for (int i = 0; i < 3; i++) {
      assertThat(download(person, finished.id()).getResponse().getStatus()).isEqualTo(200);
    }
    assertThat(
            count(
                "security_events",
                new Document("type", "EXPORT_DOWNLOADED").append("subjectIds", finished.id())))
        .isEqualTo(3);
    Document stored = stored(id);
    assertThat(stored.getDate("expiresAt").toInstant())
        .isEqualTo(stored.getDate("finishedAt").toInstant().plus(Duration.ofHours(24)));
    assertThat(stored.getDate("removeAt").toInstant())
        .isEqualTo(stored.getDate("expiresAt").toInstant().plus(Duration.ofHours(24)));
    assertThat(directory.resolve(id + ".zip")).exists();
    if (directory.getFileSystem().supportedFileAttributeViews().contains("posix")) {
      assertThat(
              PosixFilePermissions.toString(
                  Files.getPosixFilePermissions(directory.resolve(id + ".zip"))))
          .isEqualTo("rw-------");
    }

    clock.advance(Duration.ofHours(24));
    person = logInAgain(person);
    assertThat(download(person, finished.id()).getResponse().getStatus()).isEqualTo(404);
    cleanup.expire();

    assertThat(stored(id).getString("status")).isEqualTo("EXPIRED");
    assertThat(directory.resolve(id + ".zip")).doesNotExist();
  }

  /**
   * At a restart running exports fail, ready ones expire and every file is deleted.
   *
   * @throws Exception if writing a file fails
   */
  @Test
  @DisplayName("Neustart: RUNNING → FAILED, READY → EXPIRED, alle Dateien gelöscht")
  void restart() throws Exception {
    UUID running = insert("RUNNING");
    UUID ready = insert("READY");
    Files.createDirectories(directory);
    Files.write(directory.resolve(ready + ".zip"), new byte[] {1});
    Files.write(directory.resolve(running + ".part"), new byte[] {1});
    Path foreign = directory.resolve("fremde-datei.txt");
    Files.write(foreign, new byte[] {1});

    cleanup.endAll();

    assertThat(stored(running).getString("status")).isEqualTo("FAILED");
    assertThat(stored(ready).getString("status")).isEqualTo("EXPIRED");
    try (var files = Files.list(directory)) {
      assertThat(files).containsExactly(foreign);
    }
    Files.delete(foreign);
  }

  /**
   * Every 15 minutes files of exports that are neither running nor ready are deleted, for example
   * after another instance ended them at its start; files of running and ready exports and foreign
   * files stay (security-review.md, second review).
   *
   * @throws Exception if writing a file fails
   */
  @Test
  @DisplayName(
      "alle 15 Minuten: Dateien ohne laufenden oder bereiten Export gelöscht, andere bleiben")
  void sweep() throws Exception {
    UUID running = insert("RUNNING");
    UUID ready = insert("READY");
    UUID ended = insert("EXPIRED");
    UUID removed = UUID.randomUUID();
    Files.createDirectories(directory);
    List<Path> kept =
        List.of(
            directory.resolve(running + ".part"),
            directory.resolve(running + ".history"),
            directory.resolve(ready + ".zip"),
            directory.resolve("fremde-datei.txt"));
    List<Path> orphans =
        List.of(directory.resolve(ended + ".zip"), directory.resolve(removed + ".part"));
    for (Path file : kept) {
      Files.write(file, new byte[] {1});
    }
    for (Path file : orphans) {
      Files.write(file, new byte[] {1});
    }

    cleanup.expire();

    try (var files = Files.list(directory)) {
      assertThat(files).containsExactlyInAnyOrderElementsOf(kept);
    }
    for (Path file : kept) {
      Files.delete(file);
    }
  }

  /**
   * Stores an export directly.
   *
   * @param status the status
   * @return the ID
   */
  private UUID insert(String status) {
    UUID id = UUID.randomUUID();
    Date now = Date.from(clock.instant());
    mongo
        .getCollection("exports")
        .insertOne(
            new Document("_id", id)
                .append("kind", "TAX_AUDIT")
                .append("scope", new Document("type", "ALL"))
                .append("requestedBy", UUID.randomUUID())
                .append("requestedByName", "andere.person")
                .append("requestedAt", now)
                .append("status", status)
                .append("expiresAt", Date.from(clock.instant().plus(Duration.ofHours(1)))));
    return id;
  }

  /**
   * Reads a stored export.
   *
   * @param id the ID
   * @return the document
   */
  private Document stored(UUID id) {
    Document found = mongo.getCollection("exports").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }
}
