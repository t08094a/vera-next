package de.vera.next.annex;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.annex.internal.document.SampleSheets;
import de.vera.next.annex.internal.document.SheetField;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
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
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Maintenance of the product information sheet by administrators (043 US1, FR-012 to FR-015,
 * FR-021; plan T-S1, T-S2, T-S4, T-S6, T-S7).
 */
@ExtendWith(OutputCaptureExtension.class)
class ProductSheetIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String SHEET = "/api/admin/annexes/PRODUCT_INFORMATION";

  private static final String TITLE = "Informationsblatt zu Versicherungsprodukten";

  private Administrator admin;

  /** Every test starts with a logged in administrator and without texts. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Ein Blatt wird zur neuen Fassung, frühere bleiben lesbar (US1.3, Edge Cases). */
  @Test
  @DisplayName("Blatt gilt sofort, frühere Fassung bleibt lesbar; ohne Unterschied keine neue")
  void publish() throws Exception {
    admin.reauthenticate();
    Map<SheetField, String> fields = SampleSheets.fields();

    JsonNode first = json(publish(0, fields));

    JsonNode current = first.path("current");
    assertThat(current.path("number").asInt()).isEqualTo(1);
    assertThat(current.has("text")).isFalse();
    assertThat(current.path("sheet"))
        .isEqualTo(JSON.valueToTree(SampleSheets.json(SampleSheets.fields())));
    assertThat(json(publish(1, fields)).path("versions")).hasSize(1);
    fields.put(SheetField.TERM, "Zwei Jahre.");
    JsonNode second = json(publish(1, fields));
    assertThat(second.path("versions").findValuesAsString("number")).containsExactly("2", "1");
    assertThat(second.path("current").path("sheet").path("term").asString())
        .isEqualTo("Zwei Jahre.");
    assertThat(json(admin.browser().send(get(SHEET + "/versions/1")))).isEqualTo(current);
    Document stored = mongo.getCollection("annex_texts").find(new Document("number", 2)).first();
    assertThat(stored).containsOnlyKeys("_id", "kind", "number", "sheet", "publishedAt");
  }

  /** Eine Textfassung aus 041 bleibt lesbar; auf sie folgt ein Blatt (US1.6, FR-013). */
  @Test
  @DisplayName("vorhandene Textfassung bleibt unverändert, das Blatt wird Fassung 2")
  void afterText() throws Exception {
    Document text =
        new Document("_id", "PRODUCT_INFORMATION:1")
            .append("kind", "PRODUCT_INFORMATION")
            .append("number", 1)
            .append("text", "Bisheriger Text")
            .append("publishedAt", Date.from(Instant.parse("2026-12-28T10:00:00Z")));
    mongo.getCollection("annex_texts").insertOne(text);
    JsonNode old = json(admin.browser().send(get(SHEET + "/versions/1")));
    assertThat(old.path("text").asString()).isEqualTo("Bisheriger Text");
    assertThat(old.has("sheet")).isFalse();

    admin.reauthenticate();
    JsonNode state = json(publish(1, SampleSheets.fields()));

    assertThat(state.path("current").path("number").asInt()).isEqualTo(2);
    assertThat(mongo.getCollection("annex_texts").find(new Document("number", 1)).first())
        .isEqualTo(text);
  }

  /** Text statt Blatt, Blatt bei anderer Anlage, fehlende und unbekannte Felder (T-S6). */
  @Test
  @DisplayName("Text statt Blatt, Blatt bei anderer Anlage und Feldfehler 422, Unbekanntes 400")
  void invalid() throws Exception {
    admin.reauthenticate();

    MvcResult text = send(SHEET + "/versions", Map.of("version", 0, "text", "Text"));
    assertThat(text.getResponse().getStatus()).isEqualTo(422);
    assertThat(string(text)).contains("NOT_ALLOWED", "REQUIRED").doesNotContain("Text\"");
    Map<String, Object> sheet = SampleSheets.json(SampleSheets.fields());
    MvcResult other =
        send(
            "/api/admin/annexes/RECEIPT/versions",
            Map.of("version", 0, "text", "x", "sheet", sheet));
    assertThat(other.getResponse().getStatus()).isEqualTo(422);
    assertThat(string(other)).contains("NOT_ALLOWED");

    sheet.remove("term");
    sheet.put("insured", "Markertext ohne Punkt");
    MvcResult fields = send(SHEET + "/versions", Map.of("version", 0, "sheet", sheet));
    assertThat(fields.getResponse().getStatus()).isEqualTo(422);
    assertThat(string(fields))
        .contains("sheet.insured", "ITEM_REQUIRED", "sheet.term")
        .doesNotContain("Marker");

    sheet.put("term", Map.of("nested", "x"));
    assertThat(send(SHEET + "/sample", Map.of("sheet", sheet)).getResponse().getStatus())
        .isEqualTo(400);
    sheet.put("term", "x");
    sheet.put("title", "Eigener Titel");
    assertThat(send(SHEET + "/sample", Map.of("sheet", sheet)).getResponse().getStatus())
        .isEqualTo(400);
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /** Vier Seiten erscheinen als Probedokument, werden aber nicht veröffentlicht (US1.5). */
  @Test
  @DisplayName("mehr als drei Seiten: Probedokument ja, veröffentlichen nein; erst Anmeldung")
  void tooManyPages() throws Exception {
    Map<SheetField, String> fields = SampleSheets.fields();
    for (SheetField field :
        new SheetField[] {SheetField.TYPE, SheetField.PAYMENT, SheetField.CANCELLATION}) {
      fields.put(field, "Zeile\n".repeat(80) + "x");
    }
    MvcResult sample = sample(fields);
    assertThat(sample.getResponse().getStatus()).isEqualTo(200);
    try (PDDocument pdf = Loader.loadPDF(sample.getResponse().getContentAsByteArray())) {
      assertThat(pdf.getNumberOfPages()).isGreaterThan(3);
    }

    // Without renewed login the reason stays unknown, the sheet is not even laid out (T-S4).
    MvcResult refused = publish(0, fields);
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(string(refused)).contains("REAUTHENTICATION_REQUIRED");
    admin.reauthenticate();
    MvcResult tooLong = publish(0, fields);
    assertThat(tooLong.getResponse().getStatus()).isEqualTo(422);
    assertThat(string(tooLong)).contains("\"sheet\"", "TOO_MANY_PAGES");
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /** Das größte Blatt passt auch mit Zeichen aus drei Byte in eine Anfrage (T-S4). */
  @Test
  @DisplayName("das größte erlaubte Blatt passt in eine Anfrage")
  void largest() throws Exception {
    Map<SheetField, String> fields = new HashMap<>();
    for (SheetField field : SheetField.values()) {
      fields.put(field, "- €");
    }
    for (SheetField field :
        new SheetField[] {
          SheetField.TYPE, SheetField.INSURED, SheetField.NOT_INSURED, SheetField.AREA
        }) {
      fields.put(field, "- " + "€".repeat(4_990));
    }
    assertThat(sample(fields).getResponse().getStatus()).isEqualTo(200);
  }

  /** Das Probedokument zeigt das Blatt mit heutiger Zulassungsnummer und speichert nichts. */
  @Test
  @DisplayName("Probedokument im EU-Layout, Zulassungsnummer sobald gespeichert")
  void sampleWithLicence() throws Exception {
    MvcResult without = sample(SampleSheets.fields());
    assertThat(without.getResponse().getHeader("Content-Disposition"))
        .isEqualTo("attachment; filename=\"Probedokument-Produktinformationsblatt.pdf\"");
    assertThat(without.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(pdfText(without))
        .contains(TITLE, "Was ist versichert?", "Musterversicherung", "Probedokument")
        .doesNotContain("Zulassungsnummer", "Mandatsnummer", "Erika Beispiel");

    admin.reauthenticate();
    MvcResult saved =
        admin
            .browser()
            .sendJson(
                put("/api/admin/organisation/licence"), "{\"number\":\"AB 12-3\",\"version\":0}");
    assertThat(saved.getResponse().getStatus()).isEqualTo(200);

    assertThat(pdfText(sample(SampleSheets.fields()))).contains("Zulassungsnummer: AB 12-3");
    assertThat(mongo.getCollection("annex_texts").countDocuments()).isZero();
  }

  /**
   * Das Ereignis nennt Person und Fassung, aber keinen Text; auch das Log nicht (FR-014, T-S7).
   *
   * @param output die Ausgabe der Anwendung
   */
  @Test
  @DisplayName("Ereignis mit Person und Fassung, kein Text in Ereignis und Log")
  void event(CapturedOutput output) throws Exception {
    admin.reauthenticate();
    Map<SheetField, String> fields = SampleSheets.fields();
    fields.put(SheetField.TERM, "Markertext");
    assertThat(publish(0, fields).getResponse().getStatus()).isEqualTo(200);
    sample(fields);

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ANNEX_TEXT_PUBLISHED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("userId")).isNotNull();
    assertThat(event.getList("subjectIds", String.class)).containsExactly("PRODUCT_INFORMATION:1");
    assertThat(event.toJson()).doesNotContain("Marker", "Muster");
    assertThat(output.getAll()).doesNotContain("Marker");
  }

  /**
   * Requests a sample.
   *
   * @param fields the fields of the sheet
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult sample(Map<SheetField, String> fields) throws Exception {
    return send(SHEET + "/sample", Map.of("sheet", SampleSheets.json(fields)));
  }

  /**
   * Publishes a sheet.
   *
   * @param version the version read before
   * @param fields the fields of the sheet
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult publish(long version, Map<SheetField, String> fields) throws Exception {
    return send(
        SHEET + "/versions", Map.of("version", version, "sheet", SampleSheets.json(fields)));
  }

  /**
   * Sends a body as administrator.
   *
   * @param path the path
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult send(String path, Map<String, Object> body) throws Exception {
    return admin.browser().sendJson(post(path), JSON.writeValueAsString(body));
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
    assertThat(result.getResponse().getStatus()).as(string(result)).isEqualTo(200);
    return JSON.readTree(string(result));
  }

  /**
   * The text of a PDF.
   *
   * @param result the result
   * @return the text of all pages
   * @throws Exception if it cannot be read
   */
  private static String pdfText(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    try (PDDocument pdf = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
      return new PDFTextStripper().getText(pdf);
    }
  }
}
