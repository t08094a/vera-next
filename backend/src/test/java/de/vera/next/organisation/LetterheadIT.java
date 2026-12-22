package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Letterhead and fixed texts of the insurance certificate (021 FR-011, FR-018; tasks.md T007;
 * data-model.md: Letterhead.website, Letterhead.managerName, Letterhead.officeAddress,
 * Letterhead.officePhone, Letterhead.chairman, Letterhead.board, Letterhead.bankAccountHolder,
 * Letterhead.bankIban, Letterhead.bankName, Letterhead.mutualityText, Letterhead.taxNoticeText,
 * Letterhead.receiptText).
 */
class LetterheadIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/letterhead";

  @Autowired private Letterhead letterhead;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the defaults, as after installing 021. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    MongoTestSupport.removeLetterhead();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Without change the defaults apply: empty letterhead, the three texts of Jochen. */
  @Test
  @DisplayName("Voreinstellung: leerer Briefkopf, Texte nach FR-018, Version 0")
  void defaults() throws Exception {
    JsonNode read = json(admin.browser().send(get(ADMIN)));

    assertThat(read.path("version").asLong()).isZero();
    assertThat(read.path("mutualityText").asString())
        .isEqualTo(LetterheadValues.DEFAULT_MUTUALITY_TEXT)
        .contains("inkl. Sicherheitsvorschriften");
    assertThat(read.path("receiptText").asString()).contains("Versicherungsvereins Buchheim");
    assertThat(letterhead.current().incomplete()).isTrue();
  }

  /** A change with renewed login stores, logs the parts without values and raises the version. */
  @Test
  @DisplayName("Änderung: erneute Anmeldung, Version, Verlauf LETTERHEAD ohne Werte, Ereignis")
  void change() throws Exception {
    MvcResult withoutLogin = change(complete(0));
    assertThat(withoutLogin.getResponse().getStatus()).isEqualTo(403);

    admin.reauthenticate();
    MvcResult changed = change(complete(0));

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("version").asLong()).isEqualTo(1);
    assertThat(json(changed).path("bankIban").asString()).isEqualTo("DE89370400440532013000");
    assertThat(letterhead.current().chairman()).isEqualTo("Max Vorsitz");
    assertThat(letterhead.current().incomplete()).isFalse();
    Document history = mongo.getCollection("organisation_history").find().first();
    assertThat(history.getList("changes", Document.class))
        .extracting(change -> change.getString("field"))
        .containsExactly("LETTERHEAD");
    assertThat(history.toJson()).doesNotContain("Max Vorsitz");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.toJson()).doesNotContain("Max Vorsitz");

    assertThat(change(complete(0)).getResponse().getStatus()).isEqualTo(409);
    MvcResult texts = change(complete(1).put("taxNoticeText", "Neuer Hinweis"));
    assertThat(texts.getResponse().getStatus()).isEqualTo(200);
    assertThat(
            mongo
                .getCollection("organisation_history")
                .countDocuments(new Document("changes.field", "DOCUMENT_TEXTS")))
        .isEqualTo(1);
  }

  /** Each field is checked; nothing is corrected silently. */
  @Test
  @DisplayName("Feldfehler: Texte Pflicht, Längen, Steuerzeichen, IBAN wie 007")
  void fieldErrors() throws Exception {
    admin.reauthenticate();
    MvcResult invalid =
        change(
            complete(0)
                .put("mutualityText", " ")
                .put("chairman", "x".repeat(201))
                .put("officePhone", "089\n1234")
                .put("bankIban", "DE00370400440532013000"));

    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    String body = invalid.getResponse().getContentAsString();
    assertThat(body)
        .contains("mutualityText")
        .contains("REQUIRED")
        .contains("chairman")
        .contains("TOO_LONG")
        .contains("officePhone")
        .contains("INVALID_CHARACTERS")
        .contains("bankIban")
        .contains("INVALID_IBAN");
    assertThat(
            mongo.getCollection("organisation").countDocuments(new Document("_id", "letterhead")))
        .isZero();
  }

  /**
   * A letterhead whose head does not fit on the certificate is refused before it is stored (021
   * FR-020); nothing is shortened.
   */
  @Test
  @DisplayName("Kopf passt nicht: 422 TOO_LONG_FOR_DOCUMENT, nichts gespeichert")
  void tooLongForDocument() throws Exception {
    admin.reauthenticate();
    String board =
        String.join("\n", java.util.Collections.nCopies(15, "Vorstandsmitglied Mustermann"));

    MvcResult refused = change(complete(0).put("board", board));

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat(refused.getResponse().getContentAsString())
        .contains("documentHeader")
        .contains("TOO_LONG_FOR_DOCUMENT");
    assertThat(
            mongo.getCollection("organisation").countDocuments(new Document("_id", "letterhead")))
        .isZero();
  }

  /** The sample certificate shows the entered letterhead with invented data and stores nothing. */
  @Test
  @DisplayName("Probedokument: PDF mit eingegebenem Briefkopf, nichts gespeichert")
  void sampleDocument() throws Exception {
    MvcResult sample =
        admin
            .browser()
            .sendJson(
                post(ADMIN + "/sample"),
                JSON.writeValueAsString(complete(0).put("chairman", "Probe Vorsitz")));

    assertThat(sample.getResponse().getStatus()).isEqualTo(200);
    assertThat(sample.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(sample.getResponse().getHeader("Cache-Control")).contains("no-store");
    byte[] pdf = sample.getResponse().getContentAsByteArray();
    try (org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
      String text = new org.apache.pdfbox.text.PDFTextStripper().getText(document);
      assertThat(text).contains("Probe Vorsitz").contains("Probedokument");
    }
    assertThat(
            mongo.getCollection("organisation").countDocuments(new Document("_id", "letterhead")))
        .isZero();
  }

  /** Trusted persons can neither read nor change the administration path. */
  @Test
  @DisplayName("nur Administratoren")
  void onlyAdministrators() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser trusted = new LoginBrowser(mvc);
    assertThat(trusted.login(username, de.vera.next.support.IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(200);
    assertThat(trusted.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(complete(0)))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            trusted
                .sendJson(post(ADMIN + "/sample"), JSON.writeValueAsString(complete(0)))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
  }

  /**
   * Changes the letterhead as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * A complete letterhead with the default texts.
   *
   * @param version the version
   * @return the body
   */
  private static ObjectNode complete(long version) {
    return JSON.createObjectNode()
        .put("version", version)
        .put("website", "www.beispielverein.de")
        .put("managerName", "Erika Geschäft")
        .put("officeAddress", "Hauptstraße 1\n91999 Musterdorf")
        .put("officePhone", "09999 1234")
        .put("chairman", "Max Vorsitz")
        .put("board", "Anna Zweit\nBernd Kasse")
        .put("bankAccountHolder", "Beispielverein")
        .put("bankIban", "DE89 3704 0044 0532 0130 00")
        .put("bankName", "Beispielbank")
        .put("mutualityText", LetterheadValues.DEFAULT_MUTUALITY_TEXT)
        .put("taxNoticeText", LetterheadValues.DEFAULT_TAX_NOTICE_TEXT)
        .put("receiptText", LetterheadValues.DEFAULT_RECEIPT_TEXT);
  }

  /**
   * Reads the answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if reading fails
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
