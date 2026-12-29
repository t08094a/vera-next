package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/**
 * The full export for a change of system with the switch of the operator on (005 tasks.md T058,
 * T059; FR-021 to FR-025; data-model.md: Validierungsregeln, kind = FULL).
 */
@TestPropertySource(properties = "vera.export.full-enabled=true")
class FullExportIT extends ExportWebTest {

  /** Body of a full export with confirmed purpose. */
  private static final String FULL =
      "{\"kind\":\"FULL\",\"scope\":{\"type\":\"ALL\"},\"purposeConfirmed\":true}";

  /**
   * The options report the switch; the purpose must be confirmed; only scope {@code ALL}.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Schalter gemeldet, Zweck Pflicht, Umfang nur ALL")
  void rules() throws Exception {
    TrustedPerson person = exporter();
    renew(person);

    assertThat(
            JsonPath.<Boolean>read(
                body(person.browser().send(MockMvcRequestBuilders.get("/api/exports/options"))),
                "$.fullExportEnabled"))
        .isTrue();
    for (String body :
        new String[] {
          "{\"kind\":\"FULL\",\"scope\":{\"type\":\"ALL\"}}",
          "{\"kind\":\"FULL\",\"scope\":{\"type\":\"ALL\"},\"purposeConfirmed\":false}"
        }) {
      MvcResult result = request(person, body);
      assertThat(result.getResponse().getStatus()).isEqualTo(422);
      assertThat(JsonPath.<String>read(body(result), "$.code")).isEqualTo("PURPOSE_NOT_CONFIRMED");
    }
    MvcResult period =
        request(
            person,
            "{\"kind\":\"FULL\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2021-01-01\",\"to\":\"2022-01-01\"},\"purposeConfirmed\":true}");
    assertThat(period.getResponse().getStatus()).isEqualTo(422);
    assertThat(count("exports", new Document())).isZero();
    assertThat(
            count(
                "security_events",
                new Document("type", "EXPORT_REJECTED")
                    .append("details.reason", "PURPOSE_NOT_CONFIRMED")))
        .isEqualTo(2);
  }

  /**
   * The full export has every stored field and the responsible person, no account data.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vollexport mit allen Angaben und Zuständigkeit, ohne Kontodaten")
  void content() throws Exception {
    TrustedPerson person = exporter();
    String id = createMandate(person);
    closeVersion(person, id, "2026-11-20");
    MvcResult corrected =
        postJson(
            person,
            "/api/mandates/" + id + "/handover/correction",
            "{\"version\":1,\"confirmed\":true,\"documentsHandedOverOn\":\"2026-11-21\","
                + "\"reason\":\"Tippfehler <b>\"}");
    assertThat(corrected.getResponse().getStatus()).isEqualTo(200);
    closedAt(id, "2020-01-01T09:00:00Z");
    MvcResult reviewed =
        postJson(
            person,
            "/api/mandates/" + id + "/review",
            "{\"version\":2,\"confirmed\":true,\"note\":\"besprochen <i>\"}");
    assertThat(reviewed.getResponse().getStatus()).isEqualTo(200);

    Finished finished = export(person, FULL);

    MvcResult file = download(person, finished.id());
    assertThat(file.getResponse().getHeader("Content-Disposition")).contains("-vollexport.zip");
    Map<String, String> entries =
        open(file.getResponse().getContentAsByteArray(), finished.password());
    assertThat(ExportContentIT.validate(entries.get("schema.json"), entries.get("export.json")))
        .isEmpty();
    JsonNode json = JSON.readTree(entries.get("export.json"));
    assertThat(json.path("art").asString()).isEqualTo("VOLLEXPORT");
    JsonNode mandate = json.path("mandate").get(0);
    assertThat(mandate.path("zustaendig").asString()).isEqualTo(person.username());
    assertThat(mandate.path("versicherungsnehmer").path("email").asString())
        .isEqualTo("erika@example.org");
    assertThat(mandate.path("bemerkungIntern").asString())
        .isEqualTo("interne Bemerkung\nzweite Zeile");
    assertThat(mandate.path("mitgliedSeit").asString()).isEqualTo("2010-05-01");
    assertThat(mandate.path("unterlagenAusgehaendigtAm").asString()).isEqualTo("2026-11-21");
    assertThat(mandate.path("summenUeberprueftAm").asString()).isEqualTo("2026-11-29");
    assertThat(entries.get("export.json"))
        .doesNotContain(person.id().value().toString())
        .doesNotContain("TRUSTED_PERSON")
        .doesNotContain("passkey");
    assertThat(json.path("verlauf").toString())
        .contains("versicherungsnehmer.email")
        // 039 FR-013: the correction with its reason, as text.
        .contains("AUSHAENDIGUNG_BERICHTIGT")
        .contains(
            "\"feld\":\"unterlagenAusgehaendigtBegruendung\",\"neuerWert\":\"Tippfehler <b>\"")
        // 040 FR-015: the review with its note, as text.
        .contains("SUMMEN_UEBERPRUEFT")
        .contains("\"feld\":\"summenUeberprueftVermerk\",\"neuerWert\":\"besprochen <i>\"");
    Document event =
        mongo.getCollection("security_events").find(new Document("type", "EXPORT_CREATED")).first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("FULL");
  }
}
