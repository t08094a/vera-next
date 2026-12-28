package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import de.vera.next.mandate.internal.document.InsuranceDocument;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/** Closing is refused when the PDF cannot be created (spec 021 FR-002; tasks.md T014). */
class VersionDocumentFailureIT extends MandateIntegrationTest {

  @MockitoSpyBean private InsuranceDocument builder;

  /** Nothing is stored and the version stays open. */
  @Test
  @DisplayName("Erzeugung scheitert: 409 DOCUMENT_FAILED, nichts gespeichert, Version offen")
  void refused() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    doThrow(new IllegalStateException("broken")).when(builder).create(any());

    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"documentsHandedOverOn\":\""
                + berlinToday()
                + "\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(result)).contains("DOCUMENT_FAILED");
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
    assertThat(count("mandate_version_documents", new Document("mandateId", id))).isZero();
    assertThat(body(get(person, "/api/mandates/" + id))).contains("openVersion");
  }
}
