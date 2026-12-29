package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.mandate.internal.web.MandateInput;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * No contribution for a terminated mandate that was set to 0,00 € up to the cutoff for reductions,
 * the last day of February (spec 045 US2, FR-010 to FR-012, SC-002; plan T-N4). Every contract over
 * 100000.00 costs 60.00.
 */
class ContributionZeroVersionIT extends ContributionTestSupport {

  private static final TestVersion START = new TestVersion("2026-01-01", "100000.00");

  /**
   * Until the cutoff neither file nor list, one day later the full contribution (SC-002).
   *
   * @param year the fiscal year
   * @param validFrom from when there is no insurance cover
   * @param due whether the contribution is due
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @CsvSource({
    "2027, 2027-02-28, false",
    "2027, 2027-03-01, true",
    "2028, 2028-02-29, false",
    "2028, 2028-03-01, true"
  })
  @DisplayName("bis Ende Februar weder in der Datei noch auf der Liste, danach voller Beitrag")
  void cutoff(int year, String validFrom, boolean due) throws Exception {
    clock.setBerlinTime(LocalDateTime.of(year, 2, 10, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String byDebit = terminated(owner, MandateTestData.valid(), year);
    String cash = terminated(owner, withoutDirectDebit(), year);
    String other = contract(owner, MandateTestData.valid(), START);
    zero(owner, byDebit, validFrom);
    zero(owner, cash, validFrom);
    clock.setBerlinTime(LocalDateTime.of(year, 3, 15, 10, 0));
    TrustedPerson later = logInAgain(debit);

    JsonNode preview = preview(later, year + "-03-15");

    assertThat(preview.path("list")).hasSize(due ? 1 : 0);
    if (due) {
      assertThat(preview.path("list").get(0).path("mandateNumber").asInt()).isEqualTo(number(cash));
      assertThat(preview.path("list").get(0).path("contribution").asString()).isEqualTo("60.00");
    }
    assertThat(amounts(file(later, preview)))
        .isEqualTo(
            due
                ? Map.of(number(byDebit), "60.00", number(other), "60.00")
                : Map.of(number(other), "60.00"));
  }

  /** Im Jahr der Kündigung lag der Stichtag schon hinter uns: der Beitrag bleibt fällig. */
  @Test
  @DisplayName("Kündigung und 0 € im November: voller Beitrag des Jahres, danach keiner")
  void yearOfTermination() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = terminated(owner, MandateTestData.valid(), 2027);
    zero(owner, id, berlinToday().toString());

    assertThat(amounts(file(debit, preview(debit, berlinToday().toString()))))
        .isEqualTo(Map.of(number(id), "60.00"));

