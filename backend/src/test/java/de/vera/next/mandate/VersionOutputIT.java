package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import de.vera.next.mandate.internal.document.QrCodes;
import de.vera.next.support.MongoTestSupport;
import java.util.Date;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * The output of a closed version by profile (036 US1, US2, US4; FR-010 to FR-013, FR-031, SC-003,
 * SC-005; plan.md T-P1, T-P3).
 */
class VersionOutputIT extends MandateIntegrationTest {

  private static final Document READS = new Document("type", "MANDATE_READ");

  /**
   * Printing by profile delivers its documents as attachment, never cached, and is recorded exactly
   * once as read.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Druckprofil: 5 Dokumente, Anhang, no-store, genau ein Lesezugriff")
  void print() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    int stored = pages(document(person, id));
    long reads = count("security_events", READS);

    MvcResult result = output(person, id, "PRINT", "complete");

    assertThat(count("security_events", READS)).isEqualTo(reads + 1);
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/pdf");
    int number =
        mongo
            .getCollection("mandates")
            .find(new Document("_id", id))
            .first()
            .getInteger("mandateNumber");
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .isEqualTo("attachment; filename=\"Versicherungsschein-" + number + "-V1.pdf\"");
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(pages(result.getResponse().getContentAsByteArray())).isEqualTo(3 + 2 * (stored - 1));
  }

  /**
   * The given profile for PDF delivers the stored file; the composed output is not stored.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Standardprofil PDF: Byte für Byte die gespeicherte Datei, nichts wird gespeichert")
  void pdfUnchanged() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    byte[] stored = document(person, id);

    assertThat(
            output(person, id, "PDF", "certificate-and-contents")
                .getResponse()
                .getContentAsByteArray())
        .isEqualTo(stored);
    output(person, id, "PRINT", "complete");
    assertThat(document(person, id)).isEqualTo(stored);
    assertThat(count("mandate_version_documents", new Document("mandateId", id))).isEqualTo(1);
  }

  /**
   * Blank pages chosen for a given profile and own profiles take effect in both lists (FR-003,
   * FR-011).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Leerseiten am vorgegebenen und eigenes Profil wirken in Druck und PDF")
  void storedProfiles() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    int contents = pages(document(person, id)) - 1;
    MvcResult saved =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put("/api/trusted-person/output-profiles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"version":0,
                         "print":{"favouriteId":"single","blankPages":["single"],"own":[]},
                         "pdf":{"favouriteId":"certificate-and-contents","blankPages":[],"own":[
                           {"id":null,"name":"Nur Scheine","blankPages":true,
                            "parts":[{"document":"CERTIFICATE","copies":2}]}]}}
                        """));
    assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
    String own = JsonPath.read(body(saved), "$.pdf.profiles[1].id");

    assertThat(pages(output(person, id, "PRINT", "single").getResponse().getContentAsByteArray()))
        .as("Versicherungsschein, Leerseite, Inhalt")
        .isEqualTo(2 + contents);
    assertThat(pages(output(person, id, "PDF", own).getResponse().getContentAsByteArray()))
        .as("Versicherungsschein, Leerseite, Versicherungsschein")
        .isEqualTo(3);
    assertThat(output(person, id, "PRINT", own).getResponse().getStatus())
        .as("PDF-Profil ist kein Druckprofil")
        .isEqualTo(409);
    TrustedPerson other = loggedIn();
    String othersMandate = createClosedMandate(other);
    assertThat(output(other, othersMandate, "PDF", own).getResponse().getStatus())
        .as("Profil einer anderen Person")
        .isEqualTo(409);
  }

  /**
   * An unknown profile is a conflict without read access, for foreign mandates too.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("unbekanntes Profil: 409 ohne Lesezugriff, gleich bei fremdem Mandat")
  void unknownProfile() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson other = loggedIn();
    long reads = count("security_events", READS);

    for (TrustedPerson caller : new TrustedPerson[] {person, other}) {
      MvcResult result = output(caller, id, "PRINT", "gone");
      assertThat(result.getResponse().getStatus()).isEqualTo(409);
      assertThat(body(result)).contains("PROFILE_NOT_AVAILABLE");
    }
    assertThat(count("security_events", READS)).isEqualTo(reads);
  }

  /**
   * Foreign mandates, unknown versions and restricted mandates deliver nothing.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("fremd, unbekannte Version und eingeschränkt: 404")
  void notAccessible() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);

    assertThat(output(loggedIn(), id, "PRINT", "single").getResponse().getStatus()).isEqualTo(404);
    assertThat(
            get(person, "/api/mandates/" + id + "/versions/2/output?kind=PRINT&profile=single")
                .getResponse()
                .getStatus())
        .isEqualTo(404);
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append("termination", new Document("kind", "ORDINARY").append("endsOn", "2025-12-31"))
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    assertThat(output(person, id, "PRINT", "single").getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Missing and invalid parameters are refused before anything is read.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("fehlende und ungültige Parameter: 400")
  void invalidParameters() throws Exception {
    TrustedPerson person = loggedIn();
    String path = "/api/mandates/" + createClosedMandate(person) + "/versions/1/output";

    for (String query :
        new String[] {
          "",
          "?kind=PRINT",
          "?profile=single",
          "?kind=print&profile=single",
          "?kind=0&profile=single",
          "?kind=PRINT&profile=Single",
          "?kind=PRINT&profile=" + "a".repeat(65)
        }) {
      assertThat(get(person, path + query).getResponse().getStatus()).as(query).isEqualTo(400);
    }
    assertThat(
            get(person, path.replace("/1/", "/0/") + "?kind=PRINT&profile=single")
                .getResponse()
                .getStatus())
        .isEqualTo(400);
  }

  /**
   * A damaged document is never composed.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Prüfsumme falsch: 409 DOCUMENT_DAMAGED")
  void damaged() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    try (MongoClient admin = MongoTestSupport.openAdministratorClientWithUuids()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("mandate_version_documents")
          .updateOne(
              new Document("mandateId", id),
              new Document("$set", new Document("sha256", "0".repeat(64))));
    }

    MvcResult result = output(person, id, "PRINT", "complete");

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(result)).contains("DOCUMENT_DAMAGED");
  }

  /**
   * Every printed page has the QR code, a blank page for duplex printing has none (047 FR-001).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Ausgabe mit Druckprofil: QR-Code auf jeder Seite, nur nicht auf Leerseiten")
  void checkCodeInOutput() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String link = QrCodes.read(document(person, id), 1);

    byte[] pdf = output(person, id, "PRINT", "complete").getResponse().getContentAsByteArray();

    int withCode = 0;
    try (PDDocument printed = Loader.loadPDF(pdf)) {
      for (int page = 1; page <= printed.getNumberOfPages(); page++) {
        PDFTextStripper stripper = new PDFTextStripper();
        stripper.setStartPage(page);
        stripper.setEndPage(page);
        if (stripper.getText(printed).isBlank()) {
          assertThat(QrCodes.present(pdf, page)).as("Leerseite " + page).isFalse();
        } else {
          assertThat(QrCodes.read(pdf, page)).as("Seite " + page).isEqualTo(link);
          withCode++;
        }
      }
    }
    assertThat(withCode).isGreaterThanOrEqualTo(2);
  }

  /**
   * Requests the output of version 1.
   *
   * @param person the caller
   * @param id the mandate
   * @param kind the kind of profile
   * @param profile the profile
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult output(TrustedPerson person, String id, String kind, String profile)
      throws Exception {
    return get(
        person, "/api/mandates/" + id + "/versions/1/output?kind=" + kind + "&profile=" + profile);
  }

  /**
   * The stored document of version 1.
   *
   * @param person the caller
   * @param id the mandate
   * @return the PDF
   * @throws Exception if the request fails
   */
  private byte[] document(TrustedPerson person, String id) throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/1/document")
        .getResponse()
        .getContentAsByteArray();
  }

  /**
   * The number of pages.
   *
   * @param pdf the PDF
   * @return the pages
   * @throws java.io.IOException if it cannot be read
   */
  private static int pages(byte[] pdf) throws java.io.IOException {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      return document.getNumberOfPages();
    }
  }
}
