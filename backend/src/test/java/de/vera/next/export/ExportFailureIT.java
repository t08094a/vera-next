package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

/**
 * A failure during the creation (005 tasks.md T032; Randfall „Abbruch“; plan T-E13): status {@code
 * FAILED}, {@code EXPORT_FAILED} without content, no file left behind.
 */
class ExportFailureIT extends ExportWebTest {

  @Value("${vera.export.directory}")
  private Path directory;

  /**
   * A mandate that cannot be decrypted ends the export as failed.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Entschlüsselung scheitert: FAILED, EXPORT_FAILED, keine Teildatei")
  void decryptionFails() throws Exception {
    TrustedPerson person = exporter();
    createMandate(person);
    String broken = createMandate(person);
    storeDirectly(broken, new Document("content", new Binary(new byte[] {1, 2, 3, 4, 5, 6, 7, 8})));

    Finished finished = export(person, TAX_AUDIT_ALL);

    assertThat(finished.state().path("status").asString()).isEqualTo("FAILED");
    assertThat(finished.state().has("sha256")).isFalse();
    assertThat(download(person, finished.id()).getResponse().getStatus()).isEqualTo(404);
    Document event =
        mongo.getCollection("security_events").find(new Document("type", "EXPORT_FAILED")).first();
    assertThat(event).isNotNull();
    assertThat(event.getList("subjectIds", String.class)).containsExactly(finished.id());
    assertThat(event.get("details", Document.class).getString("reason"))
        .isEqualTo("GENERATION_FAILED");
    Document stored = mongo.getCollection("exports").find(new Document("status", "FAILED")).first();
    assertThat(stored).isNotNull();
    assertThat(stored.getString("failure")).doesNotContain(" ");
    try (var files = Files.list(directory)) {
      assertThat(files.filter(file -> file.getFileName().toString().startsWith(finished.id())))
          .isEmpty();
    }
  }
}
