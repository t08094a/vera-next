package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.annex.internal.document.SampleSheets;
import de.vera.next.mandate.internal.web.MandateInput;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * The annexes of a closed version, one by one and in profiles (041 US2; FR-020, FR-023 to FR-026,
 * FR-030; plan T-A1, T-A7, T-A9, T-A11). The SEPA form is covered by {@code SepaMandateIT} of the
 * module contribution, which owns the payee.
 */
@ExtendWith(OutputCaptureExtension.class)
class VersionAnnexesIT extends MandateIntegrationTest {

  private static final Document READS = new Document("type", "MANDATE_READ");

  /** The four annexes that need no direct debit. */
  private static final List<String> ANNEXES =
      List.of("PRODUCT_INFORMATION", "CONSULTATION_RECORD", "RECEIPT", "PRIVACY_NOTICE");

  /**
   * A single annex has the details of the member, is recorded once and stored nowhere.
   *
   * @param output the output of the application
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("eine Anlage: Angaben, Dateiname, no-store, ein Lesezugriff, nichts im Log")
  void single(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    publish("RECEIPT", 1, "Markertext erhalten", clock.instant());
    long reads = count("security_events", READS);

    MvcResult result = document(person, id, 1, "RECEIPT");

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat(count("security_events", READS)).isEqualTo(reads + 1);
    int number = mandateNumber(id);
    assertThat(result.getResponse().getContentType()).isEqualTo("application/pdf");
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .isEqualTo("attachment; filename=\"Empfangsbestaetigung-" + number + "-V1.pdf\"");
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(text(result))
        .contains("Empfangsbestätigung", "Mustermann", "Musterweg 12a", "80331 München")
        .contains(Integer.toString(number), "Markertext erhalten", "Fassung 1 vom ");
    assertThat(output.getAll()).doesNotContain("Markertext").doesNotContain("Musterweg");
  }

  /**
   * An own profile mixes stored document and annexes; the read is recorded once (T-A9).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("eigenes Profil mit Versicherungsschein, Inhalt und Anlagen; ein Lesezugriff")
  void profile() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    for (String kind : ANNEXES) {
      publish(kind, 1, "Text " + kind, clock.instant());
    }
    String profile = createProfile(person, "RECEIPT", "CERTIFICATE", "PRIVACY_NOTICE", "CONTENTS");
    long reads = count("security_events", READS);

    MvcResult result =
        get(person, "/api/mandates/" + id + "/versions/1/output?kind=PDF&profile=" + profile);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat(count("security_events", READS)).isEqualTo(reads + 1);
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .contains("Versicherungsschein-" + mandateNumber(id) + "-V1.pdf");
    assertThat(text(result))
        .containsSubsequence("Text RECEIPT", "Versicherungsschein", "Text PRIVACY_NOTICE", "Inhalt")
        .doesNotContain("Text PRODUCT_INFORMATION");
  }

  /**
   * Certificate and contents can be chosen alone too, under the name of the profile (FR-025).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Versicherungsschein und Inhalt einzeln")
  void storedDocuments() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);

    for (String part : List.of("CERTIFICATE", "CONTENTS")) {
      MvcResult result = document(person, id, 1, part);
      assertThat(result.getResponse().getStatus()).as(part).isEqualTo(200);
      assertThat(result.getResponse().getHeader("Content-Disposition"))
          .contains("Versicherungsschein-" + mandateNumber(id) + "-V1.pdf");
    }
    assertThat(pages(document(person, id, 1, "CERTIFICATE"))).isEqualTo(1);
  }

  /**
   * The text in force at closing stays with the version; without one it is the first (FR-020).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("es gilt die Fassung beim Abschluss, vor der ersten Fassung die erste")
  void versionAtClosing() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    Instant closed = clock.instant();
    publish("PRODUCT_INFORMATION", 1, "Produkt A", closed.minus(Duration.ofDays(2)));
    publish("PRODUCT_INFORMATION", 2, "Produkt B", closed.minus(Duration.ofDays(1)));
    publish("PRODUCT_INFORMATION", 3, "Produkt C", closed.plus(Duration.ofDays(1)));
    publish("PRIVACY_NOTICE", 1, "Datenschutz A", closed.plus(Duration.ofDays(1)));
    publish("PRIVACY_NOTICE", 2, "Datenschutz B", closed.plus(Duration.ofDays(2)));
    publish("RECEIPT", 1, "Quittung", closed.minus(Duration.ofDays(1)));

    assertThat(text(document(person, id, 1, "PRODUCT_INFORMATION")))
        .contains("Produkt B", "Fassung 2 vom");
    assertThat(text(document(person, id, 1, "PRIVACY_NOTICE")))
        .contains("Datenschutz A", "Fassung 1 vom");
    assertThat(text(document(person, id, 1, "RECEIPT")))
        .contains("Produktinformationsblatt, Fassung 2 vom")
        .contains("Datenschutzinformation, Fassung 1 vom")
        .doesNotContain("Beratungsprotokoll");
  }

  /**
   * A sheet appears in the layout of the European Union without details of the member (043 US2;
   * FR-007, FR-030).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Informationsblatt im EU-Layout ohne Angaben zum Mitglied, auch in der Bestätigung")
  void productSheet() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    publish("PRODUCT_INFORMATION", 1, "Produkt A", clock.instant().minus(Duration.ofDays(2)));
    publishSheet(2, clock.instant().minus(Duration.ofDays(1)));
    publish("RECEIPT", 1, "Quittung", clock.instant());

    MvcResult result = document(person, id, 1, "PRODUCT_INFORMATION");

    int number = mandateNumber(id);
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .isEqualTo("attachment; filename=\"Produktinformationsblatt-" + number + "-V1.pdf\"");
    assertThat(text(result))
        .contains("Informationsblatt zu Versicherungsprodukten", "Was ist nicht versichert?")
        .contains("Musterversicherung", "Fassung 2 vom ", "Seite 1 von 1")
        .doesNotContain("Mustermann", "Musterweg", Integer.toString(number), "Zulassungsnummer");
    assertThat(text(document(person, id, 1, "RECEIPT")))
        .contains("Informationsblatt zu Versicherungsprodukten, Fassung 2 vom")
        .doesNotContain("Produktinformationsblatt");
  }

  /**
   * A version closed under a text keeps it, also after the first sheet (043 US2.2, FR-013).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Version mit Textfassung behält sie, auch wenn es danach ein Blatt gibt")
  void textBeforeSheet() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    publish("PRODUCT_INFORMATION", 1, "Produkt A", clock.instant().minus(Duration.ofDays(1)));
    publishSheet(2, clock.instant().plus(Duration.ofHours(1)));

    assertThat(text(document(person, id, 1, "PRODUCT_INFORMATION")))
        .contains("Produktinformationsblatt", "Produkt A", "Mustermann", "Fassung 1 vom");
  }

  /**
   * Name and address are those of the version, not of today (FR-020).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Name und Anschrift wie im Versicherungsschein der Version")
  void detailsOfVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    publish("PRIVACY_NOTICE", 1, "Text", clock.instant());
    openVersion(person, id);
    MandateInput changed = MandateTestData.named("Neuername");
    updateMandate(person, id, versionOf(person, id), changed);

    assertThat(text(document(person, id, 1, "PRIVACY_NOTICE")))
        .contains("Mustermann")
        .doesNotContain("Neuername");
  }

  /**
   * A missing text refuses the whole output and names the reason (FR-024).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Text: 409 ANNEX_TEXT_MISSING, einzeln und im Profil")
  void missingText() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String profile = createProfile(person, "CERTIFICATE", "PRIVACY_NOTICE");

    for (MvcResult result :
        List.of(
            document(person, id, 1, "PRIVACY_NOTICE"),
            get(
                person,
                "/api/mandates/" + id + "/versions/1/output?kind=PDF&profile=" + profile))) {
      assertThat(result.getResponse().getStatus()).isEqualTo(409);
      assertThat(body(result)).contains("ANNEX_TEXT_MISSING");
    }
  }

  /**
   * Foreign and unknown mandates look the same, whether or not a text exists (T-A1); unknown
   * versions and restricted mandates deliver nothing.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("fremd, unbekannt, unbekannte Version, eingeschränkt: 404; unbekanntes Dokument 400")
  void notAccessible() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson other = loggedIn();
    assertThat(document(other, id, 1, "PRIVACY_NOTICE").getResponse().getStatus()).isEqualTo(404);
    publish("PRIVACY_NOTICE", 1, "Text", clock.instant());

    MvcResult foreign = document(other, id, 1, "PRIVACY_NOTICE");
    MvcResult unknown = document(other, "AAAAAAAAAAAAAAAAAAAAAA", 1, "PRIVACY_NOTICE");
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
    assertThat(unknown.getResponse().getStatus()).isEqualTo(404);
    assertThat(field(foreign, "$.code")).isEqualTo(field(unknown, "$.code"));
    assertThat(document(person, id, 2, "PRIVACY_NOTICE").getResponse().getStatus()).isEqualTo(404);
    for (String invalid : List.of("PAYMENT_METHOD", "privacy_notice", "0")) {
      assertThat(document(person, id, 1, invalid).getResponse().getStatus())
          .as(invalid)
          .isEqualTo(400);
    }
    assertThat(document(person, id, 0, "PRIVACY_NOTICE").getResponse().getStatus()).isEqualTo(400);
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append("termination", new Document("kind", "ORDINARY").append("endsOn", "2025-12-31"))
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    assertThat(document(person, id, 1, "PRIVACY_NOTICE").getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Stores a published text directly, to set its time.
   *
   * @param kind the annex
   * @param number the number
   * @param text the text
   * @param publishedAt the time
   */
  private void publish(String kind, int number, String text, Instant publishedAt) {
    mongo
        .getCollection("annex_texts")
        .insertOne(
            new Document("_id", kind + ":" + number)
                .append("kind", kind)
                .append("number", number)
                .append("text", text)
                .append("publishedAt", Date.from(publishedAt)));
  }

