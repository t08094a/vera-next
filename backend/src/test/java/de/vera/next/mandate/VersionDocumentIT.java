package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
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
            "{\"version\":" + versionOf(person, id) + "}");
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
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }
}
