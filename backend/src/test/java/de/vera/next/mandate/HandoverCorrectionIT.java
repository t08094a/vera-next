package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.util.AopTestUtils.getUltimateTargetObject;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeLogEntryValues;
import de.vera.next.audit.ChangeLogExport;
import de.vera.next.audit.FieldChange;
import de.vera.next.protection.WrappedDataKey;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Correction of the handover of the documents after version 1 was closed (spec 039 US1, US2; plan
 * T-B1 to T-B8). Today is 2026-11-29; with the default of 20 days the dates 2026-11-09 to
 * 2026-11-29 are allowed for a version 1 closed today.
 */
class HandoverCorrectionIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** An invented reason. */
  private static final String REASON = "Zahlendreher\nbeim Eintragen";

  @MockitoSpyBean private ChangeLog changeLog;
  @Autowired private ChangeLogExport changeLogValues;

  /** The dialog gets the range, today and the length of the objection period (FR-004). */
  @Test
  @DisplayName("Zeitraum: Tag des Abschlusses von V1 und 20 Tage davor, heute, 20 Tage Frist")
  void range() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    clock.advance(Duration.ofDays(3));
    TrustedPerson later = logInAgain(person);

    MvcResult range = get(later, path(id));

    assertThat(range.getResponse().getStatus()).as(body(range)).isEqualTo(200);
    assertThat(JSON.readTree(body(range)))
        .isEqualTo(
            JSON.createObjectNode()
                .put("earliest", "2026-11-09")
                .put("latest", "2026-11-29")
                .put("today", "2026-12-02")
                .put("objectionPeriodDays", 20));
  }

  /**
   * Both limits are included; only date, version and time change, and the entry is recognisable as
   * correction with all its parts (FR-002, FR-006, SC-002).
   *
   * @param corrected the new date
   */
  @ParameterizedTest
  @ValueSource(strings = {"2026-11-09", "2026-11-29"})
  @DisplayName("gültiges Datum mit Begründung: gespeichert und als Berichtigung protokolliert")
  void corrects(String corrected) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    Document before = stored(id);

    MvcResult result = correct(person, id, corrected, "  " + REASON + " ");

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat((String) JsonPath.read(body(result), "$.documentsHandedOverOn"))
        .isEqualTo(corrected);
    assertThat((Integer) JsonPath.read(body(result), "$.version")).isEqualTo(2);
    assertOnlyDateChanged(before, stored(id), corrected);
    ChangeLogEntryValues entry = corrections(id).getFirst();
    assertThat(entry.changes())
        .containsExactly(
            new FieldChange("documentsHandedOverOn", "2026-11-20", corrected),
            new FieldChange("documentsHandoverReason", null, REASON));
    assertThat(entry.occurredAt()).isEqualTo(clock.instant());
    Document raw = logged(id);
    assertThat(raw.get("actorId")).isEqualTo(person.id().value());
    // The time of the entry is the only date in clear text.
    raw.remove("occurredAt");
    assertThat(raw.toJson()).doesNotContain(corrected).doesNotContain("Zahlendreher");
  }

  /**
   * A refused correction stores nothing; the security event names the field, never the value
   * (FR-005, FR-007).
   *
   * @param date the entered date, or null to leave it out
   * @param reason the entered reason, or null to leave it out
   * @param field the expected field
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource({
    ",Tippfehler,documentsHandedOverOn,REQUIRED",
    "2026-11-31,Tippfehler,documentsHandedOverOn,FORMAT",
    "2026-11-30,Tippfehler,documentsHandedOverOn,DATE_RANGE",
    "2026-11-08,Tippfehler,documentsHandedOverOn,DATE_RANGE",
    "2026-11-20,Tippfehler,documentsHandedOverOn,NOT_CHANGED",
    "2026-11-21,,reason,REQUIRED",
    "2026-11-21,'   ',reason,REQUIRED",
    "2026-11-21,Tipp\u0007fehler,reason,INVALID_CHARACTERS"
  })
  @DisplayName("ungültige Angaben → 422 am Feld, nichts gespeichert, Ereignis ohne Werte")
  void refused(@Nullable String date, @Nullable String reason, String field, String code)
      throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    Document before = stored(id);

    MvcResult refused = correct(person, id, date, reason);

    assertThat(refused.getResponse().getStatus()).as(body(refused)).isEqualTo(422);
    assertThat((List<?>) JsonPath.read(body(refused), "$.errors")).hasSize(1);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].field")).isEqualTo(field);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo(code);
    assertThat(stored(id)).isEqualTo(before);
    assertThat(corrections(id)).isEmpty();
    Document event =
        mongo.getCollection("security_events").find(new Document("type", "INPUT_REJECTED")).first();
    assertThat(event).isNotNull();
    event.remove("occurredAt");
    assertThat(event.toJson()).doesNotContain("Tipp").doesNotContain("2026-11-2");
  }

  /** Wrong date and wrong reason are reported together; 500 characters are the most (FR-003). */
  @Test
  @DisplayName("Begründung: 500 Zeichen erlaubt, 501 → LENGTH, zusammen mit dem Datum gemeldet")
  void reasonLength() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");

    MvcResult both = correct(person, id, "2026-11-30", "ä".repeat(501));

    assertThat(JsonPath.<List<String>>read(body(both), "$.errors[*].code"))
        .containsExactly("DATE_RANGE", "LENGTH");
    assertThat(correct(person, id, "2026-11-21", "ä".repeat(500)).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * Without the explicit confirmation, or with other fields, nothing changes (FR-003).
   *
   * @param extra the part of the body that differs
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "\"version\":1",
        "\"version\":1,\"confirmed\":false",
        "\"version\":-1,\"confirmed\":true",
        "\"confirmed\":true",
        "\"version\":1,\"confirmed\":true,\"earliest\":\"1900-01-01\""
      })
  @DisplayName("ohne Bestätigung, ohne Version oder mit unbekanntem Feld → 400")
  void malformed(String extra) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");

    MvcResult refused =
        postJson(
            person,
            path(id),
            "{" + extra + ",\"documentsHandedOverOn\":\"2026-11-21\",\"reason\":\"Tippfehler\"}");

    assertThat(refused.getResponse().getStatus()).isEqualTo(400);
    assertThat(handover(person, id)).isEqualTo("2026-11-20");
  }

  /** The second of two windows is refused as outdated (Edge Cases, T-B6). */
  @Test
  @DisplayName("zwei Fenster: die zweite Berichtigung ist veraltet")
  void stale() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    assertThat(correct(person, id, "2026-11-21", REASON).getResponse().getStatus()).isEqualTo(200);

    MvcResult second = correct(person, id, 1, "2026-11-22", REASON);

    assertThat(conflict(second)).isEqualTo("STALE_VERSION");
    assertThat(handover(person, id)).isEqualTo("2026-11-21");
  }

  /** Date and entry are stored together or not at all (FR-006, T-B6). */
  @Test
  @DisplayName("scheitert das Protokoll, bleibt das alte Datum, und nichts wird gezählt")
  void atomic() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    ChangeLog target = getUltimateTargetObject(changeLog);
    Document before = stored(id);
    List<Document> countedBefore = counters();

    doThrow(new IllegalStateException("injected")).when(target).record(any());
    MvcResult failed = correct(person, id, 1, "2026-11-21", REASON);
    reset(target);

    assertThat(failed.getResponse().getStatus()).isEqualTo(500);
    assertThat(stored(id)).isEqualTo(before);
    assertThat(corrections(id)).isEmpty();
    assertThat(counters()).isEqualTo(countedBefore);
  }

  /** The day of the closing counts, not today, and the setting valid on that day (FR-002). */
  @Test
  @DisplayName("lange nach dem Abschluss: Zeitraum und Höchstzahl vom Tag des Abschlusses")
  void longAfterClosing() throws Exception {
    TrustedPerson first = loggedIn();
    String id = createHandedOver(first, "2026-11-20");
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
    clock.advance(Duration.ofDays(200));
    TrustedPerson person = logInAgain(first);

    assertThat(errorCode(correct(person, id, "2026-11-23", REASON))).isEqualTo("DATE_RANGE");
    assertThat(errorCode(correct(person, id, "2026-11-30", REASON))).isEqualTo("DATE_RANGE");
    assertThat((String) JsonPath.read(body(get(person, path(id))), "$.earliest"))
        .isEqualTo("2026-11-24");
    assertThat(correct(person, id, "2026-11-24", REASON).getResponse().getStatus()).isEqualTo(200);
  }

  /** The day is the calendar day in Berlin: closed at 23:30, already tomorrow by 00:30. */
  @Test
  @DisplayName("Abschluss kurz vor Mitternacht zählt für diesen Tag in Berlin")
  void closedBeforeMidnight() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2026, 11, 29, 0, 30));
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");

    MvcResult range = get(person, path(id));

    // 00:30 in Berlin is still 28 November in UTC.
    assertThat((String) JsonPath.read(body(range), "$.latest")).isEqualTo("2026-11-29");
  }

  /** Every correction is recorded; the open version stays untouched (Edge Cases). */
  @Test
  @DisplayName("mehrfach bei offener Version 2; Verwerfen stellt das alte Datum nicht wieder her")
  void severalWithOpenVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    openVersion(person, id);

    assertThat(correct(person, id, "2026-11-21", REASON).getResponse().getStatus()).isEqualTo(200);
    clock.advance(Duration.ofMinutes(1));
    MvcResult second = correct(person, id, "2026-11-22", "Doch der 22.");

    assertThat((Integer) JsonPath.read(body(second), "$.openVersion.number")).isEqualTo(2);
    assertThat(corrections(id))
        .extracting(entry -> entry.changes().getFirst().newValue())
        .containsExactly("2026-11-21", "2026-11-22");
    MvcResult discarded =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/discard",
            "{\"version\":" + versionOf(person, id) + "}");
    assertThat(discarded.getResponse().getStatus()).isEqualTo(200);
    assertThat(handover(person, id)).isEqualTo("2026-11-22");
  }

  /** A correction counts towards the 20 changes of a day (FR-015). */
  @Test
  @DisplayName("nach 20 Änderungen des Tages → 429, Datum bleibt")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    MvcResult last = correct(person, id, "2026-11-21", REASON);
    for (int day = 0; last.getResponse().getStatus() == 200 && day < 30; day++) {
      last = correct(person, id, day % 2 == 0 ? "2026-11-22" : "2026-11-21", REASON);
    }

    assertThat(last.getResponse().getStatus()).isEqualTo(429);
    // The closing of version 1 was the first of the 20 changes.
    assertThat(corrections(id)).hasSize(19);
  }

  /** The objection works with the corrected date only (FR-008, SC-003). */
  @Test
  @DisplayName("Widerspruch: vor der Berichtigung zu spät, danach möglich")
  void objectionPossibleAgain() throws Exception {
    TrustedPerson first = loggedIn();
    String id = createHandedOver(first, "2026-11-09");
    clock.advance(Duration.ofDays(10));
    TrustedPerson person = logInAgain(first);
    assertThat(conflict(object(person, id, "2026-12-08"))).isEqualTo("OBJECTION_NOT_POSSIBLE");

    MvcResult corrected = correct(person, id, "2026-11-28", REASON);

    assertThat((String) JsonPath.read(body(corrected), "$.objectionPossibleUntil"))
        .isEqualTo("2026-12-18");
    assertThat(errorCode(object(person, id, "2026-11-27"))).isEqualTo("DATE_RANGE");
    assertThat(object(person, id, "2026-12-08").getResponse().getStatus()).isEqualTo(204);
    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "OBJECTED"))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.get("details", Document.class))
        .containsEntry("documentsHandedOverOn", "2026-11-28");
  }

  /** An earlier date can end the period at once (FR-008, SC-003). */
  @Test
  @DisplayName("Widerspruch: mit früherem Datum nicht mehr möglich")
  void objectionNoLongerPossible() throws Exception {
    TrustedPerson first = loggedIn();
    String id = createHandedOver(first, "2026-11-28");
    clock.advance(Duration.ofDays(5));
    TrustedPerson person = logInAgain(first);

    MvcResult corrected = correct(person, id, "2026-11-13", REASON);

    assertThat((String) JsonPath.read(body(corrected), "$.objectionPossibleUntil")).isNull();
    assertThat(conflict(object(person, id, "2026-11-25"))).isEqualTo("OBJECTION_NOT_POSSIBLE");
  }

  /**
   * A terminated or archived mandate is corrected too, and nothing else about it changes (FR-009,
   * T-B5).
   *
   * @param status the stored status
   * @param endsOn the end of the contract
   */
  @ParameterizedTest
  @CsvSource({"ACTIVE,2026-12-31", "ACTIVE,2025-12-31", "ARCHIVED,2025-12-31"})
  @DisplayName("gekündigt, beendet und archiviert: berichtigt, sonst unverändert, kein Widerspruch")
  void terminatedAndArchived(String status, String endsOn) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    storeDirectly(id, new Document("status", status).append("termination", termination(endsOn)));
    Document before = stored(id);

    MvcResult result = correct(person, id, "2026-11-21", REASON);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertOnlyDateChanged(before, stored(id), "2026-11-21");
    assertThat((String) JsonPath.read(body(result), "$.objectionPossibleUntil")).isNull();
    assertThat(corrections(id)).hasSize(1);
    boolean archived = !endsOn.startsWith("2026");
    assertThat((String) JsonPath.read(body(result), "$.status"))
        .isEqualTo(archived ? "ARCHIVED" : "ACTIVE");
    assertThat(conflict(object(person, id, 2, "2026-11-25")))
        .isEqualTo(archived ? "ARCHIVED" : "TERMINATED");
  }

  /** Without stored date there is nothing to correct (FR-010, T-B4). */
  @Test
  @DisplayName("Version 1 offen, ohne Datum abgeschlossen oder reduziert → nicht berichtigbar")
  void withoutDate() throws Exception {
    TrustedPerson person = loggedIn();
    String open = createMandate(person);
    String openWithOldDate = createMandate(person);
    storeDirectly(openWithOldDate, new Document("documentsHandedOverOn", "2026-11-20"));
    // As version 1 of a mandate taken over from the old system closes (033 FR-013).
    String takenOver = createHandedOver(person, "2026-11-20");
    removeDate(takenOver);
    String reduced = createHandedOver(person, "2026-11-20");
    removeDate(reduced);
    storeDirectly(
        reduced,
        new Document("status", "ARCHIVED")
            .append("termination", termination("2022-12-31"))
            .append("retention", new Document("reducedAt", Date.from(clock.instant()))));

    for (String id : List.of(open, openWithOldDate, takenOver, reduced)) {
      Document before = stored(id);
      assertThat(conflict(get(person, path(id)))).isEqualTo("HANDOVER_NOT_CORRECTABLE");
      assertThat(conflict(correct(person, id, "2026-11-21", REASON)))
          .isEqualTo("HANDOVER_NOT_CORRECTABLE");
      assertThat(stored(id)).isEqualTo(before);
      assertThat(corrections(id)).isEmpty();
    }
  }

  /**
   * The handover to a new policyholder is corrected like the first one, at a terminated mandate
   * too; the first one, all versions and the objection stay (039 FR-014, 042 FR-010).
   */
  @Test
  @DisplayName("Aushändigung eines Wechsels: Zeitraum der eigenen Version, erstes Datum bleibt")
  void handoverOfPolicyholderChange() throws Exception {
    TrustedPerson first = loggedIn();
    String id = createHandedOver(first, "2026-11-20");
    clock.advance(Duration.ofDays(3));
    TrustedPerson person = logInAgain(first);
    transfer(person, id, "INHERITANCE", "2026-11-25");
    storeDirectly(id, new Document("termination", termination("2026-12-31")));

    MvcResult range = get(person, path(id) + "?versionNumber=2");
    assertThat(JSON.readTree(body(range)).path("earliest").asString()).isEqualTo("2026-11-12");
    assertThat(JSON.readTree(body(range)).path("latest").asString()).isEqualTo("2026-12-02");
    assertThat(errorCode(correctChange(person, id, 2, "2026-11-11"))).isEqualTo("DATE_RANGE");
    assertThat(errorCode(correctChange(person, id, 2, "2026-12-02"))).isEqualTo("NOT_CHANGED");
    assertThat(conflict(correctChange(person, id, 3, "2026-12-01")))
        .isEqualTo("HANDOVER_NOT_CORRECTABLE");
    MvcResult corrected = correctChange(person, id, 2, "2026-12-01");

    assertThat(corrected.getResponse().getStatus()).as(body(corrected)).isEqualTo(200);
    assertThat(
            (String)
                JsonPath.read(body(corrected), "$.policyholderChanges[0].documentsHandedOverOn"))
        .isEqualTo("2026-12-01");
    assertThat((String) JsonPath.read(body(corrected), "$.documentsHandedOverOn"))
        .isEqualTo("2026-11-20");
    assertThat(corrections(id).getFirst().changes())
        .containsExactly(
            new FieldChange("versionNumber", null, "2"),
            new FieldChange("policyholderChange.documentsHandedOverOn", "2026-12-02", "2026-12-01"),
            new FieldChange("documentsHandoverReason", null, REASON));
    assertThat(get(person, path(id) + "?versionNumber=0").getResponse().getStatus()).isEqualTo(400);
  }

  /** The handover of an archived mandate with a change is corrected too (042 FR-010). */
  @Test
  @DisplayName("Aushändigung eines Wechsels am archivierten Mandat berichtigen")
  void handoverOfPolicyholderChangeArchived() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    transfer(person, id, "FARM_TRANSFER", "2026-11-25");
    storeDirectly(
        id, new Document("status", "ARCHIVED").append("termination", termination("2025-12-31")));

    MvcResult corrected = correctChange(person, id, 2, "2026-11-27");

    assertThat(corrected.getResponse().getStatus()).as(body(corrected)).isEqualTo(200);
    assertThat((String) JsonPath.read(body(corrected), "$.status")).isEqualTo("ARCHIVED");
  }

  /** A mandate with restricted processing looks like a missing one (004 FR-010). */
  @Test
  @DisplayName("in der Verarbeitung eingeschränkt → wie nicht vorhanden")
  void restricted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    storeDirectly(
        id,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    Document before = stored(id);

    assertThat(get(person, path(id)).getResponse().getStatus()).isEqualTo(404);
    assertThat(correct(person, id, 1, "2026-11-21", REASON).getResponse().getStatus())
        .isEqualTo(404);
    assertThat(stored(id)).isEqualTo(before);
  }

  /**
   * Path of both operations.
   *
   * @param id the mandate
   * @return the path
   */
  private static String path(String id) {
    return "/api/mandates/" + id + "/handover/correction";
  }

  /**
   * Corrects based on the stored version.
   *
   * @param person the owner
   * @param id the mandate
   * @param date the date, or null to leave it out
   * @param reason the reason, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult correct(
      TrustedPerson person, String id, @Nullable String date, @Nullable String reason)
      throws Exception {
    return correct(person, id, stored(id).get("version", Number.class).longValue(), date, reason);
  }

  /**
   * Corrects with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version the correction is based on
   * @param date the date, or null to leave it out
   * @param reason the reason, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult correct(
      TrustedPerson person, String id, long version, @Nullable String date, @Nullable String reason)
      throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", version).put("confirmed", true);
    if (date != null) {
      body.put("documentsHandedOverOn", date);
    }
    if (reason != null) {
      body.put("reason", reason);
    }
    return postJson(person, path(id), body.toString());
  }

  /**
   * Corrects the handover that belongs to a version with the invented reason.
   *
   * @param person the owner
   * @param id the mandate
   * @param versionNumber the version of the insurance certificate
   * @param date the date
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult correctChange(TrustedPerson person, String id, int versionNumber, String date)
      throws Exception {
    return postJson(
        person,
        path(id),
        JSON.createObjectNode()
            .put("version", stored(id).get("version", Number.class).longValue())
            .put("confirmed", true)
            .put("versionNumber", versionNumber)
            .put("documentsHandedOverOn", date)
            .put("reason", REASON)
            .toString());
  }

  /**
   * Records an objection based on the version after one or no correction.
   *
   * @param person the owner
   * @param id the mandate
   * @param receivedOn the receipt
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult object(TrustedPerson person, String id, String receivedOn) throws Exception {
    return object(person, id, versionOf(person, id), receivedOn);
  }

  /**
   * Records an objection.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version
   * @param receivedOn the receipt
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult object(TrustedPerson person, String id, long version, String receivedOn)
      throws Exception {
    return postJson(
        person,
        "/api/mandates/" + id + "/objection",
        JSON.createObjectNode()
            .put("version", version)
            .put("confirmed", true)
            .put("receivedOn", receivedOn)
            .toString());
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

  /**
   * The handover as the mandate page gets it.
   *
   * @param person the owner
   * @param id the mandate
   * @return the date
   * @throws Exception if the request fails
   */
  private String handover(TrustedPerson person, String id) throws Exception {
    return JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.documentsHandedOverOn");
  }

  /**
   * A stored termination.
   *
   * @param endsOn the end of the contract
   * @return the termination
   */
  private static Document termination(String endsOn) {
    return new Document("kind", "ORDINARY")
        .append("endsOn", endsOn)
        .append("receivedOn", endsOn.substring(0, 4) + "-03-01");
  }

  /**
   * Removes the stored date.
   *
   * @param id the mandate
   */
  private void removeDate(String id) {
    mongo
        .getCollection("mandates")
        .updateOne(
            new Document("_id", id),
            new Document("$unset", new Document("documentsHandedOverOn", "")));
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
   * The stored counters of the usage limits of changes.
   *
   * @return the counters
   */
  private List<Document> counters() {
    return mongo
        .getCollection("usage_limits")
        .find(new Document("kind", "MANDATE_CHANGE"))
        .into(new ArrayList<>());
  }

  /**
   * The stored entry of the first correction.
   *
   * @param id the mandate
   * @return the entry with encrypted values
   */
  private Document logged(String id) {
    Document found =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "HANDOVER_CORRECTED"))
            .first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * The corrections in the change log with their values, the oldest first.
   *
   * @param id the mandate
   * @return the entries
   */
  private List<ChangeLogEntryValues> corrections(String id) {
    WrappedDataKey key = WrappedDataKey.of(stored(id).get("dataKey", Binary.class).getData());
    return changeLogValues.entries(id, key, clock.instant().plusSeconds(1)).stream()
        .filter(entry -> entry.action() == ChangeAction.valueOf("HANDOVER_CORRECTED"))
        .toList();
  }

  /**
   * Checks that a correction changed only the date, the version and the time.
   *
   * @param before the mandate before
   * @param after the mandate after
   * @param date the new date
   */
  private void assertOnlyDateChanged(Document before, Document after, String date) {
    assertThat(after)
        .containsEntry("documentsHandedOverOn", date)
        .containsEntry("version", before.get("version", Number.class).longValue() + 1)
        .containsEntry("updatedAt", Date.from(clock.instant()));
    Set<String> others = new HashSet<>(before.keySet());
    others.removeAll(Set.of("documentsHandedOverOn", "version", "updatedAt"));
    assertThat(after.keySet()).isEqualTo(before.keySet());
    for (String field : others) {
      assertThat(after.get(field)).as(field).isEqualTo(before.get(field));
    }
  }
}
