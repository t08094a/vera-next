package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.LetterTestFiles;
import de.vera.next.support.MongoTestSupport;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MvcResult;

/** The key maintenance re-encrypts signed documents (044 tasks.md T021, T031; spec FR-031). */
class SignedDocumentKeyMaintenanceIT extends MandateIntegrationSupport {

  @Autowired private MandateKeyMaintenance maintenance;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /**
   * A stored ciphertext of the only document.
   *
   * @param field {@code content} or {@code label}
   * @return the bytes
   */
  private byte[] ciphertext(String field) {
    Document found = mongo.getCollection("signed_documents").find().first();
    assertThat(found).isNotNull();
    return found.get(field, Binary.class).getData();
  }

  /** Content and label get the new key of the mandate and stay readable. */
  @Test
  @DisplayName("Dokument nach dem Schlüsselwechsel neu verschlüsselt und lesbar")
  void reencrypts() throws Exception {
    TrustedPerson person = loggedIn();
    String path = "/api/mandates/" + createMandate(person) + "/documents";
    byte[] pdf = LetterTestFiles.pdf(1, "Dokument");
    MvcResult stored =
        person
            .browser()
            .send(
                SignedDocumentRequests.store(
                    path, "{\"kind\":\"OTHER\",\"label\":\"Vollmacht\"}", pdf));
    assertThat(stored.getResponse().getStatus()).isEqualTo(201);
    byte[] content = ciphertext("content");
    byte[] label = ciphertext("label");

    assertThat(maintenance.reencryptAll().skipped()).isZero();

    assertThat(ciphertext("content")).isNotEqualTo(content);
    assertThat(ciphertext("label")).isNotEqualTo(label);
    TrustedPerson again = logInAgain(person);
    String id = JsonPath.read(body(stored), "$.id");
    assertThat(get(again, path + "/" + id).getResponse().getContentAsByteArray()).isEqualTo(pdf);
    assertThat(JsonPath.<String>read(body(get(again, path)), "$.documents[0].label"))
        .isEqualTo("Vollmacht");
  }

  /** T-U7: a document stored during the key change never keeps the old key. */
  @Test
  @DisplayName("Ablegen und Schlüsselwechsel gleichzeitig: jedes Dokument bleibt lesbar")
  void concurrentKeyChange() throws Exception {
    TrustedPerson person = loggedIn();
    String path = "/api/mandates/" + createMandate(person) + "/documents";
    byte[] pdf = LetterTestFiles.pdf(1, "Dokument");
    for (int round = 0; round < 5; round++) {
      CountDownLatch start = new CountDownLatch(1);
      String id;
      try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
        Future<MvcResult> storing =
            threads.submit(() -> {
              start.await();
              return person
                  .browser()
                  .send(SignedDocumentRequests.store(path, "{\"kind\":\"RECEIPT\"}", pdf));
            });
        // A mandate changed during the run is skipped and keeps its key.
        Future<?> changing =
            threads.submit(() -> {
              start.await();
              return maintenance.reencryptAll();
            });
        start.countDown();
        assertThat(storing.get().getResponse().getStatus()).isEqualTo(201);
        id = JsonPath.read(body(storing.get()), "$.id");
        changing.get();
      }
      assertThat(get(person, path + "/" + id).getResponse().getContentAsByteArray()).isEqualTo(pdf);
    }
  }
}
