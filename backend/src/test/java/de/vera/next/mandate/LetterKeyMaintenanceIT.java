package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.mandate.internal.LetterTestFiles;
import de.vera.next.support.MongoTestSupport;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The key maintenance re-encrypts letters with the mandate (030 tasks.md T024; spec FR-021). */
class LetterKeyMaintenanceIT extends MandateIntegrationSupport {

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
   * The stored ciphertext of the only letter.
   *
   * @return the bytes
   */
  private byte[] ciphertext() {
    Document letter = mongo.getCollection("mandate_letters").find().first();
    assertThat(letter).isNotNull();
    return letter.get("content", Binary.class).getData();
  }

  /** A letter gets the new key of its mandate and stays readable. */
  @Test
  @DisplayName("Schreiben nach dem Schlüsselwechsel neu verschlüsselt und lesbar")
  void reencrypts() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    postJson(
        person,
        "/api/mandates/" + id + "/termination",
        "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-10\"}");
    byte[] pdf = LetterTestFiles.pdf(1, "Schreiben");
    String path = "/api/mandates/" + id + "/terminations/1/letters/termination";
    person
        .browser()
        .send(put(path).param("version", "1").contentType(MediaType.APPLICATION_PDF).content(pdf));
    byte[] before = ciphertext();

    MandateKeyMaintenance.Report report = maintenance.reencryptAll();

    assertThat(report.skipped()).isZero();
    assertThat(ciphertext()).isNotEqualTo(before);
    TrustedPerson again = logInAgain(person);
    assertThat(get(again, path).getResponse().getContentAsByteArray()).isEqualTo(pdf);
  }
}
