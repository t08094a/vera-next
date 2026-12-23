package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.organisation.internal.logo.TestLogos;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Random;
import javax.imageio.ImageIO;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Logos of the organisation (022 US1 to US4, FR-001 to FR-012; tasks.md T014, T018, T023, T027;
 * data-model.md: Logo._id, Logo.type, Logo.content, Logo.version, Logo.changedAt, Logo.changedBy,
 * LogoSettings.maxBytes, LogoSettings.version).
 */
@ExtendWith(OutputCaptureExtension.class)
class LogoIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String LOGOS = "/api/admin/organisation/logos";

  private static final String PNG = "image/png";

  private static final String SVG = "image/svg+xml";

  @Autowired private Letterhead letterhead;

  @Autowired private OrganisationLogo organisationLogo;

  private Administrator admin;

  /** Client with the rights of the database administrator, for changes behind the API. */
  private static MongoClient adminClient;

  /** Opens the client of the database administrator. */
  @org.junit.jupiter.api.BeforeAll
  static void openClient() {
    adminClient = MongoTestSupport.openAdministratorClient();
  }

  /** Closes the client. */
  @org.junit.jupiter.api.AfterAll
  static void closeClient() {
    adminClient.close();
  }

  /** Every test starts with a logged in administrator, the test organisation and no logo. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  // ------------------------------------------------------------------ US3: refusals

  /** A valid file is checked without being stored (FR-001). */
  @Test
  @DisplayName("Prüfen: gültige Datei liefert Typ und Abmessungen, nichts gespeichert")
  void checkStoresNothing() throws Exception {
    MvcResult checked = check("certificate", PNG, TestLogos.png(300, 120));

    assertThat(checked.getResponse().getStatus()).isEqualTo(200);
    JsonNode body = json(checked);
    assertThat(body.path("type").asString()).isEqualTo("PNG");
    assertThat(body.path("width").asInt()).isEqualTo(300);
    assertThat(body.path("height").asInt()).isEqualTo(120);
    assertThat(logoDocuments()).isZero();
  }

  /**
   * Every refused file is answered with its reason, nothing is stored, and neither content nor file
   * name appears in the log (FR-002, FR-003, FR-011).
   *
   * @param file the test file
   * @param contentType the declared type
   * @param code the expected reason
   * @param output the captured log
   * @throws Exception if a request fails
   */
  @ParameterizedTest(name = "{0} → {2}")
  @CsvSource({
    "script.svg, image/svg+xml, FORBIDDEN_CONTENT",
    "external-image.svg, image/svg+xml, FORBIDDEN_CONTENT",
    "doctype.svg, image/svg+xml, FORBIDDEN_CONTENT",
    "text.svg, image/svg+xml, TEXT_NOT_ALLOWED",
    "pdf-as.png, image/png, UNSUPPORTED_TYPE",
    "no-size.svg, image/svg+xml, UNREADABLE"
  })
  @DisplayName("Ablehnungen über die Prüfung: Grund, nichts gespeichert, nichts im Log")
  void refusals(String file, String contentType, String code, CapturedOutput output)
      throws Exception {
    MvcResult refused = check("program", contentType, TestLogos.file(file));

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat(refused.getResponse().getContentAsString()).contains("\"logo\"").contains(code);
    assertThat(logoDocuments()).isZero();
    assertThat(output.getAll()).doesNotContain("alert(1)").doesNotContain(file);
  }

  /** A damaged PNG is unreadable (FR-002). */
  @Test
  @DisplayName("Beschädigtes PNG: UNREADABLE")
  void corruptPng() throws Exception {
    MvcResult refused = check("program", PNG, TestLogos.corruptPng());

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat(refused.getResponse().getContentAsString()).contains("UNREADABLE");
  }

  /** Requests above 2,000,000 bytes are refused unread, other types with 415 (FR-002). */
  @Test
  @DisplayName("Über 2.000.000 Byte: 413; anderer Content-Type: 415")
  void sizeAndContentType() throws Exception {
    assertThat(check("program", PNG, new byte[2_000_001]).getResponse().getStatus()).isEqualTo(413);
    assertThat(check("program", "text/plain", TestLogos.png(32, 32)).getResponse().getStatus())
        .isEqualTo(415);
    assertThat(check("other", PNG, TestLogos.png(32, 32)).getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Checks, samples with a file and storages count together towards 60 per hour (FR-012); a file of
   * nearly 2 MB is checked within 2 seconds.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Nutzungsgrenze 60 je Stunde über Prüfen, Probedokument und Speichern; Dauer ≤ 2 s")
  void usageLimit() throws Exception {
    admin.reauthenticate();
    assertThat(settings(2_000_000, 0).getResponse().getStatus()).isEqualTo(200);
    byte[] large = noisePng(780, 780);
    assertThat(large.length).isBetween(1_500_000, 2_000_000);
    long start = System.nanoTime();
    assertThat(check("program", PNG, large).getResponse().getStatus()).isEqualTo(200);
    assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(2_000);

    byte[] small = TestLogos.png(32, 32);
    for (int i = 1; i < 58; i++) {
      assertThat(check("program", PNG, small).getResponse().getStatus()).isEqualTo(200);
    }
    assertThat(
            sample(sampleBody().set("certificateLogo", selected("PNG", small)))
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(save("program", PNG, small, 0).getResponse().getStatus()).isEqualTo(200);

    assertThat(check("program", PNG, small).getResponse().getStatus()).isEqualTo(429);
  }

  /**
   * Content of stored and refused logos appears in no log, security event or history entry (FR-011;
   * tasks.md T031).
   *
   * @param output the captured log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "Inhalte gespeicherter und abgelehnter Logos weder im Log noch in Ereignis oder Verlauf")
  void noContentInLogs(CapturedOutput output) throws Exception {
    String marker = "MarkerLogo7q";
    byte[] stored =
        ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\"><title>"
                + marker
                + "</title><rect width=\"100\" height=\"100\"/></svg>")
            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
    byte[] refused =
        ("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"100\" height=\"100\"><script>"
                + marker
                + "</script></svg>")
            .getBytes(java.nio.charset.StandardCharsets.UTF_8);
    admin.reauthenticate();

    assertThat(save("program", SVG, stored, 0).getResponse().getStatus()).isEqualTo(200);
    MvcResult rejected = check("program", SVG, refused);

    assertThat(rejected.getResponse().getContentAsString()).doesNotContain(marker);
    assertThat(output.getAll()).doesNotContain(marker);
    for (String collection : java.util.List.of("security_events", "organisation_history")) {
      for (Document document : mongo.getCollection(collection).find()) {
        assertThat(document.toJson()).as(collection).doesNotContain(marker);
      }
    }
  }

  // ------------------------------------------------------------------ US1: certificate

  /**
   * Store, replace and remove with renewed login, version, history without image and security event
   * (FR-001).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Speichern, Ersetzen, Entfernen: erneute Anmeldung, Version, Verlauf, Ereignis")
  void storeReplaceRemove() throws Exception {
    byte[] png = TestLogos.png(300, 120);
    assertThat(save("certificate", PNG, png, 0).getResponse().getStatus()).isEqualTo(403);
    assertThat(logoDocuments()).isZero();

    admin.reauthenticate();
    MvcResult stored = save("certificate", PNG, png, 0);
    assertThat(stored.getResponse().getStatus()).isEqualTo(200);
    JsonNode certificate = json(stored).path("certificate");
    assertThat(certificate.path("type").asString()).isEqualTo("PNG");
    assertThat(certificate.path("version").asLong()).isEqualTo(1);
    assertThat(certificate.path("lastChangedBy").asString()).isEqualTo(admin.username());
    assertThat(organisationLogo.certificate()).isPresent();
    Document history =
        mongo
            .getCollection("organisation_history")
            .find(new Document("changes.field", "CERTIFICATE_LOGO"))
            .first();
    assertThat(history).isNotNull();
    Document change = history.getList("changes", Document.class).getFirst();
    assertThat(change.getString("before")).isNull();
    assertThat(change.getString("after")).startsWith("PNG, ").contains("sha256:");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.toJson()).contains("CERTIFICATE_LOGO").doesNotContain("sha256");

    assertThat(save("certificate", PNG, png, 0).getResponse().getStatus())
        .as("veraltete Version")
        .isEqualTo(409);
    MvcResult replaced = save("certificate", SVG, TestLogos.file("logo.svg"), 1);
    assertThat(json(replaced).path("certificate").path("type").asString()).isEqualTo("SVG");
    assertThat(json(replaced).path("certificate").path("version").asLong()).isEqualTo(2);

    MvcResult removed = admin.browser().send(delete(LOGOS + "/certificate").param("version", "2"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(removed).path("certificate").has("type")).isFalse();
    assertThat(json(removed).path("certificate").path("version").asLong()).isEqualTo(3);
    Document document = organisation().find(new Document("_id", "logo_certificate")).first();
    assertThat(document).isNotNull();
    assertThat(document.containsKey("content")).as("Bild gelöscht").isFalse();
    assertThat(organisationLogo.certificate()).isEmpty();
    assertThat(admin.browser().send(get(LOGOS + "/certificate")).getResponse().getStatus())
        .isEqualTo(404);
  }

  /** The image of the certificate logo is delivered to administrators (FR-001). */
  @Test
  @DisplayName("Gespeichertes Logo für Administratoren als Bild abrufbar")
  void administratorImage() throws Exception {
    admin.reauthenticate();
    save("certificate", SVG, TestLogos.file("logo.svg"), 0);

    MvcResult image = admin.browser().send(get(LOGOS + "/certificate"));

    assertThat(image.getResponse().getStatus()).isEqualTo(200);
    assertThat(image.getResponse().getContentType()).isEqualTo(SVG);
    assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(TestLogos.file("logo.svg"));
  }

  /**
   * A head that does not fit with the logo refuses the certificate logo at check and storage; the
   * program logo has no such check (FR-005).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "Kopf zu lang: Logo des Versicherungsscheins TOO_LONG_FOR_DOCUMENT, Programm-Logo ok")
  void tooLongForDocument() throws Exception {
    organisation()
        .updateOne(
            new Document("_id", "letterhead"),
            new Document(
                "$set",
                new Document(
                    "board",
                    String.join(
                        "\n", java.util.Collections.nCopies(15, "Vorstandsmitglied Mustermann")))));
    admin.reauthenticate();
    byte[] png = TestLogos.png(300, 120);

    MvcResult checked = check("certificate", PNG, png);
    assertThat(checked.getResponse().getStatus()).isEqualTo(422);
    assertThat(checked.getResponse().getContentAsString()).contains("TOO_LONG_FOR_DOCUMENT");
    assertThat(save("certificate", PNG, png, 0).getResponse().getStatus()).isEqualTo(422);
    assertThat(save("program", PNG, png, 0).getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * The sample shows a selected logo without storing it, checked like an upload; without the field
   * it shows the stored logo (FR-004).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Probedokument mit ausgewählter Datei: geprüft, gezeigt, nicht gespeichert")
  void sampleWithSelectedLogo() throws Exception {
    MvcResult sample =
        sample(sampleBody().set("certificateLogo", selected("PNG", TestLogos.png(300, 120))));
    assertThat(sample.getResponse().getStatus()).isEqualTo(200);
    assertThat(images(sample.getResponse().getContentAsByteArray())).isPositive();
    assertThat(logoDocuments()).isZero();

    MvcResult forbidden =
        sample(sampleBody().set("certificateLogo", selected("SVG", TestLogos.file("script.svg"))));
    assertThat(forbidden.getResponse().getStatus()).isEqualTo(422);
    assertThat(forbidden.getResponse().getContentAsString())
        .contains("certificateLogo")
        .contains("FORBIDDEN_CONTENT");

    MvcResult withoutLogo = sample(sampleBody());
    assertThat(images(withoutLogo.getResponse().getContentAsByteArray())).isZero();
    admin.reauthenticate();
    save("certificate", PNG, TestLogos.png(300, 120), 0);
    MvcResult stored = sample(sampleBody());
    assertThat(images(stored.getResponse().getContentAsByteArray())).isPositive();
  }

  /** Logos only after the organisation; without logos the letterhead is complete (FR-009). */
  @Test
  @DisplayName("Ohne Organisation kein Speichern; ohne Logos gilt der Briefkopf als vollständig")
  void organisationFirstAndLogosOptional() throws Exception {
    assertThat(letterhead.current().incomplete()).isFalse();
    assertThat(organisationLogo.certificate()).isEmpty();

    organisation().deleteOne(new Document("_id", "organisation"));
    admin.reauthenticate();
    MvcResult refused = save("program", PNG, TestLogos.png(32, 32), 0);

    assertThat(refused.getResponse().getStatus()).isEqualTo(409);
    assertThat(refused.getResponse().getContentAsString()).contains("ORGANISATION_MISSING");
  }

  // ------------------------------------------------------------------ US2: program logo

  /**
   * The program logo is public as image only, with safe headers, revalidated by checksum; the
   * public details name only its checksum (FR-007, FR-011).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Programm-Logo ohne Anmeldung: nur Bild, sichere Kopfzeilen, ETag/304, 404 ohne")
  void publicProgramLogo() throws Exception {
    LoginBrowser anonymous = new LoginBrowser(mvc);
    assertThat(anonymous.send(get("/api/organisation/logo")).getResponse().getStatus())
        .isEqualTo(404);
    admin.reauthenticate();
    byte[] svg = TestLogos.file("logo.svg");
    save("program", SVG, svg, 0);

    JsonNode details = json(anonymous.send(get("/api/organisation")));
    assertThat(details.path("programLogo").asString()).hasSize(64);
    assertThat(details.toString()).doesNotContain(admin.username());
    MvcResult image = anonymous.send(get("/api/organisation/logo"));
    assertThat(image.getResponse().getStatus()).isEqualTo(200);
    assertThat(image.getResponse().getContentType()).isEqualTo(SVG);
    assertThat(image.getResponse().getContentAsByteArray()).isEqualTo(svg);
    assertThat(image.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(image.getResponse().getHeader("Content-Security-Policy"))
        .contains("default-src 'none'")
        .contains("sandbox");
    assertThat(image.getResponse().getHeader("Content-Disposition")).startsWith("inline");
    assertThat(image.getResponse().getHeader("Cache-Control")).contains("no-cache");
    String etag = image.getResponse().getHeader("ETag");
    assertThat(etag).contains(details.path("programLogo").asString());
    assertThat(
            anonymous
                .send(get("/api/organisation/logo").header("If-None-Match", etag))
                .getResponse()
                .getStatus())
        .isEqualTo(304);

    admin.browser().send(delete(LOGOS + "/program").param("version", "1"));
    assertThat(anonymous.send(get("/api/organisation/logo")).getResponse().getStatus())
        .isEqualTo(404);
    assertThat(json(anonymous.send(get("/api/organisation"))).has("programLogo")).isFalse();
  }

  // ------------------------------------------------------------------ US4: maximum size

  /**
   * The maximum size is changed with renewed login, version, history and event; values outside 0.1
   * to 2.0 MB in steps of 0.1 MB are refused; it applies to new uploads (FR-008).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Höchstgröße: erneute Anmeldung, Bereich, Verlauf, Ereignis, gilt für neue Uploads")
  void maximumSize() throws Exception {
    assertThat(json(admin.browser().send(get(LOGOS))).path("settings").path("maxBytes").asLong())
        .isEqualTo(1_000_000);
    assertThat(settings(500_000, 0).getResponse().getStatus()).isEqualTo(403);

    admin.reauthenticate();
    for (long invalid : new long[] {0, 99_999, 150_000, 2_100_000}) {
      MvcResult refused = settings(invalid, 0);
      assertThat(refused.getResponse().getStatus()).isEqualTo(422);
      assertThat(refused.getResponse().getContentAsString()).contains("maxBytes");
    }
    MvcResult changed = settings(500_000, 0);
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("settings").path("version").asLong()).isEqualTo(1);
    assertThat(settings(400_000, 0).getResponse().getStatus()).isEqualTo(409);
    assertThat(
            mongo
                .getCollection("organisation_history")
                .countDocuments(new Document("changes.field", "LOGO_MAX_BYTES")))
        .isEqualTo(1);
    assertThat(events("ORGANISATION_CHANGED")).isEqualTo(1);

    byte[] medium = noisePng(450, 450);
    assertThat(medium.length).isBetween(500_001, 1_000_000);
    MvcResult tooLarge = check("program", PNG, medium);
    assertThat(tooLarge.getResponse().getStatus()).isEqualTo(422);
    assertThat(tooLarge.getResponse().getContentAsString()).contains("TOO_LARGE");
  }

  // ------------------------------------------------------------------ access

  /** Trusted persons reach none of the administration paths (FR-001). */
  @Test
  @DisplayName("nur Administratoren")
  void onlyAdministrators() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser trusted = new LoginBrowser(mvc);
    assertThat(trusted.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(trusted.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    byte[] png = TestLogos.png(32, 32);

    assertThat(trusted.send(get(LOGOS)).getResponse().getStatus()).isEqualTo(403);
    assertThat(trusted.send(get(LOGOS + "/certificate")).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .send(post(LOGOS + "/certificate/check").contentType(PNG).content(png))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            trusted
                .send(put(LOGOS + "/program").param("version", "0").contentType(PNG).content(png))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            trusted
                .send(delete(LOGOS + "/program").param("version", "0"))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(
            trusted
                .sendJson(
                    put("/api/admin/organisation/logo-settings"),
                    "{\"maxBytes\":500000,\"version\":0}")
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(logoDocuments()).isZero();
  }

  // ------------------------------------------------------------------ helpers

  /**
   * Checks a file as administrator.
   *
   * @param usage program or certificate
   * @param contentType the declared type
   * @param body the file
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult check(String usage, String contentType, byte[] body) throws Exception {
    return admin
        .browser()
        .send(post(LOGOS + "/" + usage + "/check").contentType(contentType).content(body));
  }

  /**
   * Stores a file as administrator.
   *
   * @param usage program or certificate
   * @param contentType the declared type
   * @param body the file
   * @param version the version read before
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult save(String usage, String contentType, byte[] body, long version)
      throws Exception {
    return admin
        .browser()
        .send(
            put(LOGOS + "/" + usage)
                .param("version", Long.toString(version))
                .contentType(contentType)
                .content(body));
  }

  /**
   * Changes the maximum size as administrator.
   *
   * @param maxBytes the maximum size
   * @param version the version read before
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult settings(long maxBytes, long version) throws Exception {
    return admin
        .browser()
        .sendJson(
            put("/api/admin/organisation/logo-settings"),
            JSON.writeValueAsString(
                JSON.createObjectNode().put("maxBytes", maxBytes).put("version", version)));
  }

  /**
   * Requests the sample certificate.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult sample(ObjectNode body) throws Exception {
    return admin
        .browser()
        .sendJson(post("/api/admin/organisation/letterhead/sample"), JSON.writeValueAsString(body));
  }

  /**
   * A complete letterhead for the sample.
   *
   * @return the body
   */
  private static ObjectNode sampleBody() {
    return JSON.createObjectNode()
        .put("version", 1)
        .put("website", "www.example.org")
        .put("managerName", "Gerda Geschäftsführung")
        .put("officeAddress", "Beispielweg 1, 12345 Musterstadt")
        .put("officePhone", "01234 5678")
        .put("chairman", "Max Vorsitz")
        .put("board", "Anna Zweit")
        .put("bankAccountHolder", "Beispielverein")
        .put("bankIban", "DE89370400440532013000")
        .put("bankName", "Beispielbank")
        .put("mutualityText", LetterheadValues.DEFAULT_MUTUALITY_TEXT)
        .put("taxNoticeText", LetterheadValues.DEFAULT_TAX_NOTICE_TEXT)
        .put("receiptText", LetterheadValues.DEFAULT_RECEIPT_TEXT);
  }

  /**
   * The selected logo of a sample.
   *
   * @param type PNG or SVG
   * @param content the file
   * @return the JSON
   */
  private static ObjectNode selected(String type, byte[] content) {
    return JSON.createObjectNode()
        .put("type", type)
        .put("content", Base64.getEncoder().encodeToString(content));
  }

  /**
   * Counts the images and forms on page 1 of a PDF.
   *
   * @param pdf the PDF
   * @return the number of image or form objects of the page
   * @throws Exception if the PDF cannot be read
   */
  private static int images(byte[] pdf) throws Exception {
    try (org.apache.pdfbox.pdmodel.PDDocument document = org.apache.pdfbox.Loader.loadPDF(pdf)) {
      int count = 0;
      for (org.apache.pdfbox.cos.COSName name :
          document.getPage(0).getResources().getXObjectNames()) {
        if (document.getPage(0).getResources().getXObject(name)
            instanceof org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject) {
          count++;
        }
      }
      return count;
    }
  }

  /**
   * A PNG of random pixels, which hardly compresses.
   *
   * @param width the width
   * @param height the height
   * @return the PNG
   * @throws Exception if writing fails
   */
  private static byte[] noisePng(int width, int height) throws Exception {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Random random = new Random(22);
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        image.setRGB(x, y, random.nextInt());
      }
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(image, "png", out);
    return out.toByteArray();
  }

  /**
   * The number of stored logo documents.
   *
   * @return the count
   */
  private long logoDocuments() {
    return organisation()
        .countDocuments(
            new Document(
                "_id", new Document("$in", java.util.List.of("logo_program", "logo_certificate"))));
  }

  /**
   * The collection {@code organisation} with the rights of the database administrator.
   *
   * @return the collection
   */
  private static MongoCollection<Document> organisation() {
    return adminClient.getDatabase(MongoTestSupport.DATABASE).getCollection("organisation");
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
