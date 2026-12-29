package de.vera.next.annex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Maintenance of the texts of the annexes by administrators (041 US1; plan T-A2, T-A3, T-A11,
 * T-A12).
 */
@ExtendWith(OutputCaptureExtension.class)
class AnnexTextsIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ANNEXES = "/api/admin/annexes";

  private static final String NOTICE = ANNEXES + "/PRIVACY_NOTICE";

  @MockitoSpyBean private SecurityEventLog eventsSpy;

  private Administrator admin;

  /** Every test starts with a logged in administrator and without texts. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** VERA bringt keine Texte mit, nennt aber alle fünf Anlagen (FR-010). */
  @Test
  @DisplayName("ohne Text: alle fünf Anlagen, keine Fassung")
  void empty() throws Exception {
    JsonNode annexes = json(send(get(ANNEXES))).path("annexes");

    assertThat(annexes).hasSize(5);
    assertThat(annexes.findValuesAsString("kind"))
        .containsExactly(
            "PRODUCT_INFORMATION",
            "CONSULTATION_RECORD",
            "RECEIPT",
            "PRIVACY_NOTICE",
            "SEPA_MANDATE");
    for (JsonNode annex : annexes) {
      assertThat(annex.has("current")).isTrue();
      assertThat(annex.path("current").isNull()).isTrue();
      assertThat(annex.path("versions")).isEmpty();
    }
  }

  /** Jede Veröffentlichung ist eine neue Fassung, die alten bleiben lesbar (US1.1, US1.2). */
  @Test
  @DisplayName("neue Fassung gilt sofort, frühere bleibt lesbar; ohne Unterschied keine neue")
  void publish() throws Exception {
    admin.reauthenticate();

    JsonNode first = json(publish(0, "  # Zweck\n\nErste <b>Fassung</b>\n"));
    assertThat(first.path("kind").asString()).isEqualTo("PRIVACY_NOTICE");
    assertThat(first.path("current").path("number").asInt()).isEqualTo(1);
    assertThat(first.path("current").path("text").asString())
        .isEqualTo("# Zweck\n\nErste <b>Fassung</b>");
    JsonNode second = json(publish(1, "Zweite Fassung"));
    assertThat(second.path("versions").findValuesAsString("number")).containsExactly("2", "1");
    assertThat(json(publish(2, "Zweite Fassung\n")).path("versions")).hasSize(2);

    JsonNode old = json(send(get(NOTICE + "/versions/1")));
    assertThat(old).isEqualTo(first.path("current"));
    JsonNode annexes = json(send(get(ANNEXES))).path("annexes");
    assertThat(annexes.get(3)).isEqualTo(second);
    assertThat(annexes.get(2).path("versions")).isEmpty();
    assertThat(send(get(NOTICE + "/versions/3")).getResponse().getStatus()).isEqualTo(404);
  }

  /** Ohne erneute Anmeldung, veraltet oder ungültig: nichts wird gespeichert (FR-012, FR-013). */
  @Test
  @DisplayName("ohne erneute Anmeldung 403, veraltet 409, ungültig 422 oder 400")
  void refusals() throws Exception {
    MvcResult refused = publish(0, "Text");
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(
            mongo
                .getCollection("security_events")
                .countDocuments(new Document("type", "ACCESS_DENIED")))
        .isEqualTo(1);

    admin.reauthenticate();
    MvcResult stale = publish(1, "Text");
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");
    MvcResult invalid = publish(0, "Tab\tulator");
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(string(invalid)).contains("INVALID_CHARACTERS").doesNotContain("ulator");
    ObjectNode unknownField = JSON.createObjectNode().put("version", 0).put("text", "x");
    unknownField.put("publishedAt", "2020-01-01T00:00:00Z");
    assertThat(post(NOTICE + "/versions", unknownField).getResponse().getStatus()).isEqualTo(400);
    ObjectNode valid = JSON.createObjectNode().put("version", 0).put("text", "x");
    assertThat(post(ANNEXES + "/PAYMENT_METHOD/versions", valid).getResponse().getStatus())
        .isEqualTo(400);
    for (String number : List.of("0", "100001", "x")) {
      assertThat(send(get(NOTICE + "/versions/" + number)).getResponse().getStatus())
          .as(number)
          .isEqualTo(400);
    }
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /** Von zwei gleichzeitigen Veröffentlichungen gewinnt genau eine (T-A12). */
  @Test
  @DisplayName("gleichzeitig: eine Fassung, der andere erhält STALE_VERSION")
  void concurrent() throws Exception {
    admin.reauthenticate();
    Administrator other = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    other.reauthenticate();
    Callable<Integer> mine = () -> publish(admin, 0, "Text A").getResponse().getStatus();
    Callable<Integer> theirs = () -> publish(other, 0, "Text B").getResponse().getStatus();

    try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
      List<Future<Integer>> results = threads.invokeAll(List.of(mine, theirs));
      assertThat(List.of(results.get(0).get(), results.get(1).get()))
          .containsExactlyInAnyOrder(200, 409);
    }
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isEqualTo(1);
  }

  /**
   * Das Ereignis nennt Person und Fassung, die Fassung keine Person; Texte stehen nirgends sonst
   * (FR-031, FR-032).
   *
   * @param output die Ausgabe der Anwendung
   */
  @Test
  @DisplayName("Ereignis mit Person und Fassung ohne Text; Fassung ohne Person; Log ohne Text")
  void event(CapturedOutput output) throws Exception {
    admin.reauthenticate();
    publish(0, "Markertext");
    sample("PRIVACY_NOTICE", "Markertext");

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ANNEX_TEXT_PUBLISHED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("userId")).isNotNull();
    assertThat(event.getList("subjectIds", String.class)).containsExactly("PRIVACY_NOTICE:1");
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("PRIVACY_NOTICE");
    assertThat(event.toJson()).doesNotContain("Marker");
    Document stored = mongo.getCollection("annex_texts").find().first();
    assertThat(stored).containsOnlyKeys("_id", "kind", "number", "text", "publishedAt");
    assertThat(output.getAll()).doesNotContain("Marker");
  }

  /** Ohne Sicherheitsereignis entsteht keine Fassung (FR-031). */
  @Test
  @DisplayName("scheitert das Sicherheitsereignis, entsteht keine Fassung")
  void allOrNothing() throws Exception {
    admin.reauthenticate();
    doThrow(new IllegalStateException("event store down"))
        .when(eventsSpy)
        .recordInTransaction(any());

    assertThat(publish(0, "Text").getResponse().getStatus()).isGreaterThanOrEqualTo(500);

    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /** Der längste Text passt auch mit Zeichen aus drei Byte in eine Anfrage (research R12). */
  @Test
  @DisplayName("der längste erlaubte Text passt in eine Anfrage")
  void largest() throws Exception {
    admin.reauthenticate();

    assertThat(publish(0, "€".repeat(20_000)).getResponse().getStatus()).isEqualTo(200);
  }

  /** Das Probedokument zeigt den Text mit erfundenen Angaben und speichert nichts (FR-014). */
  @Test
  @DisplayName("Probedokument jeder Anlage aus Text mit erfundenen Angaben, ohne erneute Anmeldung")
  void samples() throws Exception {
    for (AnnexKind kind :
        List.of(
            AnnexKind.CONSULTATION_RECORD,
            AnnexKind.RECEIPT,
            AnnexKind.PRIVACY_NOTICE,
            AnnexKind.SEPA_MANDATE)) {
      MvcResult result = sample(kind.name(), "Mein Text");

      assertThat(result.getResponse().getStatus()).as(kind.name()).isEqualTo(200);
      assertThat(result.getResponse().getContentType()).isEqualTo("application/pdf");
      assertThat(result.getResponse().getHeader("Content-Disposition"))
          .isEqualTo("attachment; filename=\"Probedokument-" + kind.fileName() + ".pdf\"");
      assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
      try (PDDocument pdf = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
        assertThat(new PDFTextStripper().getText(pdf))
            .contains(kind.title(), "Mein Text", "Probedokument");
      }
    }
    assertThat(sample("RECEIPT", " ").getResponse().getStatus()).isEqualTo(422);
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /**
   * Requests a sample.
   *
   * @param kind the annex
   * @param text the text
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult sample(String kind, String text) throws Exception {
    return post(ANNEXES + "/" + kind + "/sample", JSON.createObjectNode().put("text", text));
  }

  /**
   * Publishes the privacy notice.
   *
   * @param version the version read before
   * @param text the text
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult publish(long version, String text) throws Exception {
    return publish(admin, version, text);
  }

  /**
   * Publishes the privacy notice as a given administrator.
   *
   * @param who the administrator
   * @param version the version read before
   * @param text the text
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult publish(Administrator who, long version, String text) throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", version).put("text", text);
    return who.browser()
        .sendJson(MockMvcRequestBuilders.post(NOTICE + "/versions"), JSON.writeValueAsString(body));
  }

  /**
   * Sends a body as administrator.
   *
   * @param path the path
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult post(String path, ObjectNode body) throws Exception {
    return admin
        .browser()
        .sendJson(MockMvcRequestBuilders.post(path), JSON.writeValueAsString(body));
  }

  /**
   * Sends a request as administrator.
   *
   * @param request the request
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult send(MockHttpServletRequestBuilder request) throws Exception {
    return admin.browser().send(request);
  }

  /**
   * The body as text.
   *
   * @param result the result
   * @return the text
   * @throws Exception if it cannot be read
   */
  private static String string(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }

  /**
   * The body as JSON.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(string(result));
  }
}
