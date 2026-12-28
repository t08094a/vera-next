package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Exactly one person pays the contribution of a fiscal year after a change of policyholder (spec
 * 042 US3; FR-013 to FR-017, SC-003; plan T-W7, T-W8).
 */
class ContributionPayerIT extends ContributionTestSupport {

  private static final String TODAY = "2026-11-29";

  /** Der neue zahlt das Jahr des Wechsels mit eigenem Konto und eigener Referenz. */
  @Test
  @DisplayName("abgeschlossener Wechsel: Name, Konto, Referenz und Unterschrift des neuen")
  void newHolderPays() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = changed(owner, "INHERITANCE", "2026-11-15");

    String before = file(debit, preview(debit, TODAY));
    assertPayer(before, false, id);
    assertThat(closeChange(owner, id, berlinToday(), berlinToday()).getResponse().getStatus())
        .isEqualTo(200);
    JsonNode preview = preview(debit, TODAY);
    String after = xml(debit, preview);

    assertPayer(after, true, id);
    assertThat(after)
        .contains("<MndtId>" + number(id) + "-2</MndtId>", "<DtOfSgntr>" + TODAY + "</DtOfSgntr>");
  }

  /** Für das Jahr vor dem Übergang zahlt weiter der bisherige. */
  @Test
  @DisplayName("Übergang im Januar, Einzug für das Vorjahr: der bisherige zahlt")
  void formerHolderPaysYearBefore() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 15, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = changed(owner, "FARM_TRANSFER", "2027-01-01");
    assertThat(closeChange(owner, id, berlinToday(), berlinToday()).getResponse().getStatus())
        .isEqualTo(200);

    assertPayer(file(debit, preview(debit, "2026-12-31")), false, id);
  }

  /**
   * Kündigt der Erwerber, zahlt der bisherige den vollen Beitrag, auch bei Ende vor dem Bezugstag.
   */
  @Test
  @DisplayName("Erwerber kündigt sofort: voller Jahresbeitrag vom bisherigen")
  void formerHolderPaysAfterTermination() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String id = changed(owner, "FARM_TRANSFER", "2026-11-15");
    closeChange(owner, id, berlinToday(), berlinToday());
    MvcResult terminated =
        postJson(
            owner,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + versionOf(owner, id)
                + ",\"confirmed\":true,\"kind\":\"ACQUIRER_IMMEDIATE\","
                + "\"receivedOn\":\"2026-11-20\",\"archivesImmediately\":false}");
    assertThat(terminated.getResponse().getStatus()).as(body(terminated)).isEqualTo(200);

    JsonNode preview = preview(debit, TODAY);

    String xml = file(debit, preview);
    assertPayer(xml, false, id);
    assertThat(amounts(xml)).containsEntry(number(id), "60.00");
    // The year after, the ended contract no longer counts.
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 15, 10, 0));
    TrustedPerson later = logInAgain(debit);
    JsonNode yearEnd = preview(later, "2026-12-31");
    assertThat(yearEnd.path("debitCount").asInt()).isEqualTo(1);
    assertThat(yearEnd.path("archivedCount").asInt()).isEqualTo(1);
    assertThat(preview(later, "2027-01-15").path("debitCount").asInt()).isZero();
  }

  /**
   * A mandate over 100000.00 with a recorded change whose version is still open.
   *
   * @param owner the trusted person
   * @param reason the reason
   * @param effectiveOn the transfer
   * @return the mandate
   * @throws Exception if a request fails or is refused
   */
  private String changed(TrustedPerson owner, String reason, String effectiveOn) throws Exception {
    String id =
        contract(owner, MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));
    MvcResult result =
        changePolicyholder(
            owner,
            id,
            MandateTestData.policyholderChange(versionOf(owner, id), reason, effectiveOn));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return id;
  }

  /**
   * Creates another file of the same day.
   *
   * @param person the holder
   * @param preview the preview
   * @return the XML
   * @throws Exception if the request fails
   */
  private static String xml(TrustedPerson person, JsonNode preview) throws Exception {
    renew(person);
    MvcResult result = send(person, "/file", fileChoice(preview, true));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return body(result);
  }

  /**
   * Name and account in the only debit belong to the same person (SC-003).
   *
   * @param xml the file
   * @param changed whether the new holder pays
   * @param id the mandate
   */
  private void assertPayer(String xml, boolean changed, String id) {
    assertThat(amounts(xml)).containsOnlyKeys(number(id));
    assertThat(xml.contains(MandateTestData.IBAN)).isEqualTo(!changed);
    assertThat(xml.contains("Jonas Nachfolger")).isEqualTo(changed);
    assertThat(xml.contains("Erika Mustermann")).isEqualTo(!changed);
    assertThat(xml.contains("<MndtId>" + number(id) + "</MndtId>")).isEqualTo(!changed);
  }
}
