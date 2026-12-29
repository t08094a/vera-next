package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateTestData;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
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
 * The SEPA direct debit mandate of a closed version with the payee of the settings (041 US3;
 * FR-007, FR-021, FR-022, FR-024; plan T-A8), and the largest compilation (SC-004, plan T-A10).
 */
class SepaMandateIT extends ContributionTestSupport {

  /** Another valid IBAN for the account of a member. */
  private static final String OTHER_IBAN = "DE75512108001245126199";

  /** All annexes. */
  private static final List<String> ANNEXES =
      List.of(
          "PRODUCT_INFORMATION",
          "CONSULTATION_RECORD",
          "RECEIPT",
          "PRIVACY_NOTICE",
          "SEPA_MANDATE");

  /**
   * Payee, reference and account are filled in; the IBAN of the association is not shown.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Zahlungsempfänger, Gläubiger-ID, Mandatsreferenz und Konto eingesetzt")
  void filledIn() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    publish(1, "Ermächtigung", clock.instant());

    MvcResult result = form(owner, id);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    int number =
        mongo
            .getCollection("mandates")
            .find(new Document("_id", id))
            .first()
            .getInteger("mandateNumber");
    assertThat(result.getResponse().getHeader("Content-Disposition"))
        .isEqualTo("attachment; filename=\"SEPA-Lastschriftmandat-" + number + "-V1.pdf\"");
    assertThat(text(result))
        .contains("Brandversicherung Musterdorf", CREDITOR_ID, Integer.toString(number))
        .contains("Erika Mustermann", "Musterweg 12a", "Ermächtigung", "Unterschrift Kontoinhaber");
    assertThat(text(result).replace(" ", "")).doesNotContain(CLUB_IBAN);
  }

  /**
   * Text, address and account are those of today, not of the closing (FR-021).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("heutige IBAN, Anschrift und Fassung statt des Stands beim Abschluss")
  void today() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    publish(1, "Alter Text", clock.instant().minus(Duration.ofDays(1)));
    publish(2, "Neuer Text", clock.instant().plus(Duration.ofDays(1)));
    openVersion(owner, id);
    updateMandate(owner, id, versionOf(owner, id), MandateTestData.withIban(OTHER_IBAN));

    String text = text(form(owner, id));

    assertThat(text).contains("Neuer Text", "Fassung 2 vom").doesNotContain("Alter Text");
    assertThat(text.replace(" ", "")).contains(OTHER_IBAN);
  }

  /**
   * After a change of the policyholder each version shows the account of its own policyholder, so
   * that nobody gets the data of the other (042 FR-006).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("nach einem Wechsel: jede Version mit dem Konto ihres Versicherungsnehmers")
  void policyholderChanged() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    publish(1, "Ermächtigung", clock.instant());

    transfer(owner, id, "FARM_TRANSFER", berlinToday());

    assertThat(text(form(owner, id)).replace(" ", ""))
        .contains(MandateTestData.IBAN, "Mustermann")
        .doesNotContain(MandateTestData.NEW_IBAN, "Nachfolger");
    assertThat(
            text(get(owner, "/api/mandates/" + id + "/versions/2/output/SEPA_MANDATE"))
                .replace(" ", ""))
        .contains(MandateTestData.NEW_IBAN, "Nachfolger")
        .doesNotContain(MandateTestData.IBAN, "Mustermann");
  }

  /**
   * Without direct debit the form disappears from a profile; alone it is refused (FR-022).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Einzugsermächtigung: im Profil entfällt es, allein 409 NO_DIRECT_DEBIT")
  void noDirectDebit() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String with = createClosedMandate(owner);
    String without = createClosedMandate(owner, withoutDirectDebit());
    publish(1, "Ermächtigung", clock.instant());
    String mixed = profile(owner, 0, "CERTIFICATE", "SEPA_MANDATE");

    assertThat(pages(output(owner, with, mixed))).isEqualTo(2);
    assertThat(pages(output(owner, without, mixed))).isEqualTo(1);
    assertConflict(form(owner, without), "NO_DIRECT_DEBIT");
    String only = profile(owner, 1, "SEPA_MANDATE", "SEPA_MANDATE");
    assertConflict(output(owner, without, only), "NO_DIRECT_DEBIT");
  }

  /**
   * Missing text and missing payee are named (FR-024); without direct debit neither matters.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Text ANNEX_TEXT_MISSING, ohne Gläubigerdaten CREDITOR_MISSING")
  void missingParts() throws Exception {
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);

    assertConflict(form(owner, id), "ANNEX_TEXT_MISSING");
    publish(1, "Ermächtigung", clock.instant());
    assertConflict(form(owner, id), "CREDITOR_MISSING");
    assertConflict(
        form(owner, createClosedMandate(owner, withoutDirectDebit())), "NO_DIRECT_DEBIT");
  }

  /**
   * All seven documents with the longest texts are ready within two seconds (SC-004).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("alle sieben Dokumente mit den längsten Texten in höchstens 2 Sekunden")
  void largest() throws Exception {
    configure(administrator());
    TrustedPerson owner = loggedIn();
    String id = createClosedMandate(owner);
    String longest = "Zwanzig Zeichen Text\n".repeat(952);
    for (String kind : ANNEXES) {
      publish(kind, 1, longest, clock.instant());
    }
    String all =
        profile(
            owner,
            0,
            Stream.concat(Stream.of("CERTIFICATE", "CONTENTS"), ANNEXES.stream())
                .toArray(String[]::new));
    form(owner, id);

    long start = System.nanoTime();
    MvcResult result = output(owner, id, all);

    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(2));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat(pages(result)).isGreaterThan(50);
  }

  /**
   * Stores a published text of the form.
   *
   * @param number the number
   * @param text the text
   * @param publishedAt the time
   */
  private void publish(int number, String text, Instant publishedAt) {
    publish("SEPA_MANDATE", number, text, publishedAt);
  }