  /**
   * Stores a published product information sheet directly, to set its time.
   *
   * @param number the number
   * @param publishedAt the time
   */
  private void publishSheet(int number, Instant publishedAt) {
    mongo
        .getCollection("annex_texts")
        .insertOne(
            new Document("_id", "PRODUCT_INFORMATION:" + number)
                .append("kind", "PRODUCT_INFORMATION")
                .append("number", number)
                .append("sheet", new Document(SampleSheets.json(SampleSheets.fields())))
                .append("publishedAt", Date.from(publishedAt)));
  }

  /**
   * Creates an own PDF profile with each document once.
   *
   * @param person the trusted person
   * @param documents the documents
   * @return the ID of the profile
   * @throws Exception if the request fails
   */
  private String createProfile(TrustedPerson person, String... documents) throws Exception {
    String parts =
        Arrays.stream(documents)
            .map(document -> "{\"document\":\"" + document + "\",\"copies\":1}")
            .collect(Collectors.joining(","));
    MvcResult saved =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put("/api/trusted-person/output-profiles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"version":0,
                         "print":{"favouriteId":"single","blankPages":[],"own":[]},
                         "pdf":{"favouriteId":"certificate-and-contents","blankPages":[],"own":[
                           {"id":null,"name":"Mit Anlagen","blankPages":false,"parts":[%s]}]}}
                        """
                            .formatted(parts)));
    assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
    return field(saved, "$.pdf.profiles[1].id");
  }

  /**
   * Requests a single document.
   *
   * @param person the caller
   * @param id the mandate
   * @param number the version
   * @param document the document
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult document(TrustedPerson person, String id, int number, String document)
      throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/" + number + "/output/" + document);
  }

  /**
   * Reads the mandate number.
   *
   * @param id the mandate
   * @return the number
   */
  private int mandateNumber(String id) {
    return mongo
        .getCollection("mandates")
        .find(new Document("_id", id))
        .first()
        .getInteger("mandateNumber");
  }

  /**
   * Reads a text field of an answer.
   *
   * @param result the result
   * @param path the path
   * @return the value
   * @throws Exception if the answer cannot be read
   */
  private static String field(MvcResult result, String path) throws Exception {
    return JsonPath.read(body(result), path);
  }

  /**
   * The text of a PDF.
   *
   * @param result the result
   * @return the text of all pages
   * @throws java.io.IOException if it cannot be read
   */
  private static String text(MvcResult result) throws java.io.IOException {
    try (PDDocument document = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
      return new PDFTextStripper().getText(document);
    }
  }

  /**
   * The number of pages of a PDF.
   *
   * @param result the result
   * @return the pages
   * @throws java.io.IOException if it cannot be read
   */
  private static int pages(MvcResult result) throws java.io.IOException {
    try (PDDocument document = Loader.loadPDF(result.getResponse().getContentAsByteArray())) {
      return document.getNumberOfPages();
    }
  }
}
