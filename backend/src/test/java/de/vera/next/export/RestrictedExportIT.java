package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateTestData;
import java.util.Date;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/**
 * Restricted mandates stay in the export while the trusted person no longer sees them (005 tasks.md
 * T054; FR-016; 004 FR-010).
 */
class RestrictedExportIT extends ExportWebTest {

  /**
   * A restricted mandate is exported with its mandatory data and the mark.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("eingeschränktes Mandat im Export, für die Vertrauensperson unsichtbar")
  void restrictedInExport() throws Exception {
    TrustedPerson person = exporter();
    String id = createClosedMandate(person);
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append(
                "termination",
                new Document("kind", "ORDINARY")
                    .append("endsOn", "2021-12-31")
                    .append("receivedOn", "2021-03-01"))
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));

    assertThat(get(person, "/api/mandates/" + id).getResponse().getStatus()).isEqualTo(404);
    assertThat(
            JsonPath.<Integer>read(
                body(get(person, "/api/mandates?status=ARCHIVED")), "$.totalItems"))
        .isZero();

    Finished finished = export(person, TAX_AUDIT_ALL);
    Map<String, String> entries =
        open(
            download(person, finished.id()).getResponse().getContentAsByteArray(),
            finished.password());
    JsonNode mandate = JSON.readTree(entries.get("export.json")).path("mandate").get(0);

    assertThat(mandate.path("eingeschraenkt").asBoolean()).isTrue();
    assertThat(mandate.path("status").asString()).isEqualTo("ARCHIVIERT");
    assertThat(mandate.path("versicherungsnehmer").path("nachname").asString())
        .isEqualTo(MandateTestData.NAME);
    assertThat(mandate.path("bankverbindung").path("iban").asString())
        .isEqualTo(MandateTestData.IBAN);
    assertThat(mandate.path("beendigung").path("endetAm").asString()).isEqualTo("2021-12-31");
  }
}
