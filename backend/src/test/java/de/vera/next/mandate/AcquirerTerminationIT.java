package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Extraordinary termination by the acquirer after a transfer of the farm (spec 042 US2; FR-011,
 * FR-016, FR-018; plan T-W6). Today is 2026-11-29.
 */
class AcquirerTerminationIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String IMMEDIATE = "ACQUIRER_IMMEDIATE";

  private static final String YEAR_END = "ACQUIRER_YEAR_END";

  /** Path of the revocation of a direct debit authorisation. */
  private static final String REVOCATION = "/direct-debit/revocation";

  /**
   * The period of one month includes both limits (SC-004).
   *
   * @param effectiveOn the transfer
   * @param receivedOn the receipt
   * @param expected the end of the contract at once, or the code of the field error
   */
  @ParameterizedTest
  @CsvSource({
    "2026-10-20, 2026-10-20, 2026-10-20",
    "2026-10-20, 2026-11-20, 2026-11-20",
    "2026-10-20, 2026-10-19, BEFORE_TRANSFER",
    "2026-10-20, 2026-11-21, PERIOD_EXPIRED",
    "2026-11-15, 2026-11-29, 2026-11-29",
    "2026-11-15, 2026-11-30, DATE_RANGE",
  })
  @DisplayName("sofortige Kündigung nur innerhalb eines Monats nach dem Übergang")
  void period(String effectiveOn, String receivedOn, String expected) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, "FARM_TRANSFER", effectiveOn);

    MvcResult result = terminate(person, id, IMMEDIATE, receivedOn);

    if (expected.startsWith("2026")) {
      assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
      assertThat((String) JsonPath.read(body(result), "$.termination.endsOn")).isEqualTo(expected);
      assertThat((String) JsonPath.read(body(result), "$.termination.kind")).isEqualTo(IMMEDIATE);
      // Archived with the turn of the year like every terminated mandate (001 FR-065).
      assertThat((String) JsonPath.read(body(result), "$.status")).isEqualTo("ACTIVE");
    } else {
      assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
      assertThat((String) JsonPath.read(body(result), "$.errors[0].code")).isEqualTo(expected);
      Object termination = JsonPath.read(mandate(person, id), "$.termination");
      assertThat(termination).isNull();
    }
  }

  /** Without transfer of the farm nobody terminates as acquirer, an heir neither (FR-011). */
  @Test
  @DisplayName("ohne Wechsel oder nach Erbfall keine Sonderkündigung")
  void onlyAfterFarmTransfer() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    assertThat(errorCode(terminate(person, id, YEAR_END, "2026-11-20")))
        .isEqualTo("NO_FARM_TRANSFER");

    transfer(person, id, "INHERITANCE", "2026-11-15");

    assertThat(errorCode(terminate(person, id, YEAR_END, "2026-11-20")))
        .isEqualTo("NO_FARM_TRANSFER");
  }

  /** The knowledge of the acquirer starts the period later, the receipt may be earlier (FR-011). */
  @Test
  @DisplayName("spätere Kenntnis verlängert die Frist")
  void periodFromKnowledge() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    ObjectNode change =
        MandateTestData.policyholderChange(versionOf(person, id), "FARM_TRANSFER", "2026-08-01");
    assertThat(
            changePolicyholder(person, id, change.put("knownOn", "2026-10-29"))
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat((String) JsonPath.read(mandate(person, id), "$.acquirerTerminationUntil"))
        .isEqualTo("2026-11-29");

    assertThat(terminate(person, id, YEAR_END, "2026-11-29").getResponse().getStatus())
        .isEqualTo(200);
  }

  /** The setting valid on the first day of the period counts (FR-018). */
  @Test
  @DisplayName("Frist aus der Einstellung, die am Tag des Übergangs galt")
  void periodFromSetting() throws Exception {
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "acquirer_termination_rules")
                .append("version", 1L)
                .append(
                    "periods",
                    List.of(
                        new Document("validFrom", "1900-01-01").append("months", 3),
                        new Document("validFrom", "2026-11-01").append("months", 1))));
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, "FARM_TRANSFER", "2026-08-30");
    assertThat((String) JsonPath.read(mandate(person, id), "$.acquirerTerminationUntil"))
        .isEqualTo("2026-11-30");
  }

  /**
   * While the termination counts, its change stays: no new change, no withdrawal, no discarding;
   * after its revocation all of it is possible again (FR-016).
   */
  @Test
  @DisplayName("Sperren solange der Erwerber gekündigt hat, danach wieder frei")
  void locks() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    changeTo(person, id, "FARM_TRANSFER");
    assertThat(terminate(person, id, YEAR_END, "2026-11-20").getResponse().getStatus())
        .isEqualTo(200);

    assertThat(conflict(changeResult(person, id, "FARM_TRANSFER"))).isEqualTo("TERMINATED");
    assertThat(conflict(step(person, id, "/policyholder-change/withdrawal", true)))
        .isEqualTo("TERMINATED");
    assertThat(conflict(step(person, id, "/versions/open/discard", false))).isEqualTo("TERMINATED");

    MvcResult revoked =
        postJson(
            person,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":" + versionOf(person, id) + ",\"receivedOn\":\"2026-11-25\"}");
    assertThat(revoked.getResponse().getStatus()).as(body(revoked)).isEqualTo(200);
    Object undo = JsonPath.read(body(revoked), "$.revocationUndo");
    assertThat(undo).isNotNull();

    // An heir could not have terminated, so the termination cannot come back.
    MvcResult replaced = changeResult(person, id, "INHERITANCE");
    assertThat(replaced.getResponse().getStatus()).as(body(replaced)).isEqualTo(200);
    Object gone = JsonPath.read(body(replaced), "$.revocationUndo");
    assertThat(gone).isNull();
    MvcResult resumed =
        postJson(
            person,
            "/api/mandates/" + id + "/termination/revocation/error",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true,\"archivesImmediately\":false}");
    assertThat(conflict(resumed)).isEqualTo("NOT_REVOKED");
  }

  /** The version of the change can still be closed after the termination (FR-016). */
  @Test
  @DisplayName("offene Version mit Wechsel lässt sich nach der Kündigung abschließen")
  void closingAfterTermination() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    changeTo(person, id, "FARM_TRANSFER");
    terminate(person, id, YEAR_END, "2026-11-20");

    MvcResult closed = closeChange(person, id, berlinToday(), "2026-11-28");

    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(closed), "$.policyholderChanges[0].closed")).isTrue();
  }

  /**
   * The former holder pays the years before the change and while its version is open, so the
   * authorisation can be revoked at the active mandate, also without termination (FR-014).
   *
   * @param closed whether the version of the change is closed
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  @DisplayName("Einzugsermächtigung des bisherigen am aktiven Mandat widerrufbar")
  void revokesDirectDebitOfPrevious(boolean closed) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    if (closed) {
      transfer(person, id, "FARM_TRANSFER", "2026-11-15");
    } else {
      changeTo(person, id, "FARM_TRANSFER");
    }
    assertThat(conflict(step(person, id, REVOCATION, true))).isEqualTo("NOT_ARCHIVED");
    assertThat(conflict(revokeBefore(person, id, 3))).isEqualTo("NO_DIRECT_DEBIT");
    assertThat(revokeBefore(person, id, 1).getResponse().getStatus()).isEqualTo(400);

    MvcResult revoked = revokeBefore(person, id, 2);

    assertThat(revoked.getResponse().getStatus()).as(body(revoked)).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(revoked), "$.content.directDebit")).isTrue();
    assertThat(
            (Boolean) JsonPath.read(body(revoked), "$.policyholderChanges[0].previousDirectDebit"))
        .isFalse();
    clock.advance(Duration.ofSeconds(1));
    assertThat(conflict(revokeBefore(person, id, 2))).isEqualTo("NO_DIRECT_DEBIT");
  }

  /** An exclusion would make the acquirer or nobody pay, so the termination stays (FR-016). */
  @Test
  @DisplayName("kein Ausschluss, solange die Kündigung des Erwerbers gilt")
  void noExclusionAfterTermination() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, "FARM_TRANSFER", "2026-11-15");
    terminate(person, id, YEAR_END, "2026-11-20");

    MvcResult excluded =
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            JSON.createObjectNode()
                .put("version", versionOf(person, id))
                .put("confirmed", true)
                .put("kind", "NON_PAYMENT")
                .put("endsOn", "2026-11-28")
                .put("archivesImmediately", true)
                .toString());

    assertThat(conflict(excluded)).isEqualTo("ALREADY_TERMINATED");
    assertThat((String) JsonPath.read(mandate(person, id), "$.termination.kind"))
        .isEqualTo(YEAR_END);
  }

  /** A termination of the first acquirer never becomes one of the second (FR-016). */
  @Test
  @DisplayName("zurückgenommene Kündigung lebt nach einer weiteren Hofübergabe nicht wieder auf")
  void notFoundedOnLaterTransfer() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, "FARM_TRANSFER", "2026-11-15");
    terminate(person, id, YEAR_END, "2026-11-20");
    postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation",
        "{\"version\":" + versionOf(person, id) + ",\"receivedOn\":\"2026-11-25\"}");
    Object before = JsonPath.read(mandate(person, id), "$.revocationUndo");
    assertThat(before).isNotNull();

    // The receipt of 20 November lies in the period of the second transfer, too.
    MvcResult second = changeResult(person, id, "FARM_TRANSFER");

    assertThat(second.getResponse().getStatus()).as(body(second)).isEqualTo(200);
    Object after = JsonPath.read(body(second), "$.revocationUndo");
    assertThat(after).isNull();
  }

  /**
   * Revokes the authorisation of a previous policyholder.
   *
   * @param person the owner
   * @param id the mandate
   * @param versionNumber the version of the change that replaced this policyholder
   * @return the result
   * @throws Exception if a request fails
   */
  private MvcResult revokeBefore(TrustedPerson person, String id, int versionNumber)
      throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + REVOCATION,
        JSON.createObjectNode()
            .put("version", versionOf(person, id))
            .put("confirmed", true)
            .put("versionNumber", versionNumber)
            .toString());
  }

  /**
   * Terminates with confirmation.
   *
   * @param person the owner
   * @param id the mandate
   * @param kind the kind
   * @param receivedOn the receipt
   * @return the result
   * @throws Exception if a request fails
   */
  private MvcResult terminate(TrustedPerson person, String id, String kind, String receivedOn)
      throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/termination",
        JSON.createObjectNode()
            .put("version", versionOf(person, id))
            .put("confirmed", true)
            .put("kind", kind)
            .put("receivedOn", receivedOn)
            .put("archivesImmediately", false)
            .toString());
  }

  /**
   * Records a change in the open version.
   *
   * @param person the owner
   * @param id the mandate
   * @param reason the reason
   * @return the result
   * @throws Exception if a request fails
   */
  private MvcResult changeResult(TrustedPerson person, String id, String reason) throws Exception {
    return changePolicyholder(
        person,
        id,
        MandateTestData.policyholderChange(versionOf(person, id), reason, "2026-11-15"));
  }

  /**
   * Records a change that is accepted.
   *
   * @param person the owner
   * @param id the mandate
   * @param reason the reason
   * @throws Exception if a request fails or is refused
   */
  private void changeTo(TrustedPerson person, String id, String reason) throws Exception {
    MvcResult result = changeResult(person, id, reason);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }

  /**
   * Sends a step that only needs the version.
   *
   * @param person the owner
   * @param id the mandate
   * @param step the path below the mandate
   * @param confirmed whether the step has a confirmation
   * @return the result
   * @throws Exception if a request fails
   */
  private MvcResult step(TrustedPerson person, String id, String step, boolean confirmed)
      throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", versionOf(person, id));
    if (confirmed) {
      body.put("confirmed", true);
    }
    return postJson(person, "/api/mandates/" + id + step, body.toString());
  }

  /**
   * Reads a mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @return the body
   * @throws Exception if the request fails
   */
  private String mandate(TrustedPerson person, String id) throws Exception {
    return body(get(person, "/api/mandates/" + id));
  }

  /**
   * The code of a conflict.
   *
   * @param result the result
   * @return the code of a 409
   * @throws Exception if the body cannot be read
   */
  private static String conflict(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(409);
    return JsonPath.read(body(result), "$.code");
  }

  /**
   * The code of the first field error.
   *
   * @param result the result
   * @return the code of a 422
   * @throws Exception if the body cannot be read
   */
  private static String errorCode(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    return JsonPath.read(body(result), "$.errors[0].code");
  }
}
