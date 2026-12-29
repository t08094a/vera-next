package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Foreign mandates through every mandate endpoint (tasks.md T105; SC-005; FR-010, FR-013, FR-015).
 *
 * <p>Person A tries every operation on a mandate of person B and on an invented ID. Every answer
 * equals the answer of a missing mandate except for the correlation ID, nothing changes, and every
 * attempt on a single mandate is recorded.
 */
class ForeignMandateAccessIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** An invented, well-formed ID. */
  private static final String INVENTED = "AAAAAAAAAAAAAAAAAAAAAA";

  /**
   * The requests on one mandate, with valid bodies.
   *
   * @param id the mandate
   * @return the requests by name
   */
  private static List<Named> requests(String id) {
    ObjectNode update = JSON.createObjectNode().put("version", 0);
    update.set("content", JSON.valueToTree(MandateTestData.valid()));
    String path = "/api/mandates/" + id;
    return List.of(
        new Named("öffnen", MockMvcRequestBuilders.get(path)),
        new Named("bearbeiten", json(put(path), JSON.writeValueAsString(update))),
        new Named(
            "Vorschau",
            json(
                post(path + "/termination/preview"),
                "{\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}")),
        new Named(
            "kündigen",
            json(
                post(path + "/termination"),
                "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}")),
        new Named(
            "Rücknahme",
            json(
                post(path + "/termination/revocation"),
                "{\"version\":0,\"receivedOn\":\"2026-04-02\"}")),
        new Named(
            "Kündigung irrtümlich",
            json(post(path + "/termination/error"), "{\"version\":0,\"confirmed\":true}")),
        new Named(
            "Rücknahme irrtümlich",
            json(
                post(path + "/termination/revocation/error"),
                "{\"version\":0,\"confirmed\":true,\"archivesImmediately\":false}")),
        new Named(
            "Ausgabe nach Profil",
            MockMvcRequestBuilders.get(path + "/versions/1/output")
                .param("kind", "PRINT")
                .param("profile", "single")),
        new Named(
            "Einzelne Anlage ohne hinterlegten Text",
            MockMvcRequestBuilders.get(path + "/versions/1/output/PRIVACY_NOTICE")),
        new Named(
            "SEPA-Lastschriftmandat ohne Gläubigerdaten",
            MockMvcRequestBuilders.get(path + "/versions/1/output/SEPA_MANDATE")),
        new Named(
            "Schreiben öffnen",
            MockMvcRequestBuilders.get(path + "/terminations/1/letters/termination")),
        new Named(
            "Schreiben ablegen",
            put(path + "/terminations/1/letters/termination")
                .param("version", "0")
                .contentType(MediaType.APPLICATION_PDF)
                .content(new byte[] {1, 2, 3})),
        new Named(
            "Schreiben entfernen",
            MockMvcRequestBuilders.delete(path + "/terminations/1/letters/termination")
                .param("version", "0")),
        new Named(
            "Unterschriebene Dokumente auflisten", MockMvcRequestBuilders.get(path + "/documents")),
        new Named(
            "Unterschriebenes Dokument ablegen",
            de.vera.next.mandate.SignedDocumentRequests.store(
                path + "/documents", "{\"kind\":\"RECEIPT\"}", new byte[] {1, 2, 3})),
        new Named(
            "Unterschriebenes Dokument öffnen",
            MockMvcRequestBuilders.get(path + "/documents/" + "A".repeat(22))),
        new Named(
            "Unterschriebenes Dokument entfernen",
            MockMvcRequestBuilders.delete(path + "/documents/" + "A".repeat(22))),
        new Named(
            "Einzugsermächtigung widerrufen",
            json(post(path + "/direct-debit/revocation"), "{\"version\":0,\"confirmed\":true}")),
        new Named(
            "Versicherungsnehmer wechseln",
            json(MockMvcRequestBuilders.put(path + "/policyholder-change"), "{\"version\":0}")),
        new Named(
            "Wechsel zurücknehmen",
            json(
                post(path + "/policyholder-change/withdrawal"),
                "{\"version\":0,\"confirmed\":true}")),
        new Named("Setzen auf 0 €: Tage", MockMvcRequestBuilders.get(path + "/zero-version")),
        new Named(
            "auf 0 € setzen",
            json(
                post(path + "/zero-version"),
                "{\"version\":0,\"confirmed\":true,\"validFrom\":\"2026-12-01\"}")),
        new Named(
            "Zeitraum der Berichtigung", MockMvcRequestBuilders.get(path + "/handover/correction")),
        new Named(
            "Aushändigung berichtigen",
            json(
                post(path + "/handover/correction"),
                "{\"version\":1,\"confirmed\":true,\"documentsHandedOverOn\":\"2026-11-21\","
                    + "\"reason\":\"Tippfehler\"}")),
        new Named("Überprüfung der Summen", MockMvcRequestBuilders.get(path + "/review")),
        new Named(
            "Überprüfung ohne Änderung",
            json(
                post(path + "/review"),
                "{\"version\":1,\"confirmed\":true,\"note\":\"besprochen\"}")),
        new Named("löschen", json(post(path + "/deletion"), "{\"version\":0,\"confirmed\":true}")),
        new Named(
            "Widerspruch",
            json(
                post(path + "/objection"),
                "{\"version\":0,\"confirmed\":true,\"receivedOn\":\"2026-11-25\"}")));
  }

  /**
   * Adds a JSON body.
   *
   * @param request the request
   * @param body the body
   * @return the request
   */
  private static MockHttpServletRequestBuilder json(
      MockHttpServletRequestBuilder request, String body) {
    return request.contentType(MediaType.APPLICATION_JSON).content(body);
  }

  /**
   * Status and body of an answer without the correlation ID.
   *
   * @param result the result
   * @return the comparable answer
   * @throws Exception if the body cannot be read
   */
  private static String comparable(MvcResult result) throws Exception {
    ObjectNode node = (ObjectNode) JSON.readTree(body(result));
    node.remove("correlationId");
    return result.getResponse().getStatus() + " " + node;
  }

  /** SC-005: no operation on a foreign mandate is distinguishable from a missing one. */
  @Test
  @DisplayName(
      "jede Mandatsoperation auf fremdem Mandat wie auf nicht vorhandenem; nichts geändert")
  void everyOperation() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createHandedOver(b, "2026-11-20");
    Document before = mongo.getCollection("mandates").find(new Document("_id", foreign)).first();
    long logBefore = count("change_log", new Document());

    List<String> differences = new ArrayList<>();
    List<Named> foreignRequests = requests(foreign);
    List<Named> inventedRequests = requests(INVENTED);
    for (int i = 0; i < foreignRequests.size(); i++) {
      String foreignAnswer = comparable(a.browser().send(foreignRequests.get(i).request()));
      String inventedAnswer = comparable(a.browser().send(inventedRequests.get(i).request()));
      if (!foreignAnswer.equals(inventedAnswer) || !foreignAnswer.startsWith("404 ")) {
        differences.add(
            foreignRequests.get(i).name() + ": " + foreignAnswer + " / " + inventedAnswer);
      }
    }

    assertThat(differences).isEmpty();
    assertThat(mongo.getCollection("mandates").find(new Document("_id", foreign)).first())
        .isEqualTo(before);
    assertThat(count("change_log", new Document())).isEqualTo(logBefore);
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_NOT_ACCESSIBLE").append("subjectIds", foreign)))
        .isEqualTo(foreignRequests.size());
  }

  /** The list never shows foreign mandates; manipulated input cannot take one over. */
  @Test
  @DisplayName("Liste ohne fremde Mandate; manipulierte Eingabe übernimmt kein fremdes Mandat")
  void listAndManipulatedInput() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);
    ObjectNode takeOver = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    takeOver.put("id", foreign);
    ObjectNode asOwner = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    ((ObjectNode) asOwner.get("content")).put("ownerId", b.id().toString());

    String lists = body(list(a)) + body(list(a, ARCHIVED));
    MvcResult first = postJson(a, "/api/mandates", MandateTestData.json(takeOver));
    MvcResult second = postJson(a, "/api/mandates", MandateTestData.json(asOwner));

    assertThat(lists).doesNotContain(foreign);
    assertThat(first.getResponse().getStatus()).isEqualTo(400);
    assertThat(second.getResponse().getStatus()).isEqualTo(400);
    assertThat(count("mandates", new Document("ownerId", a.id().value()))).isZero();
    assertThat(JsonPath.<String>read(body(get(b, "/api/mandates/" + foreign)), "$.id"))
        .isEqualTo(foreign);
  }

  /**
   * A named request.
   *
   * @param name the operation
   * @param request the request
   */
  private record Named(
      String name,
      org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder<?>
          request) {}
}
