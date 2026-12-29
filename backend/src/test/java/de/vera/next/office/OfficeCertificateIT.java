package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.SignedDocumentRequests;
import de.vera.next.mandate.internal.LetterTestFiles;
import java.time.Instant;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSObject;
import org.apache.pdfbox.cos.COSObjectKey;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** The certificate page at a notice (046 FR-011; plan T-G2, T-G11). */
class OfficeCertificateIT extends OfficeIntegrationTest {

  /** Exactly the certificate page of the reported version, nothing of the contents. */
  @Test
  @DisplayName("genau die Seite „Versicherungsschein“ der gemeldeten Version, kein Inhalt")
  void onlyTheCertificate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "1000.00");
    closeVersion(person, id);
    String notice = onlyNotice();
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "500.00");
    closeVersion(person, id);
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    TrustedPerson clerk = clerk();

    MvcResult result = get(clerk, NOTICES + "/" + notice + "/certificate");

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .isEqualTo(
            "attachment; filename=\"Versicherungsschein-"
                + mandate.getInteger("mandateNumber")
                + "-V1.pdf\"");
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    byte[] pdf = result.getResponse().getContentAsByteArray();
    try (PDDocument document = Loader.loadPDF(pdf)) {
      assertThat(document.getNumberOfPages()).isEqualTo(1);
      assertThat(new PDFTextStripper().getText(document))
          .contains("Mustermann-Testhof")
          .doesNotContain("Testposition");
      assertNoHiddenPages(document);
    }
    assertThat(
            count(
                "security_events",
                new Document("type", "OFFICE_CERTIFICATE_READ")
                    .append("userId", clerk.id().value())
                    .append("subjectIds", List.of(notice, id))))
        .isEqualTo(1);
    assertThat(stored().getFirst().getString("status"))
        .as("der Abruf ändert den Stand nicht")
        .isEqualTo("NEW");
  }

  /** A damaged document is not delivered and raises a security event with the reader. */
  @Test
  @DisplayName("beschädigt: 409 DOCUMENT_DAMAGED und Ereignis mit dem Konto der Geschäftsstelle")
  void damaged() throws Exception {
    String id = createClosedMandate(loggedIn());
    asAdministrator(
        "mandate_version_documents",
        documents ->
            documents.updateOne(
                new Document("mandateId", id),
                new Document("$set", new Document("sha256", "0".repeat(64)))));
    TrustedPerson clerk = clerk();

    MvcResult result = get(clerk, NOTICES + "/" + onlyNotice() + "/certificate");

    assertRefused(result, 409, "DOCUMENT_DAMAGED");
    assertThat(
            count(
                "security_events",
                new Document("type", "DOCUMENT_INTEGRITY_FAILED")
                    .append("userId", clerk.id().value())
                    .append("subjectIds", List.of(id))))
        .isEqualTo(1);
  }

  /** Without a stored document there is none to deliver. */
  @Test
  @DisplayName("Version ohne Dokument: certificate = false und 404")
  void withoutDocument() throws Exception {
    createClosedMandate(loggedIn());
    asAdministrator("mandate_version_documents", documents -> documents.deleteMany(new Document()));
    TrustedPerson clerk = clerk();
    String notice = onlyNotice();

    assertThat(open(clerk, notice).path("certificate").asBoolean()).isFalse();
    assertThat(get(clerk, NOTICES + "/" + notice + "/certificate").getResponse().getStatus())
        .isEqualTo(404);
  }

  /** The signed certificates of the reported version, whatever else is stored (FR-026). */
  @Test
  @DisplayName("unterschriebene Versicherungsscheine nur dieser Version, protokolliert abrufbar")
  void signedCertificates() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String notice = onlyNotice();
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "500.00");
    closeVersion(person, id);
    byte[] pdf = LetterTestFiles.pdf(1, "Unterschrieben");
    String signed = sign(person, id, "\"CERTIFICATE\",\"versionNumber\":1", pdf);
    String later = sign(person, id, "\"CERTIFICATE\",\"versionNumber\":2", pdf);
    String receipt = sign(person, id, "\"RECEIPT\",\"versionNumber\":1", pdf);
    TrustedPerson clerk = clerk();

    JsonNode shown = open(clerk, notice).path("signedCertificates");

    assertThat(shown.size()).isEqualTo(1);
    assertThat(shown.get(0).path("id").asString()).isEqualTo(signed);
    assertThat(shown.get(0).path("mediaType").asString()).isEqualTo("application/pdf");
    assertThat(shown.get(0).path("bytes").asInt()).isPositive();
    assertThat(Instant.parse(shown.get(0).path("storedAt").asString())).isEqualTo(clock.instant());
    MvcResult file = get(clerk, signedPath(notice, signed));
    assertThat(file.getResponse().getStatus()).isEqualTo(200);
    assertThat(file.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(file.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(file.getResponse().getHeader("Content-Disposition"))
        .matches("attachment; filename=\"Versicherungsschein-\\d+-V1-unterschrieben.pdf\"");
    assertThat(file.getResponse().getContentAsByteArray())
        .isEqualTo(
            get(person, "/api/mandates/" + id + "/documents/" + signed)
                .getResponse()
                .getContentAsByteArray());
    for (String other : List.of(later, receipt, "AAAAAAAAAAAAAAAAAAAAAA", "x")) {
      assertRefused(get(clerk, signedPath(notice, other)), 404, "NOT_FOUND");
    }
    assertThat(
            count(
                "security_events",
                new Document("type", "OFFICE_CERTIFICATE_READ")
                    .append("userId", clerk.id().value())
                    .append("subjectIds", List.of(notice, id, signed))))
        .isEqualTo(1);
  }

  /** An image keeps its format; a restricted mandate hands nothing out any more (T-G6). */
  @Test
  @DisplayName("Foto als JPEG; nach der Einschränkung des Mandats nichts mehr")
  void signedImageAndRestricted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String signed =
        sign(person, id, "\"CERTIFICATE\",\"versionNumber\":1", LetterTestFiles.image("png"));
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    MvcResult file = get(manager, signedPath(notice, signed));

    assertThat(file.getResponse().getContentType()).isEqualTo("image/jpeg");
    assertThat(file.getResponse().getHeader("Content-Disposition"))
        .endsWith("-V1-unterschrieben.jpg\"");
    restrict(id);
    assertThat(open(manager, notice).path("signedCertificates").size()).isZero();
    assertRefused(get(manager, signedPath(notice, signed)), 404, "NOT_FOUND");
  }

  /**
   * Stores a signed document at a mandate.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param kind kind and version as JSON, beginning with the kind
   * @param file the bytes
   * @return the ID of the document
   * @throws Exception if the request fails or is refused
   */
  private static String sign(TrustedPerson person, String id, String kind, byte[] file)
      throws Exception {
    MvcResult stored =
        person
            .browser()
            .send(
                SignedDocumentRequests.store(
                    "/api/mandates/" + id + "/documents", "{\"kind\":" + kind + "}", file));
    assertThat(stored.getResponse().getStatus()).as(body(stored)).isEqualTo(201);
    return JSON.readTree(body(stored)).path("id").asString();
  }

  /**
   * The path of a signed certificate at a notice.
   *
   * @param notice the notice
   * @param document the document
   * @return the path
   */
  private static String signedPath(String notice, String document) {
    return NOTICES + "/" + notice + "/signed-certificates/" + document;
  }

  /**
   * No object of the file is a page besides the shown one, so the contents cannot be recovered from
   * its bytes.
   *
   * @param document the delivered file
   * @throws Exception if an object cannot be read
   */
  private static void assertNoHiddenPages(PDDocument document) throws Exception {
    int pages = 0;
    for (COSObjectKey key : document.getDocument().getXrefTable().keySet()) {
      COSObject object = document.getDocument().getObjectFromPool(key);
      if (object.getObject() instanceof COSStream stream) {
        assertThat(stream.toTextString()).doesNotContain("Testposition");
      } else if (object.getObject() instanceof org.apache.pdfbox.cos.COSDictionary dictionary
          && org.apache.pdfbox.cos.COSName.PAGE.equals(
              dictionary.getCOSName(org.apache.pdfbox.cos.COSName.TYPE))) {
        pages++;
      }
    }
    assertThat(pages).isEqualTo(1);
  }
}
