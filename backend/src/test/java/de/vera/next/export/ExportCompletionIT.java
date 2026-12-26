package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateExport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatcher;
import org.mockito.stubbing.Stubber;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * An export ends together with its event: it is never available without {@code EXPORT_CREATED} and
 * never failed before {@code EXPORT_FAILED} was written (issue #133; FR-011, SC-005).
 */
class ExportCompletionIT extends ExportWebTest {

  @MockitoSpyBean private SecurityEventLog events;

  @MockitoSpyBean private MandateExport mandates;

  @Value("${vera.export.directory}")
  private Path directory;

  /**
   * While the event is being written, nobody else sees the export as available.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Solange EXPORT_CREATED fehlt, ist der Export für andere noch RUNNING")
  void notReadyBeforeEvent() throws Exception {
    TrustedPerson person = exporter();
    List<String> seen = new CopyOnWriteArrayList<>();
    whenRecorded(
        SecurityEventType.EXPORT_CREATED,
        doAnswer(invocation -> {
          seen.add(statusOutsideTransaction());
          return invocation.callRealMethod();
        }));

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("READY");
    assertThat(seen).containsExactly("RUNNING");
    assertThat(events("EXPORT_CREATED")).isOne();
  }

  /**
   * An export whose event cannot be written fails and leaves no file.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("EXPORT_CREATED nicht speicherbar: FAILED, EXPORT_FAILED, keine Datei")
  void failsWithoutEvent() throws Exception {
    TrustedPerson person = exporter();
    whenRecorded(
        SecurityEventType.EXPORT_CREATED,
        doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.EXPORT_CREATED, new IllegalStateException())));

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("FAILED");
    assertThat(finished.state().has("sha256")).isFalse();
    assertThat(download(person, finished.id()).getResponse().getStatus()).isEqualTo(404);
    assertThat(events("EXPORT_CREATED")).isZero();
    assertThat(events("EXPORT_FAILED")).isOne();
    assertThat(hasFiles(finished.id())).isFalse();
  }

  /**
   * An export that a restart ended while its file was being created stays failed: no event and no
   * file.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Während der Erzeugung beendet: bleibt FAILED, kein EXPORT_CREATED, keine Datei")
  void staysFailedIfEndedMeanwhile() throws Exception {
    TrustedPerson person = exporter();
    doAnswer(
            invocation -> {
              mongo
                  .getCollection("exports")
                  .updateOne(
                      new Document("status", "RUNNING"),
                      new Document("$set", new Document("status", "FAILED")));
              return invocation.callRealMethod();
            })
        .when(mandates)
        .forEach(any(), any(), any());

    Finished finished = export(person, TAX_AUDIT_ALL);

    // The export is over for the person before the job notices it and removes the file.
    for (int attempt = 0; attempt < 200 && hasFiles(finished.id()); attempt++) {
      Thread.sleep(50);
    }
    assertThat(hasFiles(finished.id())).isFalse();
    assertThat(awaitFinished(person, finished.id()).path("status").asString()).isEqualTo("FAILED");
    assertThat(events("EXPORT_CREATED")).isZero();
  }

  /**
   * While {@code EXPORT_FAILED} is being written, the export is still running.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Solange EXPORT_FAILED fehlt, ist der Export noch RUNNING")
  void notFailedBeforeEvent() throws Exception {
    TrustedPerson person = exporter();
    breakMandate(person);
    List<String> seen = new CopyOnWriteArrayList<>();
    whenRecorded(
        SecurityEventType.EXPORT_FAILED,
        doAnswer(invocation -> {
          seen.add(statusOutsideTransaction());
          return invocation.callRealMethod();
        }));

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("FAILED");
    assertThat(seen).containsExactly("RUNNING");
    assertThat(events("EXPORT_FAILED")).isOne();
  }

  /**
   * A failed export does not stay running if its event cannot be written; otherwise it would block
   * every further export.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("EXPORT_FAILED nicht speicherbar: trotzdem FAILED")
  void failsEvenWithoutFailureEvent() throws Exception {
    TrustedPerson person = exporter();
    breakMandate(person);
    whenRecorded(
        SecurityEventType.EXPORT_FAILED,
        doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.EXPORT_FAILED, new IllegalStateException())));

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("FAILED");
  }

  /**
   * Whether the export directory holds a file of an export.
   *
   * @param id the export
   * @return {@code true} if there is one
   * @throws IOException if the directory cannot be read
   */
  private boolean hasFiles(String id) throws IOException {
    try (var files = Files.list(directory)) {
      return files.anyMatch(file -> file.getFileName().toString().startsWith(id));
    }
  }

  /**
   * Creates a mandate whose content cannot be decrypted, so the export fails.
   *
   * @param person the responsible person
   * @throws Exception if a request fails
   */
  private void breakMandate(TrustedPerson person) throws Exception {
    storeDirectly(
        createMandate(person),
        new Document("content", new Binary(new byte[] {1, 2, 3, 4, 5, 6, 7, 8})));
  }

  /**
   * Stubs both ways to write an event of a type; other events are written as usual.
   *
   * @param type the type
   * @param stubber the behavior
   */
  private void whenRecorded(SecurityEventType type, Stubber stubber) {
    ArgumentMatcher<SecurityEvent> ofType = event -> event != null && event.type() == type;
    stubber.when(events).record(argThat(ofType));
    stubber.when(events).recordInTransaction(argThat(ofType));
  }

  /**
   * Reads the status of the only export without joining a transaction of the calling thread.
   *
   * @return the committed status
   */
  private String statusOutsideTransaction() {
    Document export =
        mongo.getMongoDatabaseFactory().getMongoDatabase().getCollection("exports").find().first();
    assertThat(export).isNotNull();
    return export.getString("status");
  }
}
