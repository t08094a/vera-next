package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.FieldChange;
import de.vera.next.protection.WrappedDataKey;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Change of policyholder: recording, replacing, withdrawing, discarding and closing with the
 * handover of the documents (spec 042 US1; plan T-W1 to T-W5). Today is 2026-11-29.
 */
class PolicyholderChangeIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String FARM = "FARM_TRANSFER";

  private static final String INHERITANCE = "INHERITANCE";

  @Autowired private ChangeLogExport changeLogValues;

  /**
   * The new holder replaces all data of the person and opens the next version; everything else
   * stays (FR-001, FR-003 to FR-005, FR-019, SC-002, SC-005).
   */
  @Test
  @DisplayName("Wechsel ohne offene Version öffnet die nächste; übriger Inhalt bleibt gleich")
  void opensNextVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, 0, "deadStock", "500.00");
    closeVersion(person, id, "2026-11-20");
    JsonNode before = mandate(person, id);

    MvcResult result = change(person, id, FARM, "2026-11-15");

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    JsonNode after = JSON.readTree(body(result));
    assertThat(after.path("openVersion").path("number").asInt()).isEqualTo(2);
    assertThat(after.path("content").path("policyholder").path("lastName").asString())
        .isEqualTo(MandateTestData.NEW_NAME);
    assertThat(after.path("content").path("address").path("street").asString())
        .isEqualTo("Nachfolgerweg");
    assertThat(after.path("content").path("bankAccount").path("iban").asString())
        .isEqualTo(MandateTestData.NEW_IBAN);
    for (String kept :
        List.of("mandateNumber", "positions", "totalSumNew", "documentsHandedOverOn", "status")) {
      assertThat(after.path(kept)).as(kept).isEqualTo(before.path(kept));
    }
    for (String kept :
        List.of("memberSince", "validFrom", "publicNote", "internalNote", "insuredSums")) {
      assertThat(after.path("content").path(kept))
          .as(kept)
          .isEqualTo(before.path("content").path(kept));
    }
    JsonNode change = after.path("policyholderChanges").get(0);
    assertThat(change.path("versionNumber").asInt()).isEqualTo(2);
    assertThat(change.path("reason").asString()).isEqualTo(FARM);
    assertThat(change.path("effectiveOn").asString()).isEqualTo("2026-11-15");
    assertThat(change.path("closed").asBoolean()).isFalse();
    assertThat(change.path("previousPolicyholder").asString()).isEqualTo(MandateTestData.NAME);
    assertThat(change.path("previousDirectDebit").asBoolean()).isTrue();
    assertThat(after.path("acquirerTerminationUntil").asString()).isEqualTo("2026-12-15");
    ChangeLogEntryValues entry = log(id, ChangeAction.POLICYHOLDER_CHANGED).getFirst();
    assertThat(entry.changes())
        .contains(
            new FieldChange("versionNumber", null, "2"),
            new FieldChange(
                "policyholder.lastName", MandateTestData.NAME, MandateTestData.NEW_NAME),
            new FieldChange("policyholderChange.reason", null, FARM),
            new FieldChange("policyholderChange.effectiveOn", null, "2026-11-15"));
    assertThat(entry.occurredAt()).isEqualTo(clock.instant());
  }

  /** The change joins an open version; a second one replaces it instead of adding (FR-003). */
  @Test
  @DisplayName("in offener Version: erneutes Erfassen ersetzt, bisherige Person bleibt die erste")
  void replacesInOpenVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    openVersion(person, id);
    assertThat(change(person, id, FARM, "2026-11-15").getResponse().getStatus()).isEqualTo(200);

    MvcResult result = change(person, id, INHERITANCE, "2026-11-16");

    JsonNode changes = JSON.readTree(body(result)).path("policyholderChanges");
    assertThat(changes).hasSize(1);
    assertThat(changes.get(0).path("versionNumber").asInt()).isEqualTo(2);
    assertThat(changes.get(0).path("reason").asString()).isEqualTo(INHERITANCE);
    assertThat(changes.get(0).path("previousPolicyholder").asString())
        .isEqualTo(MandateTestData.NAME);
    assertThat(JSON.readTree(body(result)).has("acquirerTerminationUntil")).isFalse();
  }

  /**
   * Withdrawing and discarding restore every field of the former holder (FR-003).
   *
   * @param step the step below the mandate
   */
  @ParameterizedTest
  @ValueSource(strings = {"/policyholder-change/withdrawal", "/versions/open/discard"})
  @DisplayName("Zurücknehmen und Verwerfen stellen den bisherigen Versicherungsnehmer her")
  void restores(String step) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    JsonNode before = mandate(person, id).path("content");
    change(person, id, FARM, "2026-11-15");
    boolean discard = step.endsWith("discard");
    ObjectNode body = JSON.createObjectNode().put("version", versionOf(person, id));
    if (!discard) {
      body.put("confirmed", true);
    }

    MvcResult result = postJson(person, "/api/mandates/" + id + step, body.toString());

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    JsonNode after = JSON.readTree(body(result));
    assertThat(after.path("content")).isEqualTo(before);
    assertThat(after.path("policyholderChanges")).isEmpty();
    assertThat(after.has("openVersion")).isEqualTo(!discard);
    if (!discard) {
      assertThat(log(id, ChangeAction.POLICYHOLDER_CHANGE_WITHDRAWN)).hasSize(1);
      assertThat(conflict(withdraw(person, id))).isEqualTo("NO_POLICYHOLDER_CHANGE");
    }
  }

  /**
   * Closing needs the handover to the new holder; the first one stays and no objection is possible
   * any more (FR-008, FR-009).
   */
  @Test
  @DisplayName("Abschluss: Aushändigung Pflicht, erste bleibt, danach kein Widerspruch")
  void closing() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    change(person, id, INHERITANCE, "2026-11-15");
    assertThat(mandate(person, id).path("objectionPossibleUntil").asString())
        .isEqualTo("2026-12-10");

    assertThat(fieldError(closeChange(person, id, berlinToday(), null)))
        .isEqualTo("documentsHandedOverOn REQUIRED");
    for (String outside : List.of("2026-11-08", "2026-11-30")) {
      assertThat(fieldError(closeChange(person, id, berlinToday(), outside)))
          .startsWith("documentsHandedOverOn ");
    }
    MvcResult closed = closeChange(person, id, berlinToday(), "2026-11-28");

    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    JsonNode after = JSON.readTree(body(closed));
    assertThat(after.path("documentsHandedOverOn").asString()).isEqualTo("2026-11-20");
    JsonNode change = after.path("policyholderChanges").get(0);
    assertThat(change.path("closed").asBoolean()).isTrue();
    assertThat(change.path("documentsHandedOverOn").asString()).isEqualTo("2026-11-28");
    assertThat(after.path("objectionPossibleUntil").asString("")).isEmpty();
    MvcResult objection =
        postJson(
            person,
            "/api/mandates/" + id + "/objection",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true,\"receivedOn\":\"2026-11-25\"}");
    assertThat(conflict(objection)).isEqualTo("OBJECTION_NOT_POSSIBLE");
    String versions = body(get(person, "/api/mandates/" + id + "/versions"));
    assertThat(versions).contains("policyholderChange.reason", MandateTestData.NEW_NAME);
  }

  /**
   * Several closed changes keep their order; a later one starts where the last one was (FR-002).
   */
  @Test
  @DisplayName("zweiter Wechsel: Übergang nicht vor dem ersten, gleicher Name erlaubt")
  void secondChange() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, FARM, "2026-11-15");
    assertThat(fieldError(change(person, id, INHERITANCE, "2026-11-14")))
        .isEqualTo("effectiveOn DATE_RANGE");

    transfer(person, id, INHERITANCE, "2026-11-15");

    assertThat(mandate(person, id).path("policyholderChanges").valueStream().toList())
        .extracting(
            change -> change.path("versionNumber").asInt(),
            change -> change.path("previousPolicyholder").asString())
        .containsExactly(tuple(2, MandateTestData.NAME), tuple(3, MandateTestData.NEW_NAME));
  }

  /**
   * Dates and reason at their limits (FR-002, FR-021); nothing is stored after a refusal.
   *
   * @param reason the reason
   * @param effectiveOn the transfer
   * @param knownOn the day of the knowledge, or null
   * @param expected field and code, or OK
   */
  @ParameterizedTest
  @CsvSource({
    "FARM_TRANSFER, 2026-01-01, , OK",
    "FARM_TRANSFER, 2026-11-29, 2026-11-29, OK",
    "FARM_TRANSFER, 2025-12-31, , effectiveOn DATE_RANGE",
    "FARM_TRANSFER, 2026-11-30, , effectiveOn DATE_RANGE",
    "FARM_TRANSFER, 2026-11-31, , effectiveOn FORMAT",
    "FARM_TRANSFER, , , effectiveOn REQUIRED",
    "FARM_TRANSFER, 2026-11-15, 2026-11-14, knownOn DATE_RANGE",
    "FARM_TRANSFER, 2026-11-15, 2026-11-30, knownOn DATE_RANGE",
    "INHERITANCE, 2026-11-15, 2026-11-16, knownOn NOT_ALLOWED",
  })
  @DisplayName("Grenztage von Übergang und Kenntnis")
  void dates(String reason, String effectiveOn, String knownOn, String expected) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    Document before = stored(id);
    ObjectNode body =
        MandateTestData.policyholderChange(versionOf(person, id), reason, effectiveOn);
    if (knownOn != null) {
      body.put("knownOn", knownOn);
    }

    MvcResult result = changePolicyholder(person, id, body);

    if ("OK".equals(expected)) {
      assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    } else {
      assertThat(fieldError(result)).isEqualTo(expected);
      assertThat(stored(id)).isEqualTo(before);
    }
  }

  /** Missing and contradictory data of the new holder are refused like at the creation (FR-001). */
  @Test
  @DisplayName("Angaben zur Person: fehlend, falsche IBAN, Konto ohne Lastschrift → Feldfehler")
  void holderData() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    long version = versionOf(person, id);
    ObjectNode missing = JSON.createObjectNode().put("version", version);
    assertThat(errorFields(errors(person, id, missing)))
        .contains(
            "reason", "effectiveOn", "policyholder.lastName", "address.street", "directDebit");

    ObjectNode iban = MandateTestData.policyholderChange(version, FARM, "2026-11-15");
    iban.withObject("bankAccount").put("iban", "DE02120300000000202052");
    assertThat(errorFields(errors(person, id, iban))).containsExactly("bankAccount.iban");

    ObjectNode account = MandateTestData.policyholderChange(version, FARM, "2026-11-15");
    account.put("directDebit", false);
    assertThat(errors(person, id, account)).contains("bankAccount");

    ObjectNode unknown = MandateTestData.policyholderChange(version, FARM, "2026-11-15");
    unknown.put("mandateNumber", 1);
    assertThat(changePolicyholder(person, id, unknown).getResponse().getStatus()).isEqualTo(400);
  }

  /** No change before version 1 is closed, after archiving or on an old state (FR-001). */
  @Test
  @DisplayName("Version 1 offen, archiviert oder veralteter Stand → 409, nichts gespeichert")
  void conflicts() throws Exception {
    TrustedPerson person = loggedIn();
    String open = createMandate(person);
    assertThat(conflict(change(person, open, FARM, "2026-11-15"))).isEqualTo("FIRST_VERSION");
    assertThat(conflict(withdraw(person, open))).isEqualTo("NO_POLICYHOLDER_CHANGE");

    String id = createHandedOver(person, "2026-11-20");
    ObjectNode stale =
        MandateTestData.policyholderChange(versionOf(person, id) - 1, FARM, "2026-11-15");
    assertThat(conflict(changePolicyholder(person, id, stale))).isEqualTo("STALE_VERSION");

    storeDirectly(id, new Document("status", "ARCHIVED").append("termination", ended()));
    Document before = stored(id);
    assertThat(conflict(change(person, id, FARM, "2026-11-15"))).isEqualTo("ARCHIVED");
    assertThat(conflict(withdraw(person, id))).isEqualTo("ARCHIVED");
    assertThat(stored(id)).isEqualTo(before);
  }

  /**
   * Somebody else typed into the open version would count as the former holder with a foreign
   * account, so the change is refused until the name is back (SC-003).
   */
  @Test
  @DisplayName("Name in offener Version schon geändert → 409, nach dem Zurückstellen möglich")
  void editedName() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    openVersion(person, id);
    updateMandate(person, id, versionOf(person, id), MandateTestData.named("Nachfolger-Testhof"));

    assertThat(conflict(change(person, id, FARM, "2026-11-15"))).isEqualTo("POLICYHOLDER_EDITED");

    updateMandate(person, id, versionOf(person, id), MandateTestData.named(MandateTestData.NAME));
    MvcResult changed = change(person, id, FARM, "2026-11-15");
    assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);
    assertThat(
            JSON.readTree(body(changed))
                .path("policyholderChanges")
                .get(0)
                .path("previousPolicyholder")
                .asString())
        .isEqualTo(MandateTestData.NAME);
  }

  /** Changing the mandate afterwards keeps the change and its former holder (FR-006). */
  @Test
  @DisplayName("spätere Änderung am Mandat behält Wechsel und bisherigen Versicherungsnehmer")
  void updateKeepsChange() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, FARM, "2026-11-15");
    clock.advance(Duration.ofDays(1));
    TrustedPerson later = logInAgain(person);

    openVersion(later, id);
    updateMandate(later, id, versionOf(later, id), MandateTestData.named("Umbenannt-Testhof"));

    JsonNode after = mandate(later, id);
    assertThat(after.path("content").path("policyholder").path("lastName").asString())
        .isEqualTo("Umbenannt-Testhof");
    assertThat(after.path("policyholderChanges")).hasSize(1);
    assertThat(after.path("policyholderChanges").get(0).path("previousPolicyholder").asString())
        .isEqualTo(MandateTestData.NAME);
  }

  /** Every step counts as a change of the usage limit; a refused one does not (T-W10). */
  @Test
  @DisplayName("Tageszähler: Wechsel und Zurücknehmen zählen als Änderung")
  void usage() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    int before = used(person);
    change(person, id, FARM, "2026-11-30");
    assertThat(used(person)).isEqualTo(before);

    change(person, id, FARM, "2026-11-15");
    withdraw(person, id);

    assertThat(used(person)).isEqualTo(before + 2);
  }

  /**
   * Records a change based on the current version.
   *
   * @param person the owner
   * @param id the mandate
   * @param reason the reason
   * @param effectiveOn the transfer
   * @return the result
   * @throws Exception if a request fails
   */
  private MvcResult change(TrustedPerson person, String id, String reason, String effectiveOn)
      throws Exception {
    long version = stored(id).get("version", Number.class).longValue();
    return changePolicyholder(
        person, id, MandateTestData.policyholderChange(version, reason, effectiveOn));
  }

  /**
   * Withdraws the change of the open version.
   *
   * @param person the owner
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult withdraw(TrustedPerson person, String id) throws Exception {
    long version = stored(id).get("version", Number.class).longValue();
    return postJson(
        person,
        "/api/mandates/" + id + "/policyholder-change/withdrawal",
        "{\"version\":" + version + ",\"confirmed\":true}");
  }

  /**
   * The answer to a refused input.
   *
   * @param person the owner
   * @param id the mandate
   * @param body the input
   * @return the body of a 422
   * @throws Exception if the request fails
   */
  private String errors(TrustedPerson person, String id, ObjectNode body) throws Exception {
    MvcResult result = changePolicyholder(person, id, body);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    return body(result);
  }

  /**
   * The fields with an error.
   *
   * @param body the body of a 422
   * @return the names
   */
  private static List<String> errorFields(String body) {
    return JSON.readTree(body)
        .path("errors")
        .valueStream()
        .map(error -> error.path("field").asString())
        .toList();
  }

  /**
   * Reads a mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @return the answer
   * @throws Exception if the request fails
   */
  private JsonNode mandate(TrustedPerson person, String id) throws Exception {
    return JSON.readTree(body(get(person, "/api/mandates/" + id)));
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
   * The only field error.
   *
   * @param result the result
   * @return field and code of a 422
   * @throws Exception if the body cannot be read
   */
  private static String fieldError(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    JsonNode errors = JSON.readTree(body(result)).path("errors");
    assertThat(errors).hasSize(1);
    return errors.get(0).path("field").asString() + " " + errors.get(0).path("code").asString();
  }

  /**
   * A termination that ended last year.
   *
   * @return the stored termination
   */
  private static Document ended() {
    return new Document("kind", "ORDINARY")
        .append("endsOn", "2025-12-31")
        .append("receivedOn", "2025-03-01");
  }

  /**
   * The counted changes of a person.
   *
   * @param person the person
   * @return the sum of all counters
   */
  private int used(TrustedPerson person) {
    return mongo
        .getCollection("usage_limits")
        .find(
            new Document(
                "_id", new Document("$regex", "^" + person.id().value() + ":MANDATE_CHANGE:")))
        .into(new ArrayList<>())
        .stream()
        .mapToInt(counter -> counter.get("count", Number.class).intValue())
        .sum();
  }

  /**
   * The stored mandate.
   *
   * @param id the mandate
   * @return the document
   */
  private Document stored(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * The entries of an action with their values.
   *
   * @param id the mandate
   * @param action the action
   * @return the entries
   */
  private List<ChangeLogEntryValues> log(String id, ChangeAction action) {
    WrappedDataKey key = WrappedDataKey.of(stored(id).get("dataKey", Binary.class).getData());
    return changeLogValues.entries(id, key, clock.instant().plusSeconds(1)).stream()
        .filter(entry -> entry.action() == action)
        .toList();
  }
}
