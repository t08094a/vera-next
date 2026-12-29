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
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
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
 * Reminder to review the insured sums (spec 040 US1 to US3; plan T-U1 to T-U10). Today is
 * 2026-11-29; with the default of 5 years a mandate is due if its last version was closed on
 * 2021-11-29 or before.
 */
class SumReviewIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** The last day of closing that is due today. */
  private static final String DUE = "2021-11-29T09:00:00Z";

  /** An invented note. */
  private static final String NOTE = "Mit dem Mitglied besprochen\nkeine Änderung";

  private static final String LIST = "/api/mandates/reviews";
  private static final String COUNT = "/api/mandates/reviews/count";

  @MockitoSpyBean private ChangeLog changeLog;
  @Autowired private ChangeLogExport changeLogValues;

  /** Only due mandates of the person, the longest not reviewed first (FR-001, FR-002, FR-004). */
  @Test
  @DisplayName("Liste und Zahl: nur eigene fällige, am längsten nicht überprüfte zuerst")
  void lists() throws Exception {
    TrustedPerson person = loggedIn();
    String exactly = dueMandate(person);
    String younger = createClosedMandate(person);
    closedAt(younger, "2021-11-30T09:00:00Z");
    String oldest = createClosedMandate(person);
    closedAt(oldest, "2020-05-01T09:00:00Z");
    // 23:30 UTC is already the next day in Berlin.
    String midnight = createClosedMandate(person);
    closedAt(midnight, "2021-11-29T23:30:00Z");
    dueMandate(loggedIn());

    MvcResult list = get(person, LIST);

    assertThat(list.getResponse().getStatus()).as(body(list)).isEqualTo(200);
    assertThat(ids(list)).containsExactly(oldest, exactly);
    assertThat(JSON.readTree(body(list)).path("items").get(1))
        .isEqualTo(
            JSON.readTree(
                """
                {"mandateId":"%s","mandateNumber":%d,"policyholderName":"%s",
                 "lastReviewedOn":"2021-11-29","openVersion":null,
                 "reasons":{"overdueAfterYears":5,"harvestValue":null}}
                """
                    .formatted(exactly, number(exactly), MandateTestData.NAME)));
    assertThat(JSON.readTree(body(list)).path("totalItems").asInt()).isEqualTo(2);
    assertThat(JSON.readTree(body(list)).path("size").asInt()).isEqualTo(50);
    assertThat(dueItems(person)).isEqualTo(2);
  }

  /** The list is a recorded read of its mandates; the bare number is not (FR-012). */
  @Test
  @DisplayName("Lesezugriffe: Liste mit Kennungen, Hinweis wie Mandat, Zahl ohne Eintrag")
  void recordsReads() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    long reads = count("security_events", new Document("type", "MANDATE_READ"));

    dueItems(person);
    assertThat(count("security_events", new Document("type", "MANDATE_LIST_READ"))).isZero();

    get(person, LIST);
    hint(person, id);

    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_LIST_READ")
                    .append("subjectIds", List.of(id))
                    .append("details.scope", "REVIEW_DUE")))
        .isEqualTo(1);
    assertThat(count("security_events", new Document("type", "MANDATE_READ"))).isEqualTo(reads + 1);
  }

  /** The state of a due and of another mandate (FR-006). */
  @Test
  @DisplayName("Hinweis am Mandat: fällig mit Grund, sonst ohne; ohne Version kein Tag")
  void hints() throws Exception {
    TrustedPerson person = loggedIn();
    String due = dueMandate(person);
    String fresh = createClosedMandate(person);
    String open = createMandate(person);

    assertThat(JSON.readTree(body(hint(person, due))))
        .isEqualTo(state("true", "\"2021-11-29\"", "null", "null", "5"));
    assertThat(JSON.readTree(body(hint(person, fresh))))
        .isEqualTo(state("false", "\"2026-11-29\"", "null", "null", "null"));
    assertThat(JSON.readTree(body(hint(person, open))))
        .isEqualTo(state("false", "null", "null", "1", "null"));
  }

  /** The rule an administrator set applies at once (FR-010). */
  @Test
  @DisplayName("geänderte Frist gilt sofort, ein späterer Eintrag noch nicht")
  void changedRule() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    closedAt(id, "2024-11-29T09:00:00Z");
    assertThat(dueItems(person)).isZero();

    rules(2, 20);

    assertThat(dueItems(person)).isEqualTo(1);
    assertThat((Integer) JsonPath.read(body(hint(person, id)), "$.reasons.overdueAfterYears"))
        .isEqualTo(2);
  }

  /**
   * Terminated and archived mandates and those without a closed version are not due (FR-001, T-U2).
   *
   * @param status the stored status
   * @param endsOn the end of the contract
   * @param conflict the refusal of a review
   */
  @ParameterizedTest
  @CsvSource({
    "ACTIVE,2026-12-31,REVIEW_NOT_DUE",
    "ACTIVE,2025-12-31,ARCHIVED",
    "ARCHIVED,2025-12-31,ARCHIVED"
  })
  @DisplayName("gekündigt, beendet, archiviert: nicht fällig, Zurückstellen abgelehnt")
  void terminatedAndArchived(String status, String endsOn, String conflict) throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    storeDirectly(
        id,
        new Document("status", status)
            .append(
                "termination",
                new Document("kind", "ORDINARY")
                    .append("endsOn", endsOn)
                    .append("receivedOn", endsOn.substring(0, 4) + "-03-01")));

    assertThat(ids(get(person, LIST))).isEmpty();
    assertThat(dueItems(person)).isZero();
    assertThat((Boolean) JsonPath.read(body(hint(person, id)), "$.due")).isFalse();
    assertRefused(person, id, conflict);
  }

  /** A mandate not due, or without a closed version, cannot be deferred (FR-007, T-U2). */
  @Test
  @DisplayName("nicht fällig oder ohne abgeschlossene Version: Zurückstellen abgelehnt")
  void notDue() throws Exception {
    TrustedPerson person = loggedIn();

    assertRefused(person, createClosedMandate(person), "REVIEW_NOT_DUE");
    assertRefused(person, createMandate(person), "REVIEW_NOT_DUE");
  }

  /** With an open version its closing is the review; discarding it brings the hint back. */
  @Test
  @DisplayName(
      "offene Version: in der Liste, nicht zurückstellbar; verworfen wieder, dann erledigt")
  void openVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    openVersion(person, id);

    assertThat((Integer) JsonPath.read(body(get(person, LIST)), "$.items[0].openVersion"))
        .isEqualTo(2);
    assertThat((Integer) JsonPath.read(body(hint(person, id)), "$.openVersion")).isEqualTo(2);
    assertRefused(person, id, "VERSION_OPEN");

    discard(person, id);
    assertThat(JSON.readTree(body(hint(person, id))))
        .isEqualTo(state("true", "\"2021-11-29\"", "null", "null", "5"));

    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100");
    closeVersion(person, id);
    assertThat(ids(get(person, LIST))).isEmpty();
    assertThat(JSON.readTree(body(hint(person, id))))
        .isEqualTo(state("false", "\"2026-11-29\"", "null", "null", "null"));
  }

  /** Day and entry with the encrypted note; nothing else changes (FR-007, FR-008, SC-004). */
  @Test
  @DisplayName("zurückgestellt: Tag, Protokoll mit Vermerk, Ruhe ab heute, sonst unverändert")
  void confirms() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    storeDirectly(id, new Document("sumsReviewedOn", "2023-01-02"));
    Document before = stored(id);

    MvcResult result = confirm(person, id, "  " + NOTE + " ");

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat((Integer) JsonPath.read(body(result), "$.version")).isEqualTo(2);
    assertThat(body(result)).doesNotContain("besprochen");
    Document expected = new Document(before);
    expected.put("sumsReviewedOn", "2026-11-29");
    expected.put("version", 2L);
    expected.put("updatedAt", Date.from(clock.instant()));
    assertThat(stored(id)).isEqualTo(expected);
    ChangeLogEntryValues entry = reviews(id).getFirst();
    assertThat(entry.occurredAt()).isEqualTo(clock.instant());
    assertThat(entry.changes())
        .containsExactly(
            new FieldChange("sumsReviewedOn", "2023-01-02", "2026-11-29"),
            new FieldChange("sumsReviewNote", null, NOTE));
    Document raw =
        mongo.getCollection("change_log").find(new Document("action", "SUMS_REVIEWED")).first();
    assertThat(raw).isNotNull();
    assertThat(raw.get("actorId")).isEqualTo(person.id().value());
    assertThat(raw.toJson()).doesNotContain("besprochen");
    assertThat(dueItems(person)).isZero();
    assertThat(JSON.readTree(body(hint(person, id))))
        .isEqualTo(state("false", "\"2026-11-29\"", "\"2026-11-29\"", "null", "null"));
    assertRefused(person, id, "REVIEW_NOT_DUE");
  }

  /**
   * A refused note stores nothing (FR-007, T-U5).
   *
   * @param note the entered note, or null to leave it out
   * @param code the expected code
   */
  @ParameterizedTest
  @CsvSource({",REQUIRED", "'   ',REQUIRED", "Tipp\u0007fehler,INVALID_CHARACTERS"})
  @DisplayName("Vermerk fehlt oder enthält Steuerzeichen → 422 am Feld, nichts gespeichert")
  void refusedNote(@Nullable String note, String code) throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    Document before = stored(id);

    MvcResult refused = confirm(person, id, note);

    assertThat(refused.getResponse().getStatus()).as(body(refused)).isEqualTo(422);
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].field")).isEqualTo("note");
    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo(code);
    assertThat(stored(id)).isEqualTo(before);
    assertThat(reviews(id)).isEmpty();
  }

  /** 500 characters are the most; markup is kept as text (FR-007). */
  @Test
  @DisplayName("Vermerk: 501 Zeichen → LENGTH, 500 Zeichen mit <script> als Text gespeichert")
  void noteLength() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    String longest = "<script>" + "ä".repeat(492);

    MvcResult refused = confirm(person, id, longest + "x");

    assertThat((String) JsonPath.read(body(refused), "$.errors[0].code")).isEqualTo("LENGTH");
    assertThat(confirm(person, id, longest).getResponse().getStatus()).isEqualTo(200);
    assertThat(reviews(id).getFirst().changes().getLast().newValue()).isEqualTo(longest);
  }

  /**
   * Without confirmation or version, or with other fields, nothing changes.
   *
   * @param body the body
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"version\":1,\"note\":\"x\"}",
        "{\"version\":1,\"confirmed\":false,\"note\":\"x\"}",
        "{\"version\":-1,\"confirmed\":true,\"note\":\"x\"}",
        "{\"confirmed\":true,\"note\":\"x\"}",
        "{\"version\":1,\"confirmed\":true,\"note\":\"x\",\"sumsReviewedOn\":\"2030-01-01\"}"
      })
  @DisplayName("ohne Bestätigung, ohne Version oder mit unbekanntem Feld → 400")
  void malformed(String body) throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);

    assertThat(postJson(person, path(id), body).getResponse().getStatus()).isEqualTo(400);

    assertThat(reviews(id)).isEmpty();
  }

  /** The second of two windows is refused as outdated (T-U3). */
  @Test
  @DisplayName("inzwischen geändert → STALE_VERSION")
  void stale() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);

    assertThat(conflict(confirm(person, id, 0, NOTE))).isEqualTo("STALE_VERSION");
    assertThat(reviews(id)).isEmpty();
  }

  /** Day and entry are stored together or not at all (FR-008, T-U3). */
  @Test
  @DisplayName("scheitert das Protokoll, bleibt das Mandat fällig, und nichts wird gezählt")
  void atomic() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    ChangeLog target = getUltimateTargetObject(changeLog);
    Document before = stored(id);
    List<Document> countedBefore = counters();

    doThrow(new IllegalStateException("injected")).when(target).record(any());
    MvcResult failed = confirm(person, id, 1, NOTE);
    reset(target);

    assertThat(failed.getResponse().getStatus()).isEqualTo(500);
    assertThat(stored(id)).isEqualTo(before);
    assertThat(reviews(id)).isEmpty();
    assertThat(counters()).isEqualTo(countedBefore);
    assertThat(dueItems(person)).isEqualTo(1);
  }

  /** After a review without a change the hint returns after one year (FR-002, FR-010). */
  @Test
  @DisplayName("ein Jahr nach dem Zurückstellen wieder fällig, einen Tag vorher noch nicht")
  void dueAgainAfterOneYear() throws Exception {
    TrustedPerson first = loggedIn();
    String id = dueMandate(first);
    assertThat(confirm(first, id, NOTE).getResponse().getStatus()).isEqualTo(200);
    clock.advance(Duration.ofDays(364));
    assertThat(dueItems(logInAgain(first))).isZero();

    clock.advance(Duration.ofDays(1));

    assertThat(JSON.readTree(body(hint(logInAgain(first), id))))
        .isEqualTo(state("true", "\"2026-11-29\"", "\"2026-11-29\"", "null", "1"));
  }

  /** The day survives every other change until a version is closed (FR-009, T-U4). */
  @Test
  @DisplayName("Tag bleibt bei neuer Version, Änderung, Verwerfen und Kündigung")
  void dayStays() throws Exception {
    TrustedPerson first = loggedIn();
    String id = dueMandate(first);
    assertThat(confirm(first, id, NOTE).getResponse().getStatus()).isEqualTo(200);
    clock.advance(Duration.ofDays(1));
    TrustedPerson person = logInAgain(first);

    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100");
    assertThat(deferredOn(person, id)).isEqualTo("2026-11-29");
    discard(person, id);
    assertThat(deferredOn(person, id)).isEqualTo("2026-11-29");
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "100");
    closeVersion(person, id);
    assertThat(deferredOn(person, id)).as("Abschluss danach").isNull();
    MvcResult terminated =
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\","
                + "\"receivedOn\":\"2026-11-20\"}");
    assertThat(terminated.getResponse().getStatus()).as(body(terminated)).isEqualTo(200);
    assertThat(stored(id)).containsEntry("sumsReviewedOn", "2026-11-29");
  }

  /** A review counts towards the 20 changes of a day (FR-013). */
  @Test
  @DisplayName("nach 20 Änderungen des Tages → 429")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedIn();
    String id = dueMandate(person);
    MvcResult last = confirm(person, id, NOTE);
    for (int i = 0; last.getResponse().getStatus() == 200 && i < 30; i++) {
      storeDirectly(id, new Document("sumsReviewedOn", "2020-01-01"));
      last = confirm(person, id, NOTE);
    }

    assertThat(last.getResponse().getStatus()).isEqualTo(429);
    // The closing of version 1 was the first of the 20 changes.
    assertThat(reviews(id)).hasSize(19);
  }

  /** List and number count together towards the limit of the mandate list (FR-013, T-U8). */
  @Test
  @DisplayName("Liste und Zahl zählen zusammen zu 300 in 10 Minuten")
  void listLimit() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 150; i++) {
      assertThat(get(person, LIST).getResponse().getStatus()).isEqualTo(200);
      assertThat(get(person, COUNT).getResponse().getStatus()).isEqualTo(200);
    }

    assertThat(get(person, LIST).getResponse().getStatus()).isEqualTo(429);
    assertThat(get(person, COUNT).getResponse().getStatus()).isEqualTo(429);
    assertThat(list(person).getResponse().getStatus()).isEqualTo(429);
  }

  /**
   * Pages out of range are refused; behind the end comes the last page.
   *
   * @param page the requested page
   * @param status the expected status
   */
  @ParameterizedTest
  @CsvSource({"-1,422", "100001,422", "x,400", "100000,200"})
  @DisplayName("ungültige Seite → 422 oder 400, hinter dem Ende die letzte Seite")
  void pages(String page, int status) throws Exception {
    MvcResult result = get(loggedIn(), LIST + "?page=" + page);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(status);
    if (status == 422) {
      assertThat((String) JsonPath.read(body(result), "$.errors[0].field")).isEqualTo("page");
      assertThat((String) JsonPath.read(body(result), "$.errors[0].code"))
          .isEqualTo("OUT_OF_RANGE");
    } else if (status == 200) {
      assertThat((Integer) JsonPath.read(body(result), "$.page")).isZero();
    }
  }

  /** An unreadable mandate is missing in the list, but counted (T-U10). */
  @Test
  @DisplayName("nicht lesbares Mandat: fehlt in der Liste, wird aber gezählt")
  void unreadable() throws Exception {
    TrustedPerson person = loggedIn();
    String readable = dueMandate(person);
    storeDirectly(dueMandate(person), new Document("content", new Binary(new byte[40])));

    MvcResult list = get(person, LIST);

    assertThat(ids(list)).containsExactly(readable);
    assertThat((Integer) JsonPath.read(body(list), "$.unreadableItems")).isEqualTo(1);
    assertThat((Integer) JsonPath.read(body(list), "$.totalItems")).isEqualTo(1);
  }

  /** Changed prices make a mandate due before its period ends (FR-003, US3). */
  @Test
  @DisplayName("Erntewert: 25 % höhere Preise in Liste, Zahl und Hinweis; zurückgestellt weg")
  void harvestValue() throws Exception {
    TrustedPerson person = loggedIn();
    String grain = grainMandate(person, "2025-06-01T09:00:00Z");
    String without = createClosedMandate(person);
    closedAt(without, "2025-06-01T09:00:00Z");
    adopt("2025-05", "2025-05-10T09:00:00Z", "20");
    assertThat(dueItems(person)).isZero();

    adopt("2026-10", "2026-11-03T09:00:00Z", "25");

    assertThat(ids(get(person, LIST))).containsExactly(grain);
    assertThat(dueItems(person)).isEqualTo(1);
    assertThat(JSON.readTree(body(hint(person, grain))).path("reasons"))
        .isEqualTo(
            JSON.readTree(
                "{\"overdueAfterYears\":null,\"harvestValue\":{\"deviationPercent\":25,"
                    + "\"pricesBefore\":\"2025-05\",\"pricesNow\":\"2026-10\"}}"));
    rules(3, 26);
    assertThat(dueItems(person)).as("unter der Schwelle").isZero();
    rules(1, 25);
    assertThat(JSON.readTree(body(hint(person, grain))).at("/reasons/overdueAfterYears").asInt())
        .as("beide Gründe")
        .isEqualTo(1);

    assertThat(confirm(person, grain, NOTE).getResponse().getStatus()).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(hint(person, grain)), "$.due")).isFalse();
  }

  /** The last closed version counts, not the open one (FR-003). */
  @Test
  @DisplayName("Erntewert: mit offener Version zählt die letzte abgeschlossene")
  void harvestValueOfClosedVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = grainMandate(person, "2025-06-01T09:00:00Z");
    adopt("2025-05", "2025-05-10T09:00:00Z", "20");
    adopt("2026-10", "2026-11-03T09:00:00Z", "15");
    openVersion(person, id);
    String position = JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.positions[0].id");
    removePosition(person, id, position, versionOf(person, id));

    assertThat(
            (Integer)
                JsonPath.read(body(hint(person, id)), "$.reasons.harvestValue.deviationPercent"))
        .isEqualTo(-25);
    assertThat(ids(get(person, LIST))).containsExactly(id);
  }

  /**
   * Path of the review of a mandate.
   *
   * @param id the mandate
   * @return the path
   */
  private static String path(String id) {
    return "/api/mandates/" + id + "/review";
  }

  /**
   * Creates a mandate whose last version was closed exactly 5 years ago.
   *
   * @param person the owner
   * @return the mandate
   * @throws Exception if a request fails
   */
  private String dueMandate(TrustedPerson person) throws Exception {
    String id = createClosedMandate(person);
    closedAt(id, DUE);
    return id;
  }

  /**
   * Creates a mandate whose harvest value is grain only.
   *
   * @param person the owner
   * @param closedAt when its version 1 was closed
   * @return the mandate
   * @throws Exception if a request fails
   */
  private String grainMandate(TrustedPerson person, String closedAt) throws Exception {
    String id = createMandate(person);
    MvcResult added =
        postJson(
            person,
            "/api/mandates/" + id + "/positions",
            "{\"version\":0,\"position\":{\"kind\":\"HARVEST\",\"insuredSum\":\"harvestValue\","
                + "\"harvest\":{\"cropType\":\"GRAIN\",\"area\":\"10\",\"yieldPerHectare\":\"70\","
                + "\"price\":\"20\"}}}");
    assertThat(added.getResponse().getStatus()).as(body(added)).isEqualTo(200);
    closeVersion(person, id);
    closedAt(id, closedAt);
    return id;
  }

  /**
   * Stores an adopted issue with one price for every kind of grain.
   *
   * @param month the month
   * @param adoptedAt when adopted
   * @param price the price
   */
  private void adopt(String month, String adoptedAt, String price) {
    asAdministrator(
        "reference_price_issues",
        issues ->
            issues.insertOne(
                new Document("_id", month)
                    .append("issueMonth", month)
                    .append("calendarWeek", 48)
                    .append(
                        "prices",
                        new Document("WHEAT_BREAD", price)
                            .append("MALTING_BARLEY", price)
                            .append("FEED_BARLEY", price)
                            .append("GRAIN_MAIZE", price))
                    .append("adoptedAt", Date.from(Instant.parse(adoptedAt)))));
  }

  /**
   * Stores the rule of today; from tomorrow another one applies.
   *
   * @param years the period
   * @param percent the threshold
   */
  private void rules(int years, int percent) {
    asAdministrator(
        "organisation",
        organisation -> organisation.deleteOne(new Document("_id", "review_rules")));
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "review_rules")
                .append("version", 1L)
                .append(
                    "periods",
                    List.of(
                        new Document("validFrom", "1900-01-01")
                            .append("years", 10)
                            .append("yearsAfterReview", 1)
                            .append("harvestDeviationPercent", 100),
                        new Document("validFrom", "2026-11-29")
                            .append("years", years)
                            .append("yearsAfterReview", 1)
                            .append("harvestDeviationPercent", percent),
                        new Document("validFrom", "2026-11-30")
                            .append("years", 10)
                            .append("yearsAfterReview", 1)
                            .append("harvestDeviationPercent", 100)))
                .append("lastChangedAt", Date.from(clock.instant()))
                .append("lastChangedByName", "admin"));
  }

  /**
   * Opens the state of a mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult hint(TrustedPerson person, String id) throws Exception {
    MvcResult result = get(person, path(id));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return result;
  }

  /**
   * The expected state without a deviation of the harvest value.
   *
   * @param due whether it is due
   * @param reviewed the day of the last review as JSON
   * @param deferred the day of the last review without a change as JSON
   * @param open the open version as JSON
   * @param years the passed period as JSON
   * @return the state
   */
  private static tools.jackson.databind.JsonNode state(
      String due, String reviewed, String deferred, String open, String years) {
    return JSON.readTree(
        ("{\"due\":%s,\"lastReviewedOn\":%s,\"deferredOn\":%s,\"openVersion\":%s,"
                + "\"reasons\":{\"overdueAfterYears\":%s,\"harvestValue\":null},\"yearsAfterReview\":1}")
            .formatted(due, reviewed, deferred, open, years));
  }

  /**
   * The day of the last review without a change as the mandate page gets it.
   *
   * @param person the owner
   * @param id the mandate
   * @return the day or null
   * @throws Exception if the request fails
   */
  private @Nullable String deferredOn(TrustedPerson person, String id) throws Exception {
    return JsonPath.read(body(hint(person, id)), "$.deferredOn");
  }

  /**
   * The mandates of a page of the list.
   *
   * @param list the result
   * @return the IDs in order
   * @throws Exception if the body cannot be read
   */
  private static List<String> ids(MvcResult list) throws Exception {
    assertThat(list.getResponse().getStatus()).as(body(list)).isEqualTo(200);
    return JsonPath.read(body(list), "$.items[*].mandateId");
  }

  /**
   * The number of due mandates.
   *
   * @param person the person
   * @return the number
   * @throws Exception if the request fails
   */
  private int dueItems(TrustedPerson person) throws Exception {
    MvcResult result = get(person, COUNT);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return JsonPath.read(body(result), "$.dueItems");
  }

  /**
   * Defers based on the stored version.
   *
   * @param person the person
   * @param id the mandate
   * @param note the note, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult confirm(TrustedPerson person, String id, @Nullable String note)
      throws Exception {
    return confirm(person, id, stored(id).get("version", Number.class).longValue(), note);
  }

  /**
   * Defers with confirmation.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version the review is based on
   * @param note the note, or null to leave it out
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult confirm(TrustedPerson person, String id, long version, @Nullable String note)
      throws Exception {
    ObjectNode body = JSON.createObjectNode().put("version", version).put("confirmed", true);
    if (note != null) {
      body.put("note", note);
    }
    return postJson(person, path(id), body.toString());
  }

  /**
   * Checks that a review is refused and nothing stored.
   *
   * @param person the owner
   * @param id the mandate
   * @param code the expected code
   * @throws Exception if the request fails
   */
  private void assertRefused(TrustedPerson person, String id, String code) throws Exception {
    Document before = stored(id);
    int logged = reviews(id).size();

    assertThat(conflict(confirm(person, id, NOTE))).isEqualTo(code);

    assertThat(stored(id)).isEqualTo(before);
    assertThat(reviews(id)).hasSize(logged);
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
   * Discards the open version.
   *
   * @param person the owner
   * @param id the mandate
   * @throws Exception if the request fails
   */
  private void discard(TrustedPerson person, String id) throws Exception {
    MvcResult discarded =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/discard",
            "{\"version\":" + versionOf(person, id) + "}");
    assertThat(discarded.getResponse().getStatus()).as(body(discarded)).isEqualTo(200);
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
   * The number of a mandate.
   *
   * @param id the mandate
   * @return the mandate number
   */
  private int number(String id) {
    return stored(id).get("mandateNumber", Number.class).intValue();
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
   * The reviews in the change log with their values, the oldest first.
   *
   * @param id the mandate
   * @return the entries
   */
  private List<ChangeLogEntryValues> reviews(String id) {
    WrappedDataKey key = WrappedDataKey.of(stored(id).get("dataKey", Binary.class).getData());
    return changeLogValues.entries(id, key, clock.instant().plusSeconds(1)).stream()
        .filter(entry -> entry.action() == ChangeAction.SUMS_REVIEWED)
        .toList();
  }
}
