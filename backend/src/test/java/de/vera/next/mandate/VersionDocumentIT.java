package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.internal.document.QrCodes;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The PDF of a closed version (spec 021 US1, US3, US4; tasks.md T014, T021, T023; data-model.md:
 * MandateVersionDocument.sha256, MandateVersionDocument.size).
 */
class VersionDocumentIT extends MandateIntegrationTest {

  /** Closing stores the PDF; it is delivered as attachment, never cached, and logged as read. */
  @Test
  @DisplayName("Abschluss speichert PDF; Abruf als Anhang, no-store, Lesezugriff")
  void storedAtClosing() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    assertThat(document(person, id, 1).getResponse().getStatus())
        .as("offene Version hat kein Dokument")
        .isEqualTo(404);
    closeVersion(person, id);

    Document stored =
        mongo
            .getCollection("mandate_version_documents")
            .find(new Document("mandateId", id))
            .first();
    assertThat(stored).isNotNull();
    assertThat(stored.getString("sha256")).hasSize(64);
    assertThat(stored.getInteger("size")).isPositive();
    long reads = count("security_events", new Document("type", "MANDATE_READ"));
    long start = System.nanoTime();
    MvcResult result = document(person, id, 1);
    assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1_000);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .contains("attachment")
        .contains("Versicherungsschein-" + number(id) + "-V1.pdf");
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    byte[] pdf = result.getResponse().getContentAsByteArray();
    assertThat(new String(pdf, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
    assertThat(text(pdf))
        .contains("Versicherungsschein")
        .contains(MandateTestData.NAME)
        .contains(person.username())
        .contains("Neuaufnahme");
    assertThat(count("security_events", new Document("type", "MANDATE_READ"))).isGreaterThan(reads);
  }

  /**
   * Every page carries the check code of exactly this version, as a link to the check page of this
   * instance; it names no personal data (047 FR-001, FR-002).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("QR-Code mit Prüfcode der Version auf jeder Seite; V2 trägt einen anderen")
  void checkCodeOfVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    byte[] first = document(person, id, 1).getResponse().getContentAsByteArray();
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "600.00");
    closeVersion(person, id);
    byte[] second = document(person, id, 2).getResponse().getContentAsByteArray();

    String link = QrCodes.read(first, 1);
    assertThat(link).matches("https?://[^/]+/pruefung#" + number(id) + "\\.1\\.[0-9A-F]{32}");
    try (PDDocument pages = Loader.loadPDF(first)) {
      for (int page = 2; page <= pages.getNumberOfPages(); page++) {
        assertThat(QrCodes.read(first, page)).as("Seite " + page).isEqualTo(link);
      }
    }
    assertThat(QrCodes.read(second, 1)).contains("#" + number(id) + ".2.").isNotEqualTo(link);
  }

  /**
   * The document stays as at closing after changes of address, letterhead and limits; a later
   * version gets its own (US3, US4, FR-002, FR-016).
   */
  @Test
  @DisplayName("Dokument V1 bleibt nach Änderungen gleich; V2 mit neuem Briefkopf und Erhöhung")
  void unchangedAfterChanges() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    byte[] first = document(person, id, 1).getResponse().getContentAsByteArray();

    updateMandate(person, id, versionOf(person, id), moved("Neuer Weg"));
    mongo
        .getCollection("organisation")
        .replaceOne(
            new Document("_id", "letterhead"),
            new Document("_id", "letterhead")
                .append("version", 2L)
                .append("chairman", "Neuer Vorsitz")
                .append("managerName", "Neue Führung")
                .append("officeAddress", "Neue Straße 2")
                .append("officePhone", "0123 9")
                .append("bankAccountHolder", "Verein")
                .append("bankIban", "DE02120300000000202051")
                .append("bankName", "Bank")
                .append("mutualityText", "Satz")
                .append("taxNoticeText", "Hinweis")
                .append("receiptText", "Empfang")
                .append("lastChangedAt", Date.from(clock.instant())));
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "sum_limits")
                .append("version", 1L)
                .append("clearanceMaxPercent", "1")
                .append("harvestClearanceMinPercent", "7.5")
                .append("harvestClearanceMaxPercent", "30"));
    assertThat(document(person, id, 1).getResponse().getContentAsByteArray()).isEqualTo(first);
    assertThat(text(first)).doesNotContain("Neuer Vorsitz").doesNotContain("Neuer Weg");

    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100.00");
    postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":" + versionOf(person, id) + ",\"validFrom\":\"2026-11-29\"}");
    String second = text(document(person, id, 2).getResponse().getContentAsByteArray());
    assertThat(second).contains("Neuer Vorsitz").contains("Neuer Weg").contains("Erhöhung");
    assertThat(document(person, id, 1).getResponse().getContentAsByteArray()).isEqualTo(first);
    assertThat(document(person, id, 3).getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * A version closed after a logo was stored shows it; a stored logo that cannot be drawn is left
   * out without refusing the closing; earlier documents stay byte-equal (022 FR-010, SC-003).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Logo: V1 mit Logo; nicht zeichenbares Logo → V2 ohne Logo; V1 byte-gleich")
  void certificateLogo() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    byte[] png = de.vera.next.organisation.internal.logo.TestLogos.png(300, 120);
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "logo_certificate")
                .append("version", 1L)
                .append("type", "PNG")
                .append("content", new org.bson.types.Binary(png))
                .append("width", 300)
                .append("height", 120)
                .append("bytes", png.length)
                .append("sha256", "0".repeat(64)));
    closeVersion(person, id);
    byte[] first = document(person, id, 1).getResponse().getContentAsByteArray();
    assertThat(images(first)).isEqualTo(1);

    mongo
        .getCollection("organisation")
        .updateOne(
            new Document("_id", "logo_certificate"),
            new Document(
                "$set",
                new Document("type", "SVG")
                    .append(
                        "content",
                        new org.bson.types.Binary("kein svg".getBytes(StandardCharsets.UTF_8)))
                    .append("version", 2L)));
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100.00");
    MvcResult closed =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":" + versionOf(person, id) + ",\"validFrom\":\"2026-11-29\"}");
    assertThat(closed.getResponse().getStatus()).isEqualTo(200);
    byte[] second = document(person, id, 2).getResponse().getContentAsByteArray();
    assertThat(images(second)).isZero();
    assertThat(document(person, id, 1).getResponse().getContentAsByteArray()).isEqualTo(first);
  }

  /**
   * A logo with which the head no longer fits (two administrators changed logo and name at the same
   * time) is left out at closing instead of refusing it (022 FR-010, code review 022).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Kopf passt nur ohne Logo: Abschluss gelingt, Dokument ohne Logo")
  void logoLeftOutWhenHeadTooLong() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    byte[] wide = de.vera.next.organisation.internal.logo.TestLogos.png(400, 100);
    de.vera.next.organisation.LogoImage logo =
        new de.vera.next.organisation.LogoImage(
            de.vera.next.organisation.LogoImage.Type.PNG, wide, 400, 100, "0".repeat(64));
    de.vera.next.mandate.internal.document.InsuranceDocument builder =
        new de.vera.next.mandate.internal.document.InsuranceDocument();
    de.vera.next.organisation.LetterheadValues letterhead =
        new de.vera.next.organisation.LetterheadValues(
            "www.example.org",
            "Gerda Geschäftsführung",
            "Beispielweg 1, 12345 Musterstadt",
            "01234 5678",
            "Max Vorsitz",
            "Anna Zweit",
            "Beispielverein",
            "DE89370400440532013000",
            "Beispielbank",
            de.vera.next.organisation.LetterheadValues.DEFAULT_MUTUALITY_TEXT,
            de.vera.next.organisation.LetterheadValues.DEFAULT_TAX_NOTICE_TEXT,
            de.vera.next.organisation.LetterheadValues.DEFAULT_RECEIPT_TEXT);
    String name = null;
    for (int words = 1; words <= 60 && name == null; words++) {
      String candidate = String.join(" ", java.util.Collections.nCopies(words, "Beispielverein"));
      if (fits(builder, candidate, letterhead, null)
          && !fits(builder, candidate, letterhead, logo)) {
        name = candidate;
      }
    }
    assertThat(name).isNotNull();
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      var organisation = admin.getDatabase(MongoTestSupport.DATABASE).getCollection("organisation");
      organisation.updateOne(
          new Document("_id", "organisation"), new Document("$set", new Document("name", name)));
      organisation.replaceOne(
          new Document("_id", "letterhead"),
          new Document("_id", "letterhead")
              .append("version", 2L)
              .append("website", letterhead.website())
              .append("managerName", letterhead.managerName())
              .append("officeAddress", letterhead.officeAddress())
              .append("officePhone", letterhead.officePhone())
              .append("chairman", letterhead.chairman())
              .append("board", letterhead.board())
              .append("bankAccountHolder", letterhead.bankAccountHolder())
              .append("bankIban", letterhead.bankIban())
              .append("bankName", letterhead.bankName())
              .append("mutualityText", letterhead.mutualityText())
              .append("taxNoticeText", letterhead.taxNoticeText())
              .append("receiptText", letterhead.receiptText()));
      organisation.insertOne(
          new Document("_id", "logo_certificate")
              .append("version", 1L)
              .append("type", "PNG")
              .append("content", new org.bson.types.Binary(wide))
              .append("width", 400)
              .append("height", 100)
              .append("bytes", wide.length)
              .append("sha256", "0".repeat(64)));
    }

    closeVersion(person, id);

    MvcResult document = document(person, id, 1);
    assertThat(document.getResponse().getStatus()).isEqualTo(200);
    assertThat(images(document.getResponse().getContentAsByteArray())).isZero();
  }

  /**
   * Whether the head of a sample fits.
   *
   * @param builder the creation of the PDF
   * @param name the name of the association
   * @param letterhead the letterhead
   * @param logo the logo, or {@code null}
   * @return {@code true} if it fits
   */
  private static boolean fits(
      de.vera.next.mandate.internal.document.InsuranceDocument builder,
      String name,
      de.vera.next.organisation.LetterheadValues letterhead,
      de.vera.next.organisation.@org.jspecify.annotations.Nullable LogoImage logo) {
    try {
      builder.sample(name, letterhead, logo);
      return true;
    } catch (de.vera.next.organisation.LetterheadTooLongException tooLong) {
      return false;
    }
  }

  /**
   * Counts the images in the head of page 1 of a PDF.
   *
   * @param pdf the PDF
   * @return the number of image objects of page 1
   * @throws Exception if the PDF cannot be read
   */
  private static int images(byte[] pdf) throws Exception {
    try (PDDocument document = Loader.loadPDF(pdf)) {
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

  /** Foreign mandates and restricted mandates deliver nothing (FR-014). */
  @Test
  @DisplayName("fremdes Mandat 404; eingeschränktes Mandat ohne Dokument")
  void accessRules() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    TrustedPerson other = loggedIn();
    assertThat(document(other, id, 1).getResponse().getStatus()).isEqualTo(404);

    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append("termination", new Document("kind", "ORDINARY").append("endsOn", "2025-12-31"))
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    assertThat(document(person, id, 1).getResponse().getStatus()).isEqualTo(404);
  }

  /** A damaged document is never delivered and raises a security event (FR-015). */
  @Test
  @DisplayName("Prüfsumme falsch: 409 DOCUMENT_DAMAGED und DOCUMENT_INTEGRITY_FAILED")
  void damaged() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    try (MongoClient admin = MongoTestSupport.openAdministratorClientWithUuids()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("mandate_version_documents")
          .updateOne(
              new Document("mandateId", id),
              new Document("$set", new Document("sha256", "0".repeat(64))));
    }

    MvcResult result = document(person, id, 1);

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(result)).contains("DOCUMENT_DAMAGED");
    assertThat(count("security_events", new Document("type", "DOCUMENT_INTEGRITY_FAILED")))
        .isEqualTo(1);
  }

  /**
   * Without complete letterhead no mandate is created and no version closed; a mandate created
   * before learns it on its page (FR-021).
   */
  @Test
  @DisplayName("ohne Briefkopf: Anlegen und Abschluss 409 SETTINGS_INCOMPLETE, Hinweis am Mandat")
  void letterheadIncomplete() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    assertThat(body(get(person, "/api/mandates/" + id))).doesNotContain("letterheadIncomplete");
    MongoTestSupport.removeLetterhead();

    assertThat(body(get(person, "/api/mandates/" + id))).contains("\"letterheadIncomplete\":true");
    MvcResult closing =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"documentsHandedOverOn\":\""
                + berlinToday()
                + "\"}");
    assertThat(closing.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(closing)).contains("SETTINGS_INCOMPLETE");
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
    MvcResult creation =
        postJson(
            person,
            "/api/mandates",
            MandateTestData.json(
                MandateTestData.createBody(java.util.UUID.randomUUID(), MandateTestData.valid())));
    assertThat(creation.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(creation)).contains("SETTINGS_INCOMPLETE");
  }

  /**
   * The certificate shows name, phone, mobile and e-mail of the trusted person at closing, never
   * her address or bank account; later changes leave stored documents byte-equal (023 US2, FR-003,
   * FR-008, SC-002, SC-003).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: Angaben der Vertrauensperson auf dem Versicherungsschein, V1 bleibt gleich")
  void trustedPersonOnCertificate() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
    saveDetails(person, "09123 777", 0);
    String id = createMandate(person);
    closeVersion(person, id);
    byte[] first = document(person, id, 1).getResponse().getContentAsByteArray();

    assertThat(text(first))
        .contains("Erika Vertrauen")
        .contains("09123 777")
        .contains("Mobil Vertrauensperson")
        .contains("0171 555")
        .contains("erika@example.org")
        .doesNotContain("Vertrauensgasse")
        .doesNotContain("Kontoinhaberin Vertrauen")
        .doesNotContain("DE75 5121")
        .doesNotContain(person.username());

    saveDetails(person, "09123 888", 1);
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100.00");
    closeVersion(person, id);
    assertThat(document(person, id, 1).getResponse().getContentAsByteArray()).isEqualTo(first);
    assertThat(text(document(person, id, 2).getResponse().getContentAsByteArray()))
        .contains("09123 888")
        .doesNotContain("09123 777");
  }

  /**
   * Without name and phone the trusted person can neither create mandates nor close versions;
   * others are not affected, and an incomplete letterhead takes precedence (023 US3, FR-007).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: ohne Name und Telefon 409 TRUSTED_PERSON_INCOMPLETE, nur für diese Person")
  void trustedPersonIncomplete() throws Exception {
    TrustedPerson without = loggedInWithoutDetails();
    TrustedPerson other = loggedIn();
    String othersMandate = createMandate(other);

    MvcResult creation = createRequest(without);
    assertThat(creation.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(creation)).contains("TRUSTED_PERSON_INCOMPLETE");
    assertThat(count("mandates", new Document("ownerId", without.id().value()))).isZero();
    closeVersion(other, othersMandate);

    storeDetails(without.id(), without.username());
    String id = createMandate(without);
    try (com.mongodb.client.MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("trusted_person_details")
          .deleteOne(new Document("_id", without.id().value().toString()));
    }
    updateMandate(without, id, versionOf(without, id), moved("Weiter änderbar"));
    MvcResult closing =
        postJson(
            without,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":"
                + versionOf(without, id)
                + ",\"documentsHandedOverOn\":\""
                + berlinToday()
                + "\"}");
    assertThat(closing.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(closing)).contains("TRUSTED_PERSON_INCOMPLETE");
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();

    MongoTestSupport.removeLetterhead();
    MvcResult both = createRequest(without);
    assertThat(body(both)).contains("SETTINGS_INCOMPLETE");
  }

  /**
   * Stores the details of a trusted person over HTTP, with all optional parts.
   *
   * @param person the logged in person, reauthenticated for the bank account
   * @param phone the phone number
   * @param version the version read before
   * @throws Exception if the request fails
   */
  private void saveDetails(TrustedPerson person, String phone, long version) throws Exception {
    MvcResult saved =
        person
            .browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/trusted-person/details")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"name":"Erika Vertrauen","phone":"%s","mobile":"0171 555",
                         "email":"erika@example.org",
                         "address":{"street":"Vertrauensgasse","houseNumber":"7",
                                    "postalCode":"91999","city":"Musterdorf"},
                         "bankAccount":{"accountHolder":"Kontoinhaberin Vertrauen",
                                        "iban":"DE75512108001245126199"},
                         "version":%d}
                        """
                            .formatted(phone, version)));
    assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
  }

  /**
   * Requests the creation of a valid mandate.
   *
   * @param person the logged in person
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult createRequest(TrustedPerson person) throws Exception {
    return postJson(
        person,
        "/api/mandates",
        MandateTestData.json(
            MandateTestData.createBody(java.util.UUID.randomUUID(), MandateTestData.valid())));
  }

  /**
   * Downloads the document of a version.
   *
   * @param person the logged in person
   * @param id the mandate
   * @param number the version
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult document(TrustedPerson person, String id, int number) throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/" + number + "/document");
  }

  /**
   * The mandate number as stored.
   *
   * @param id the mandate
   * @return the number
   */
  private int number(String id) {
    return mongo
        .getCollection("mandates")
        .find(new Document("_id", id))
        .first()
        .getInteger("mandateNumber");
  }

  /**
   * The text of a PDF in reading order.
   *
   * @param pdf the PDF
   * @return the text
   * @throws Exception if the PDF cannot be read
   */
  private static String text(byte[] pdf) throws Exception {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      PDFTextStripper stripper = new PDFTextStripper();
      stripper.setSortByPosition(true);
      return stripper.getText(document);
    }
  }

  /**
   * The test mandate with another street.
   *
   * @param street the street
   * @return the input
   */
  private static MandateInput moved(String street) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        new AddressInput(street, "12a", "80331", "München"),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }
}
