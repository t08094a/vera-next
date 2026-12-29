package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * A terminated mandate is set to 0,00 € before the end of the contract (spec 045 US1; FR-001 to
 * FR-009, FR-018, FR-020; plan T-N1 to T-N4). Today is 2026-11-29.
 */
class ZeroVersionIT extends ZeroVersionTestSupport {

  /** One step makes a closed version without positions; the version before stays as it is. */
  @Test
  @DisplayName("neue abgeschlossene Version ohne Positionen über 0,00 €, vorige unverändert")
  void setToZero() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);
    String before = accepted(get(person, "/api/mandates/" + id + "/versions/1"));

    String answer = accepted(zero(person, id, "2027-01-15"));

    assertThat((String) JsonPath.read(answer, "$.totalSumNew")).isEqualTo("0.00");
    assertThat((String) JsonPath.read(answer, "$.totalSumPrevious")).isEqualTo("4400.00");
    assertThat((List<?>) JsonPath.read(answer, "$.positions")).isEmpty();
    assertThat((List<?>) JsonPath.read(answer, "$.buildings")).hasSize(1);
    Map<String, String> sums = JsonPath.read(answer, "$.content.insuredSums");
    assertThat(sums.values()).hasSize(9).containsOnly("0.00");
    assertThat((String) JsonPath.read(answer, "$.content.publicNote"))
        .isEqualTo("öffentliche Bemerkung");
    assertThat(JsonPath.<Map<String, Object>>read(answer, "$.zeroVersion"))
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                "number",
                2,
                "validFrom",
                "2027-01-15",
                "previousNumber",
                1,
                "previousValidFrom",
                "2026-01-01"));
    assertThat((Integer) JsonPath.read(answer, "$.lastVersion.number")).isEqualTo(2);
    assertThat((String) JsonPath.read(answer, "$.lastVersion.kind")).isEqualTo("DECREASE");
    Map<String, Object> plain = JsonPath.read(answer, "$");
    assertThat(plain).doesNotContainKey("openVersion");
    String versions = versions(person, id);
    assertThat(JsonPath.<List<String>>read(versions, "$.items[*].status"))
        .containsExactly("CLOSED", "CLOSED");
    assertThat((String) JsonPath.read(versions, "$.items[1].validFrom")).isEqualTo("2027-01-15");
    assertThat((List<?>) JsonPath.read(versions, "$.items[1].summary.positions")).hasSize(1);
    assertThat(accepted(get(person, "/api/mandates/" + id + "/versions/1"))).isEqualTo(before);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);
    assertThat(loggedFields(id, "MANDATE_ZEROED"))
        .contains("versionNumber", "versionValidFrom", "totalSumNew", "insuredSums.deadStock");
  }

  /** The certificate names the first day without cover (FR-008). */
  @Test
  @DisplayName("Versicherungsschein nennt, ab wann kein Versicherungsschutz mehr besteht")
  void document() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);
    accepted(zero(person, id, "2027-01-15"));

    MvcResult stored = get(person, "/api/mandates/" + id + "/versions/2/document");

    assertThat(stored.getResponse().getStatus()).isEqualTo(200);
    try (PDDocument pdf = Loader.loadPDF(stored.getResponse().getContentAsByteArray())) {
      assertThat(new PDFTextStripper().getText(pdf))
          .contains("Ab dem 15.01.2027 besteht kein Versicherungsschutz mehr.");
    }
  }

  /**
   * The first day without cover lies between today and the end of the contract (FR-002).
   *
   * @param receivedOn the receipt of the termination, ends 2026 or 2027
   * @param validFrom the entered day as JSON
   * @param expected {@code OK} or the code of the field error
   */
  @ParameterizedTest
  @CsvSource(
      quoteCharacter = '\'',
      value = {
        "2026-09-15, '\"2026-11-29\"', OK",
        "2026-09-15, '\"2026-12-31\"', OK",
        "2026-09-15, '\"2026-11-28\"', DATE_RANGE",
        "2026-09-15, '\"2027-01-01\"', DATE_RANGE",
        "2026-11-20, '\"2027-11-29\"', OK",
        "2026-11-20, '\"2027-11-30\"', DATE_RANGE",
        "2026-11-20, null, REQUIRED",
        "2026-11-20, '\"2027-02-30\"', FORMAT",
      })
  @DisplayName("gültig ab: heute bis Vertragsende, höchstens die eingestellten Monate voraus")
  void limitsOfValidFrom(String receivedOn, String validFrom, String expected) throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, receivedOn);

    MvcResult result = zero(person, id, versionOf(person, id), validFrom);

    if ("OK".equals(expected)) {
      accepted(result);
    } else {
      assertThat(fieldError(result)).isEqualTo("validFrom " + expected);
      assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);
    }
  }

  /** The day is not before the start of the previous version (FR-002). */
  @Test
  @DisplayName(
      "gültig ab nicht vor der vorigen Version; Möglichkeiten nennen Grenzen und Stichtage")
  void notBeforePreviousVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = insured(person);
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "500.00");
    accepted(closeChange(person, id, "2027-02-01", null));
    terminate(person, id, "ORDINARY", NEXT_YEAR);

    String options = accepted(get(person, path(id)));

    assertThat((String) JsonPath.read(options, "$.earliest")).isEqualTo("2027-02-01");
    assertThat((String) JsonPath.read(options, "$.latest")).isEqualTo("2027-11-29");
    assertThat((List<?>) JsonPath.read(options, "$.floors")).isNotNull();
    assertThat(fieldError(zero(person, id, "2027-01-31"))).isEqualTo("validFrom DATE_RANGE");
    accepted(zero(person, id, "2027-02-01"));
  }

  /** Every state without the function is refused, for the options too (FR-001). */
  @Test
  @DisplayName("ohne Kündigung, mit offener Version, schon 0,00 €, veraltet: 409 ohne Änderung")
  void conflicts() throws Exception {
    TrustedPerson person = loggedIn();
    String id = insured(person);
    assertThat(conflict(zero(person, id, berlinToday()))).isEqualTo("NOT_TERMINATED");
    assertThat(conflict(get(person, path(id)))).isEqualTo("NOT_TERMINATED");

    openVersion(person, id);
    terminate(person, id, "ORDINARY", NEXT_YEAR);
    assertThat(conflict(zero(person, id, berlinToday()))).isEqualTo("VERSION_ALREADY_OPEN");
    assertThat(conflict(get(person, path(id)))).isEqualTo("VERSION_ALREADY_OPEN");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/discard",
            "{\"version\":" + versionOf(person, id) + "}"));

    long version = versionOf(person, id);
    assertThat(conflict(zero(person, id, version - 1, "\"2026-11-29\"")))
        .isEqualTo("STALE_VERSION");
    accepted(zero(person, id, berlinToday()));
    assertThat(conflict(zero(person, id, berlinToday()))).isEqualTo("ZEROED");
    assertThat(conflict(get(person, path(id)))).isEqualTo("ZEROED");
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(2);
  }

  /** The confirmation and the form of the body are checked at the boundary. */
  @Test
  @DisplayName("ohne Bestätigung oder mit falscher Form 400")
  void malformed() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);

    for (String body :
        List.of(
            "{\"version\":4,\"validFrom\":\"2026-11-29\"}",
            "{\"version\":4,\"confirmed\":false,\"validFrom\":\"2026-11-29\"}",
            "{\"version\":-1,\"confirmed\":true,\"validFrom\":\"2026-11-29\"}",
            "{\"version\":4,\"confirmed\":true,\"validFrom\":\"29.11.2026\"}",
            "{\"version\":4,\"confirmed\":true,\"validFrom\":\"<script>\"}")) {
      assertThat(postJson(person, path(id), body).getResponse().getStatus())
          .as(body)
          .isEqualTo(400);
    }
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);
  }

  /** A contract that already ended by the acquirer cannot be reduced; at the year end it can. */
  @Test
  @DisplayName("Kündigung des Erwerbers: sofort 409 CONTRACT_ENDED, zum Jahresende möglich")
  void acquirer() throws Exception {
    TrustedPerson person = loggedIn();
    String immediate = createHandedOver(person, "2026-11-20");
    transfer(person, immediate, "FARM_TRANSFER", "2026-11-15");
    terminate(person, immediate, "ACQUIRER_IMMEDIATE", "2026-11-20");
    assertThat(conflict(zero(person, immediate, berlinToday()))).isEqualTo("CONTRACT_ENDED");
    assertThat(conflict(get(person, path(immediate)))).isEqualTo("CONTRACT_ENDED");

    String yearEnd = createHandedOver(person, "2026-11-20");
    transfer(person, yearEnd, "FARM_TRANSFER", "2026-11-15");
    terminate(person, yearEnd, "ACQUIRER_YEAR_END", "2026-11-20");
    accepted(zero(person, yearEnd, "2026-12-31"));
  }

  /** A mandate that insures nothing has nothing to reduce. */
  @Test
  @DisplayName("Gesamtsumme schon 0,00 €: 409 NOTHING_INSURED")
  void nothingInsured() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person, withoutSums());
    terminate(person, id, "ORDINARY", NEXT_YEAR);

    assertThat(conflict(zero(person, id, berlinToday()))).isEqualTo("NOTHING_INSURED");
    assertThat(conflict(get(person, path(id)))).isEqualTo("NOTHING_INSURED");
  }

  /** After the turn of the year of its end the mandate is archived (001 FR-065). */
  @Test
  @DisplayName("nach dem Jahr des Vertragsendes 409 ARCHIVED")
  void archived() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, THIS_YEAR);
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 2, 10, 0));
    TrustedPerson later = logInAgain(person);

    assertThat(conflict(zero(later, id, berlinToday()))).isEqualTo("ARCHIVED");
    assertThat(conflict(get(later, path(id)))).isEqualTo("ARCHIVED");
  }

  /**
   * While the termination counts neither a version nor a change of policyholder starts (FR-007).
   */
  @Test
  @DisplayName("danach keine neue Version und kein Wechsel, Stammdaten bleiben änderbar")
  void lockedCertificate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);

    assertThat(
            conflict(
                postJson(
                    person,
                    "/api/mandates/" + id + "/versions",
                    "{\"version\":" + versionOf(person, id) + "}")))
        .isEqualTo("ZEROED");
    assertThat(
            conflict(
                changePolicyholder(
                    person,
                    id,
                    MandateTestData.policyholderChange(
                        versionOf(person, id), "FARM_TRANSFER", "2026-11-15"))))
        .isEqualTo("ZEROED");

    updateMandate(person, id, versionOf(person, id), moved(withoutSums()));
    assertThat((String) JsonPath.read(mandate(person, id), "$.content.address.street"))
        .isEqualTo("Neuer Weg");
    assertThat((Integer) JsonPath.read(mandate(person, id), "$.zeroVersion.number")).isEqualTo(2);
  }

  /** An exclusion after that keeps the version, and the mandate is archived at once. */
  @Test
  @DisplayName("Ausschluss wegen Nichtzahlung danach: 0-€-Version gilt weiter")
  void exclusionAfterwards() throws Exception {
    TrustedPerson person = loggedIn();
    String id = zeroed(person);

    String excluded =
        accepted(
            postJson(
                person,
                "/api/mandates/" + id + "/termination",
                "{\"version\":"
                    + versionOf(person, id)
                    + ",\"confirmed\":true,\"kind\":\"NON_PAYMENT\",\"endsOn\":\"2026-11-29\","
                    + "\"archivesImmediately\":true}"));

    assertThat((String) JsonPath.read(excluded, "$.status")).isEqualTo("ARCHIVED");
    assertThat((Integer) JsonPath.read(excluded, "$.zeroVersion.number")).isEqualTo(2);
  }

  /** Two windows at once: exactly one version is made (FR-020). */
  @Test
  @DisplayName("zwei Fenster zugleich: genau eine 0-€-Version, die andere Anfrage 409")
  void twoWindows() throws Exception {
    TrustedPerson person = loggedIn();
    String id = terminated(person, NEXT_YEAR);
    long version = versionOf(person, id);
    Callable<MvcResult> request = () -> zero(person, id, version, "\"2026-11-29\"");

    List<Integer> statuses;
    try (ExecutorService windows = Executors.newFixedThreadPool(2)) {
      List<Future<MvcResult>> answers = windows.invokeAll(List.of(request, request));
      statuses =
          List.of(
              answers.get(0).get().getResponse().getStatus(),
              answers.get(1).get().getResponse().getStatus());
    }

    assertThat(statuses).containsExactlyInAnyOrder(200, 409);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(2);
    assertThat(count("change_log", new Document("action", "MANDATE_ZEROED"))).isEqualTo(1);
  }

  /** It counts towards the 20 changes of a day like every closing (020 FR-022). */
  @Test
  @DisplayName("zählt zu den Änderungen des Tages, danach 429 ohne Änderung")
  void limitOfTheDay() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    terminate(person, id, "ORDINARY", NEXT_YEAR);
    // Closing and termination were the first two of the 20 changes.
    for (int change = 0; change < 18; change++) {
      updateMandate(
          person,
          id,
          versionOf(person, id),
          change % 2 == 0 ? moved(MandateTestData.valid()) : MandateTestData.valid());
    }

    assertThat(zero(person, id, berlinToday()).getResponse().getStatus()).isEqualTo(429);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);
    clock.advance(Duration.ofDays(1));
    accepted(zero(logInAgain(person), id, berlinToday()));
  }

  /**
   * The valid input without any insured sum.
   *
   * @return the input
   */
  private static MandateInput withoutSums() {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        MandateTestData.sums("0", "0", "0", "0", "0", "0", "0", "0", "0"));
  }

  /**
   * The input with another street.
   *
   * @param v the input
   * @return the input after a move
   */
  private static MandateInput moved(MandateInput v) {
    return new MandateInput(
        v.policyholder(),
        new AddressInput("Neuer Weg", "1", "80331", "München"),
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