  /**
   * Stores a published text of an annex.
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
   * Stores one own PDF profile with each document once.
   *
   * @param person the trusted person
   * @param version the version of the profiles
   * @param documents the documents
   * @return the ID of the profile
   * @throws Exception if the request fails
   */
  private static String profile(TrustedPerson person, int version, String... documents)
      throws Exception {
    String parts =
        Arrays.stream(documents)
            .map("{\"document\":\"%s\",\"copies\":1}"::formatted)
            .collect(Collectors.joining(","));
    MvcResult saved =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put("/api/trusted-person/output-profiles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"version":%d,
                         "print":{"favouriteId":"single","blankPages":[],"own":[]},
                         "pdf":{"favouriteId":"certificate-and-contents","blankPages":[],"own":[
                           {"id":null,"name":"Mit SEPA","blankPages":false,"parts":[%s]}]}}
                        """
                            .formatted(version, parts)));
    assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
    return JsonPath.read(body(saved), "$.pdf.profiles[1].id");
  }

  /**
   * Requests an output by profile.
   *
   * @param person the caller
   * @param id the mandate
   * @param profile the profile
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult output(TrustedPerson person, String id, String profile) throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/1/output?kind=PDF&profile=" + profile);
  }

  /**
   * Requests the form alone.
   *
   * @param person the caller
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult form(TrustedPerson person, String id) throws Exception {
    return get(person, "/api/mandates/" + id + "/versions/1/output/SEPA_MANDATE");
  }

  /**
   * Asserts a conflict.
   *
   * @param result the result
   * @param code the expected code
   * @throws Exception if the answer cannot be read
   */
  private static void assertConflict(MvcResult result, String code) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(409);
    assertThat(JsonPath.<String>read(body(result), "$.code")).isEqualTo(code);
  }

  /**
   * The text of a PDF.
   *
   * @param result the result
   * @return the text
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
