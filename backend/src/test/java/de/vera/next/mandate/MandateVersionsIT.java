package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Versions of the insurance certificate (spec 020 US1 to US5; tasks.md T009, T020, T024, T026,
 * T029; data-model.md: MandateVersion.validFrom, MandateVersion.kind, MandateDocument.openVersion,
 * MandateVersion.content).
 */
class MandateVersionsIT extends MandateIntegrationTest {

  private static final String DEAD_STOCK = "deadStock";

  /** Creation opens version 1; closing it locks the certificate (US1, FR-002, FR-003, FR-005). */
  @Test
  @DisplayName("Anlage öffnet V1; Abschluss sperrt Positionen; V1 gilt ab „gültig ab“ des Mandats")
  void firstVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String created = body(get(person, "/api/mandates/" + id));
    assertThat((Integer) JsonPath.read(created, "$.openVersion.number")).isEqualTo(1);
    assertThat(created).doesNotContain("lastVersion");

    String position = addGeneralPosition(person, id, 0, DEAD_STOCK, "100.00");
    String closed = body(closeVersion(person, id));

    assertThat(closed).doesNotContain("openVersion");
    assertThat((Integer) JsonPath.read(closed, "$.lastVersion.number")).isEqualTo(1);
    assertThat((String) JsonPath.read(closed, "$.lastVersion.validFrom")).isEqualTo("2026-01-01");
    assertThat((String) JsonPath.read(closed, "$.lastVersion.kind")).isEqualTo("NEW");
    long version = versionOf(person, id);
    MvcResult locked =
        postJson(
            person,
            "/api/mandates/" + id + "/positions",
            "{\"version\":"
                + version
                + ",\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"deadStock\","
                + "\"title\":\"Neu\",\"amount\":\"5.00\",\"quantity\":\"1\"}}");
    assertThat(locked.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(locked)).contains("VERSION_NOT_OPEN");
    MvcResult removal =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.delete("/api/mandates/" + id + "/positions/" + position)
                    .param("version", Long.toString(version)));
    assertThat(removal.getResponse().getStatus()).isEqualTo(409);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);
  }

  /** Opening, closing rules and discarding (US1, FR-005, FR-017, FR-019). */
  @Test
  @DisplayName("V2: nur eine offen, ohne Änderung kein Abschluss, „gültig ab“ geprüft, verwerfen")
  void laterVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String position = addGeneralPosition(person, id, 0, DEAD_STOCK, "100.00");
    closeVersion(person, id);

    openVersion(person, id);
    MvcResult twice =
        postJson(person, "/api/mandates/" + id + "/versions", versionBody(person, id));
    assertThat(twice.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(twice)).contains("VERSION_ALREADY_OPEN");
    MvcResult unchanged = close(person, id, "2026-11-29");
    assertThat(unchanged.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unchanged)).contains("NO_CHANGES");

    removePosition(person, id, position, versionOf(person, id));
    assertThat(close(person, id, "2026-11-28").getResponse().getStatus()).isEqualTo(422);
    MvcResult tooLate = close(person, id, "2027-11-30");
    assertThat(tooLate.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(tooLate)).contains("DATE_RANGE");
    String closed = body(close(person, id, "2027-11-29"));
    assertThat((Integer) JsonPath.read(closed, "$.lastVersion.number")).isEqualTo(2);
    assertThat((String) JsonPath.read(closed, "$.lastVersion.kind")).isEqualTo("DECREASE");

    openVersion(person, id);
    addPosition(person, id, "300.00");
    MvcResult discarded =
        postJson(person, "/api/mandates/" + id + "/versions/open/discard", versionBody(person, id));
    assertThat(discarded.getResponse().getStatus()).isEqualTo(200);
    List<Object> positions = JsonPath.read(body(discarded), "$.positions");
    assertThat(positions).isEmpty();
    assertThat(body(discarded)).doesNotContain("openVersion");
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(2);
  }

  /** Version 1 cannot be discarded; a foreign mandate does not exist (FR-017, FR-022). */
  @Test
  @DisplayName("V1 nicht verwerfbar; fremdes Mandat 404")
  void firstVersionAndForeign() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    MvcResult first =
        postJson(person, "/api/mandates/" + id + "/versions/open/discard", versionBody(person, id));
    assertThat(first.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(first)).contains("FIRST_VERSION");

    TrustedPerson other = loggedIn();
    assertThat(get(other, "/api/mandates/" + id + "/versions").getResponse().getStatus())
        .isEqualTo(404);
    assertThat(
            postJson(other, "/api/mandates/" + id + "/versions/open/close", "{\"version\":0}")
                .getResponse()
                .getStatus())
        .isEqualTo(404);
  }

  /**
   * Master data change without version; the snapshot keeps them as at closing; the certificate
   * fields need an open version (US2, FR-003, FR-004).
   */
  @Test
  @DisplayName("Stammdaten ohne Version; Versicherungsschein-Felder und „gültig ab“ gesperrt")
  void masterData() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);

    MandateInput moved = withAddressAndName("Neuer Weg", MandateTestData.NAME);
    updateMandate(person, id, versionOf(person, id), moved);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);
    String first = body(get(person, "/api/mandates/" + id + "/versions/1"));
    assertThat((String) JsonPath.read(first, "$.content.address.street")).isEqualTo("Musterweg");
    // 032 FR-004: the preview on the page of a version names the mandate.
    int number = JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.mandateNumber");
    assertThat((int) JsonPath.read(first, "$.mandateNumber")).isEqualTo(number);

    MvcResult renamed =
        put(person, id, versionOf(person, id), withAddressAndName("Neuer Weg", "Hof Neu"));
    assertThat(renamed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(renamed)).contains("policyholder.lastName").contains("VERSION_NOT_OPEN");
    // 028 FR-022: company and first name are locked as the last name.
    MvcResult company =
        put(person, id, versionOf(person, id), withNames(moved, "Huber GbR", "Hans"));
    assertThat(company.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(company))
        .contains("policyholder.company", "policyholder.firstName", "VERSION_NOT_OPEN")
        .doesNotContain("Huber GbR");
    MandateInput later = withValidFrom(moved, "2026-02-01");
    MvcResult validFrom = put(person, id, versionOf(person, id), later);
    assertThat(validFrom.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(validFrom)).contains("validFrom");

    openVersion(person, id);
    updateMandate(person, id, versionOf(person, id), withAddressAndName("Dritter Weg", "Hof Neu"));
    close(person, id, "2026-11-29");
    String second = body(get(person, "/api/mandates/" + id + "/versions/2"));
    assertThat((String) JsonPath.read(second, "$.content.address.street")).isEqualTo("Dritter Weg");
    assertThat((String) JsonPath.read(second, "$.content.policyholder.lastName"))
        .isEqualTo("Hof Neu");
    assertThat((String) JsonPath.read(second, "$.version.kind")).isEqualTo("DATA_CHANGE");
  }

  /** Example of issue #54: history per position over three versions (US3, FR-008, SC-001). */
  @Test
  @DisplayName("Beispiel aus #54: Historie je Position, Liste mit Zusammenfassungen")
  void historyOfExample54() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String pos1 = addPosition(person, id, "100.00");
    String pos2 = addPosition(person, id, "200.00");
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, pos1, versionOf(person, id));
    String pos5 = addPosition(person, id, "500.00");
    // Created and removed in the same version: in no history (FR-007).
    String temp = addPosition(person, id, "1.00");
    removePosition(person, id, temp, versionOf(person, id));
    close(person, id, "2026-11-29");
    openVersion(person, id);
    removePosition(person, id, pos5, versionOf(person, id));
    close(person, id, "2026-11-30");

    String history = body(get(person, "/api/mandates/" + id + "/history"));
    assertThat(changes(history, pos1)).containsExactly("1:ADDED", "2:REMOVED");
    assertThat(changes(history, pos2)).containsExactly("1:ADDED");
    assertThat(changes(history, pos5)).containsExactly("2:ADDED", "3:REMOVED");
    assertThat(changes(history, temp)).isEmpty();
    String list = body(get(person, "/api/mandates/" + id + "/versions"));
    List<Integer> numbers = JsonPath.read(list, "$.items[*].number");
    assertThat(numbers).containsExactly(1, 2, 3);
    List<String> kinds = JsonPath.read(list, "$.items[*].kind");
    assertThat(kinds).containsExactly("NEW", "INCREASE", "DECREASE");
    assertThat(count("change_log", new Document("action", "VERSION_CLOSED"))).isEqualTo(3);
    assertThat(count("change_log", new Document("action", "VERSION_OPENED"))).isEqualTo(2);
  }

  /** Reset of a changed, a new and a removed position (US4, FR-010). */
  @Test
  @DisplayName("Zurücksetzen: neu entfernt, entfernt wiederhergestellt, unverändert abgewiesen")
  void reset() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String kept = addPosition(person, id, "100.00");
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, kept, versionOf(person, id));
    String added = addPosition(person, id, "50.00");

    String preview = body(get(person, "/api/mandates/" + id));
    List<String> previewChanges =
        JsonPath.read(preview, "$.openVersion.preview.positions[*].change");
    assertThat(previewChanges).containsExactlyInAnyOrder("ADDED", "REMOVED");

    assertThat(reset(person, id, "POSITION", kept).getResponse().getStatus()).isEqualTo(200);
    assertThat(reset(person, id, "POSITION", added).getResponse().getStatus()).isEqualTo(200);
    String after = body(get(person, "/api/mandates/" + id));
    List<String> ids = JsonPath.read(after, "$.positions[*].id");
    assertThat(ids).containsExactly(kept);
    List<Object> none = JsonPath.read(after, "$.openVersion.preview.positions");
    assertThat(none).isEmpty();
    MvcResult unchanged = reset(person, id, "POSITION", kept);
    assertThat(unchanged.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unchanged)).contains("NOT_CHANGED");
    assertThat(count("change_log", new Document("action", "VERSION_ITEM_RESET"))).isEqualTo(2);
  }

  /** A closed version stays as it was, also in the database (FR-006, SC-002). */
  @Test
  @DisplayName("abgeschlossene Version bleibt unverändert")
  void closedVersionUnchanged() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addPosition(person, id, "100.00");
    closeVersion(person, id);
    Document before =
        mongo.getCollection("mandate_versions").find(new Document("mandateId", id)).first();
    openVersion(person, id);
    addPosition(person, id, "200.00");
    close(person, id, "2026-11-29");
    Document after =
        mongo
            .getCollection("mandate_versions")
            .find(new Document("mandateId", id).append("number", 1))
            .first();
    assertThat(after).isEqualTo(before);
  }

  /** Deleted as erroneous, a mandate takes its closed versions along (FR-014). */
  @Test
  @DisplayName("Löschung als Fehlanlage entfernt auch die Versionen")
  void erroneousDeletionRemovesVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isEqualTo(1);

    MvcResult deleted =
        postJson(
            person,
            "/api/mandates/" + id + "/deletion",
            "{\"version\":" + versionOf(person, id) + ",\"confirmed\":true}");

    assertThat(deleted.getResponse().getStatus()).isEqualTo(204);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
    assertThat(count("mandate_version_documents", new Document("mandateId", id))).isZero();
  }

  /**
   * A limit of the clearance costs lowered after version 1 does not block master data (code review
   * 2026-12-22; FR-004).
   */
  @Test
  @DisplayName("gesenkter Höchstanteil blockiert Stammdaten ohne offene Version nicht")
  void loweredLimitKeepsMasterDataChangeable() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "sum_limits")
                .append("version", 1L)
                .append("clearanceMaxPercent", "1")
                .append("harvestClearanceMinPercent", "7.5")
                .append("harvestClearanceMaxPercent", "30"));

    MvcResult moved =
        put(
            person,
            id,
            versionOf(person, id),
            withAddressAndName("Neuer Weg", MandateTestData.NAME));

    assertThat(moved.getResponse().getStatus()).as(body(moved)).isEqualTo(200);
  }

  /** A mandate from before the versioning is opened only after version 1 exists (R8). */
  @Test
  @DisplayName("Bestandsmandat ohne Version: Öffnen erst nach dem Startschritt")
  void legacyMandateOpensAfterBootstrap() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id), new Document("$unset", new Document("openVersion", "")));

    MvcResult early =
        postJson(person, "/api/mandates/" + id + "/versions", versionBody(person, id));

    assertThat(early.getResponse().getStatus()).isEqualTo(409);
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
  }

  /** Discarding takes the photo of a position of the version along (010 FR-031, code review). */
  @Test
  @DisplayName("Verwerfen entfernt das Foto einer Position der Version")
  void discardRemovesPhotos() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    openVersion(person, id);
    String position = addPosition(person, id, "50.00");
    MvcResult uploaded =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put(
                        "/api/mandates/" + id + "/positions/" + position + "/photo")
                    .param("version", Long.toString(versionOf(person, id)))
                    .contentType(MediaType.IMAGE_JPEG)
                    .content(jpeg()));
    assertThat(uploaded.getResponse().getStatus()).as(body(uploaded)).isEqualTo(200);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);

    MvcResult discarded =
        postJson(person, "/api/mandates/" + id + "/versions/open/discard", versionBody(person, id));

    assertThat(discarded.getResponse().getStatus()).isEqualTo(200);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isZero();
  }

  /** List and export take totals and kind from the encrypted summary (FR-021, code review). */
  @Test
  @DisplayName(
      "Liste zeigt Summen aus der verschlüsselten Zusammenfassung, nicht aus Klartextfeldern")
  void totalsFromSummary() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addPosition(person, id, "100.00");
    closeVersion(person, id);
    try (com.mongodb.client.MongoClient admin =
        de.vera.next.support.MongoTestSupport.openAdministratorClientWithUuids()) {
      admin
          .getDatabase(de.vera.next.support.MongoTestSupport.DATABASE)
          .getCollection("mandate_versions")
          .updateOne(
              new Document("mandateId", id),
              new Document(
                  "$set",
                  new Document(
                          "totalSumNew",
                          new org.bson.types.Decimal128(new java.math.BigDecimal("1.00")))
                      .append("kind", "DECREASE")));
    }

    String list = body(get(person, "/api/mandates/" + id + "/versions"));

    assertThat((String) JsonPath.read(list, "$.items[0].totalSumNew")).isEqualTo("3500.00");
    assertThat((String) JsonPath.read(list, "$.items[0].kind")).isEqualTo("NEW");
  }

  /**
   * A small JPEG.
   *
   * @return the bytes
   * @throws Exception if writing fails
   */
  private static byte[] jpeg() throws Exception {
    java.awt.image.BufferedImage image =
        new java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB);
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(image, "jpeg", out);
    return out.toByteArray();
  }

  /**
   * Adds a position and returns its new ID.
   *
   * @param person the owner
   * @param id the mandate
   * @param amount the amount
   * @return the ID
   * @throws Exception if a request fails
   */
  private String addPosition(TrustedPerson person, String id, String amount) throws Exception {
    List<String> before =
        JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.positions[*].id");
    addGeneralPosition(person, id, versionOf(person, id), DEAD_STOCK, amount);
    List<String> after =
        JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.positions[*].id");
    return after.stream()
        .filter(candidate -> !before.contains(candidate))
        .findFirst()
        .orElseThrow();
  }

  /**
   * Closes the open version.
   *
   * @param person the owner
   * @param id the mandate
   * @param validFrom the valid-from date
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult close(TrustedPerson person, String id, String validFrom) throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":" + versionOf(person, id) + ",\"validFrom\":\"" + validFrom + "\"}");
  }

  /**
   * Resets an element of the open version.
   *
   * @param person the owner
   * @param id the mandate
   * @param kind the kind
   * @param itemId the element
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult reset(TrustedPerson person, String id, String kind, String itemId)
      throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/reset",
        "{\"version\":"
            + versionOf(person, id)
            + ",\"kind\":\""
            + kind
            + "\",\"itemId\":\""
            + itemId
            + "\"}");
  }

  /**
   * A body with the current version of the mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @return the JSON
   * @throws Exception if the request fails
   */
  private String versionBody(TrustedPerson person, String id) throws Exception {
    return "{\"version\":" + versionOf(person, id) + "}";
  }

  /**
   * Changes the mandate without checking the answer.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version
   * @param input the content
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult put(TrustedPerson person, String id, long version, MandateInput input)
      throws Exception {
    tools.jackson.databind.json.JsonMapper json =
        tools.jackson.databind.json.JsonMapper.builder().build();
    tools.jackson.databind.node.ObjectNode body = json.createObjectNode();
    body.put("version", version);
    body.set("content", json.valueToTree(input));
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.put("/api/mandates/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(MandateTestData.json(body)));
  }

  /**
   * The events of an element in the history as „number:change“.
   *
   * @param history the history as JSON
   * @param itemId the element
   * @return the events
   */
  private static List<String> changes(String history, String itemId) {
    List<Integer> numbers =
        JsonPath.read(history, "$.items[?(@.id=='" + itemId + "')].events[*].versionNumber");
    List<String> kinds =
        JsonPath.read(history, "$.items[?(@.id=='" + itemId + "')].events[*].change");
    List<String> joined = new java.util.ArrayList<>();
    for (int i = 0; i < numbers.size(); i++) {
      joined.add(numbers.get(i) + ":" + kinds.get(i));
    }
    return joined;
  }

  /**
   * An input with company and first name added.
   *
   * @param v the input
   * @param company the company
   * @param firstName the first name
   * @return the changed input
   */
  private static MandateInput withNames(MandateInput v, String company, String firstName) {
    return new MandateInput(
        new PolicyholderInput(
            company, firstName, v.policyholder().lastName(), v.policyholder().contact()),
        v.address(),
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

  /**
   * The valid input with another street and name.
   *
   * @param street the street
   * @param name the name
   * @return the input
   */
  private static MandateInput withAddressAndName(String street, String name) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        new PolicyholderInput(null, null, name, v.policyholder().contact()),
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

  /**
   * An input with another valid-from date.
   *
   * @param v the input
   * @param validFrom the date
   * @return the input
   */
  private static MandateInput withValidFrom(MandateInput v, String validFrom) {
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        validFrom,
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }
}
