package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Creation without insured sums and handover of the documents at the closing of version 1 (spec 033
 * US1, US2; plan T-H1 to T-H3, T-H6). Today is 2026-11-29.
 */
class MandateHandoverIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** The sums are not known at the creation; afterwards all nine are 0.00 (FR-002). */
  @Test
  @DisplayName("Anlage ohne Versicherungssummen: alle neun Summen und die Gesamtsumme 0,00")
  void createdWithoutSums() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult created = create(person, contentWithoutSums());

    assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(201);
    java.util.Map<String, String> sums = JsonPath.read(body(created), "$.content.insuredSums");
    assertThat(sums).hasSize(9);
    assertThat(sums.values()).containsOnly("0.00");
    assertThat((String) JsonPath.read(body(created), "$.totalSumNew")).isEqualTo("0.00");
  }

  /** A change without sums must not reset stored amounts, so it is refused (FR-002, T-H6). */
  @Test
  @DisplayName("Änderung ohne Versicherungssummen → REQUIRED, gespeicherte Beträge bleiben")
  void changeNeedsSums() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);

    MvcResult refused = change(person, id, contentWithoutSums());

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    List<String> codes = JsonPath.read(body(refused), "$.errors[*].code");
    assertThat(codes).containsOnly("REQUIRED");
    assertThat((String) JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.totalSumNew"))
        .isEqualTo("3400.00");
  }

  /** Neither creation nor change accept the handover (FR-005, T-H1). */
  @Test
  @DisplayName("Aushändigung in Anlage oder Änderung → 400")
  void notPartOfTheInput() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    ObjectNode content = JSON.valueToTree(MandateTestData.valid());
    content.put("documentsHandedOverOn", "2026-11-28");

    assertThat(create(person, content).getResponse().getStatus()).isEqualTo(400);
    assertThat(change(person, id, content).getResponse().getStatus()).isEqualTo(400);
    assertThat(handover(person, id)).isNull();
  }

  /** Nobody can declare a mandate as taken over to avoid the handover (FR-013, T-H8). */
  @Test
  @DisplayName("Kennzeichen „übernommen“ in Anlage oder Abschluss → 400")
  void takenOverNotAccepted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    ObjectNode content = JSON.valueToTree(MandateTestData.valid());
    content.put("takenOver", true);

    assertThat(create(person, content).getResponse().getStatus()).isEqualTo(400);
    assertThat(
            postJson(
                    person,
                    "/api/mandates/" + id + "/versions/open/close",
                    "{\"version\":0,\"takenOver\":true}")
                .getResponse()
                .getStatus())
        .isEqualTo(400);
  }

  /**
   * The handover is stored and logged with the closing, both limits included (FR-006, FR-007).
   *
   * @param handover the entered date
   */
  @ParameterizedTest
  @ValueSource(strings = {"2026-11-09", "2026-11-29"})
  @DisplayName("Abschluss von V1 speichert die Aushändigung: heute und genau 20 Tage zurück")
  void storedWithClosing(String handover) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);

    MvcResult closed = close(person, id, handover);

    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    assertThat((String) JsonPath.read(body(closed), "$.documentsHandedOverOn")).isEqualTo(handover);
    assertThat(handover(person, id)).isEqualTo(handover);
    assertThat((Integer) JsonPath.read(body(closed), "$.lastVersion.number")).isEqualTo(1);
    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "VERSION_CLOSED"))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.getList("fields", String.class))
        .contains("documentsHandedOverOn", "versionNumber");
  }

  /**
   * Without valid date nothing is closed and nothing stored (FR-006, FR-007, T-H2, T-H3).
   *
   * @param handover the entered date, or null to leave it out
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource({
    ",REQUIRED",
    "2026-11-31,FORMAT",
    "2026-11-30,DATE_RANGE",
    "2026-11-08,DATE_RANGE",
    "1899-12-31,DATE_RANGE"
  })
  @DisplayName("fehlt, kein Kalendertag, morgen oder 21 Tage zurück → 422, V1 bleibt offen")
  void refused(@Nullable String handover, String code) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);

    MvcResult refused = close(person, id, handover);

    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].field"))
        .isEqualTo("documentsHandedOverOn");
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo(code);
    String after = body(get(person, "/api/mandates/" + id));
    assertThat((Integer) JsonPath.read(after, "$.openVersion.number")).isEqualTo(1);
    assertThat((Integer) JsonPath.read(after, "$.version")).isZero();
    assertThat(handover(person, id)).isNull();
    assertThat(count("mandate_versions", new Document("mandateId", id))).isZero();
  }

  /** The period no longer starts at the creation; sums 5 to 7 may be 0.00 (FR-003, FR-007). */
  @Test
  @DisplayName("V1 ohne Beträge und lange nach der Anlage abschließbar, dann Widerspruch möglich")
  void longAfterCreation() throws Exception {
    TrustedPerson person = loggedIn();
    String id = JsonPath.read(body(create(person, contentWithoutSums())), "$.id");
    storeDirectly(
        id, new Document("createdAt", Date.from(clock.instant().minus(Duration.ofDays(300)))));

    MvcResult closed = close(person, id, "2026-11-20");

    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    assertThat((String) JsonPath.read(body(closed), "$.objectionPossibleUntil"))
        .isEqualTo("2026-12-10");
  }

  /** Later versions neither ask for the handover nor accept it (FR-008). */
  @Test
  @DisplayName("V2: mit Aushändigung NOT_ALLOWED, ohne abgeschlossen, das Datum bleibt")
  void laterVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    close(person, id, "2026-11-20");
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100.00");

    MvcResult refused = close(person, id, "2026-11-29");
    assertThat(refused.getResponse().getStatus()).isEqualTo(422);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].field"))
        .isEqualTo("documentsHandedOverOn");
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo("NOT_ALLOWED");
    assertThat(handover(person, id)).isEqualTo("2026-11-20");

    assertThat(close(person, id, null).getResponse().getStatus()).isEqualTo(200);
    assertThat(handover(person, id)).isEqualTo("2026-11-20");
  }

  /** The setting that applies on the day of the closing decides (FR-007, FR-010). */
  @Test
  @DisplayName("Einstellung ab heute 5 Tage: vor 6 Tagen abgewiesen, vor 5 Tagen gespeichert")
  void settingOfTheDay() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "handover_rules")
                .append("version", 1L)
                .append(
                    "periods",
                    List.of(
                        new Document("validFrom", "1900-01-01").append("days", 300),
                        new Document("validFrom", "2026-11-29").append("days", 5),
                        new Document("validFrom", "2026-11-30").append("days", 300)))
                .append("lastChangedAt", Date.from(clock.instant()))
                .append("lastChangedByName", "admin"));

    MvcResult refused = close(person, id, "2026-11-23");
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo("DATE_RANGE");
    assertThat(close(person, id, "2026-11-24").getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Closes the open version, valid from today from version 2 on.
   *
   * @param person the owner
   * @param id the mandate
   * @param handover the handover, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult close(TrustedPerson person, String id, @Nullable String handover)
      throws Exception {
    ObjectNode body =
        JSON.createObjectNode()
            .put("version", versionOf(person, id))
            .put("validFrom", "2026-11-29");
    if (handover != null) {
      body.put("documentsHandedOverOn", handover);
    }
    return postJson(person, "/api/mandates/" + id + "/versions/open/close", body.toString());
  }

  /**
   * The stored handover.
   *
   * @param person the owner
   * @param id the mandate
   * @return the date, or null
   * @throws Exception if the request fails
   */
  private @Nullable String handover(TrustedPerson person, String id) throws Exception {
    return JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.documentsHandedOverOn");
  }

  /**
   * The valid content without the insured sums.
   *
   * @return the content
   */
  private static ObjectNode contentWithoutSums() {
    ObjectNode content = JSON.valueToTree(MandateTestData.valid());
    content.remove("insuredSums");
    return content;
  }

  /**
   * Sends a creation.
   *
   * @param person the trusted person
   * @param content the content
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult create(TrustedPerson person, ObjectNode content) throws Exception {
    ObjectNode body =
        JSON.createObjectNode().put("creationRequestId", UUID.randomUUID().toString());
    body.set("content", content);
    return postJson(person, "/api/mandates", body.toString());
  }

  /**
   * Sends a change based on version 0.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param content the content
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(TrustedPerson person, String id, ObjectNode content) throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", 0);
    body.set("content", content);
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.put("/api/mandates/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body.toString()));
  }
}