    clock.setBerlinTime(LocalDateTime.of(2027, 1, 15, 10, 0));
    assertNothing(preview(logInAgain(debit), "2027-01-15"));
  }

  /** Begann der Vertrag erst nach dem Stichtag, zählt nur der Bezugstag, also nichts. */
  @Test
  @DisplayName("Vertrag erst nach dem Stichtag begonnen: kein Beitrag")
  void withoutStateAtCutoff() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 4, 1, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id =
        contract(owner, MandateTestData.valid(), new TestVersion("2027-03-10", "100000.00"));
    terminate(owner, id, "ORDINARY", "receivedOn", "2027-03-20");
    zero(owner, id, "2027-04-01");

    assertNothing(preview(debit, "2027-04-01"));
  }

  /** Dieselbe Regel gilt nach der Kündigung des Erwerbers (Jochen, 2026-12-29). */
  @Test
  @DisplayName("Kündigung des Erwerbers und 0 € bis Ende Februar: niemand zahlt")
  void acquirer() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 2, 10, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = contract(owner, MandateTestData.valid(), START);
    MvcResult changed =
        changePolicyholder(
            owner,
            id,
            MandateTestData.policyholderChange(
                versionOf(owner, id), "FARM_TRANSFER", "2027-02-01"));
    assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);
    MvcResult closed = closeChange(owner, id, berlinToday(), berlinToday());
    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    terminate(owner, id, "ACQUIRER_YEAR_END", "receivedOn", "2027-02-10");
    assertThat(preview(debit, "2027-02-10").path("debitCount").asInt()).isEqualTo(1);

    zero(owner, id, "2027-02-10");

    assertNothing(preview(debit, "2027-02-10"));
  }

  /** Ein Ausschluss danach übernimmt die 0-€-Version, auch das archivierte Mandat fehlt. */
  @Test
  @DisplayName("Ausschluss nach dem Setzen: weiter kein Beitrag")
  void exclusion() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 2, 10, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = terminated(owner, withoutDirectDebit(), 2027);
    zero(owner, id, "2027-02-10");

    terminate(owner, id, "NON_PAYMENT", "endsOn", "2027-02-10");

    assertNothing(preview(debit, "2027-02-10"));
  }

  /** Nach der Rücknahme gilt die vorige Version rückwirkend, der volle Beitrag ist fällig. */
  @Test
  @DisplayName("Rücknahme nach dem Stichtag: voller Beitrag")
  void revocation() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 2, 10, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = terminated(owner, MandateTestData.valid(), 2027);
    zero(owner, id, "2027-02-10");
    clock.setBerlinTime(LocalDateTime.of(2027, 3, 15, 10, 0));
    TrustedPerson later = logInAgain(debit);
    assertNothing(preview(later, "2027-03-15"));

    sent(logInAgain(owner), id, "/termination/revocation", "\"receivedOn\":\"2027-03-15\"");

    assertThat(amounts(file(later, preview(later, "2027-03-15"))))
        .isEqualTo(Map.of(number(id), "60.00"));
  }

  /** Ein von Hand auf 0 reduziertes Mandat bleibt wie bisher auf der Liste (009 FR-016). */
  @Test
  @DisplayName("von Hand auf 0 € reduziert und gekündigt: bleibt auf der Liste")
  void reducedByHand() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 2, 10, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = contract(owner, withoutDirectDebit(), START, new TestVersion("2027-01-01", "0.00"));
    terminate(owner, id, "ORDINARY", "receivedOn", "2026-11-20");

    JsonNode preview = preview(debit, "2027-02-10");

    assertThat(preview.path("list")).hasSize(1);
    assertThat(preview.path("list").get(0).path("mandateNumber").asInt()).isEqualTo(number(id));
  }

  /**
   * A mandate over 100000.00 with an ordinary termination.
   *
   * @param owner the trusted person
   * @param input the content
   * @param endYear the year with whose end the contract ends
   * @return the mandate
   * @throws Exception if a request fails or is refused
   */
  private String terminated(TrustedPerson owner, MandateInput input, int endYear) throws Exception {
    String id = contract(owner, input, START);
    terminate(owner, id, "ORDINARY", "receivedOn", (endYear - 1) + "-11-20");
    return id;
  }

  /**
   * Records a termination.
   *
   * @param owner the trusted person
   * @param id the mandate
   * @param kind the kind
   * @param field the field of the day
   * @param day the day
   * @throws Exception if the request fails or is refused
   */
  private void terminate(TrustedPerson owner, String id, String kind, String field, String day)
      throws Exception {
    sent(
        owner,
        id,
        "/termination",
        "\"confirmed\":true,\"kind\":\""
            + kind
            + "\",\""
            + field
            + "\":\""
            + day
            + "\",\"archivesImmediately\":"
            + "NON_PAYMENT".equals(kind));
  }

  /**
   * Sets a mandate to 0,00 €.
   *
   * @param owner the trusted person
   * @param id the mandate
   * @param validFrom from when there is no insurance cover
   * @throws Exception if the request fails or is refused
   */
  private void zero(TrustedPerson owner, String id, String validFrom) throws Exception {
    sent(owner, id, "/zero-version", "\"confirmed\":true,\"validFrom\":\"" + validFrom + "\"");
  }

  /**
   * Sends a step that must succeed.
   *
   * @param owner the trusted person
   * @param id the mandate
   * @param path the path below the mandate
   * @param fields the fields besides the version
   * @throws Exception if the request fails or is refused
   */
  private void sent(TrustedPerson owner, String id, String path, String fields) throws Exception {
    MvcResult result =
        postJson(
            owner,
            "/api/mandates/" + id + path,
            "{\"version\":" + versionOf(owner, id) + "," + fields + "}");
    assertThat(result.getResponse().getStatus()).as(path + body(result)).isEqualTo(200);
  }

  /**
   * The collection has neither debits nor a list.
   *
   * @param preview the preview
   */
  private static void assertNothing(JsonNode preview) {
    assertThat(preview.path("debitCount").asInt()).isZero();
    assertThat(preview.path("list")).isEmpty();
  }
}
