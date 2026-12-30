package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.util.AopTestUtils.getUltimateTargetObject;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.support.SlowConcurrentWriter;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Reading and processing notices (046 US1; FR-009, FR-010, FR-012, FR-013, FR-016 to FR-018,
 * SC-004, SC-006; plan T-G1, T-G7 to T-G9).
 */
class OfficeNoticesIT extends OfficeIntegrationTest {

  private static final String UNKNOWN = "AAAAAAAAAAAAAAAAAAAAAA";

  @MockitoSpyBean private SecurityEventLog securityEvents;

  /** The list shows the notices of all trusted persons, the newest first (FR-009). */
  @Test
  @DisplayName("Liste: Meldungen aller Vertrauenspersonen, neueste zuerst, mit allen Angaben")
  void lists() throws Exception {
    TrustedPerson first = loggedIn();
    String older = createClosedMandate(first);
    clock.advance(Duration.ofMinutes(5));
    TrustedPerson second = loggedIn();
    createClosedMandate(second, MandateTestData.named("Zweites-Testhof"));

    JsonNode page = json(clerk(), NOTICES);

    assertThat(page.path("totalItems").asInt()).isEqualTo(2);
    assertThat(page.path("page").asInt()).isZero();
    assertThat(page.path("size").asInt()).isEqualTo(50);
    assertThat(page.path("items").get(0).path("policyholderName").asString())
        .isEqualTo("Zweites-Testhof");
    ObjectNode row = (ObjectNode) page.path("items").get(1);
    assertThat(row.path("id").asString()).hasSize(22).isNotEqualTo(older);
    row.remove("id");
    assertThat(row)
        .isEqualTo(
            JSON.readTree(
                """
                {"kind":"NEW_MANDATE","occurredAt":"2026-11-29T09:00:00Z",
                 "progress":{"status":"NEW","query":null,"seen":null,"done":null},
                 "mandateState":"AVAILABLE","mandateNumber":%d,"policyholderName":"%s",
                 "trustedPerson":"Test %s","totalSum":"3400.00",
                 "transfer":null}
                """
                    .formatted(number(older), MandateTestData.NAME, first.username())));
  }

  /** Name and total are those of the reported version, not of today (research R3). */
  @Test
  @DisplayName("Name und Summen stammen aus der gemeldeten Version")
  void valuesOfTheVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    clock.advance(Duration.ofMinutes(5));
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "1000.00");
    closeVersion(person, id);
    clock.advance(Duration.ofMinutes(5));
    transfer(person, id, "FARM_TRANSFER", "2026-11-01");
    TrustedPerson manager = manager();

    JsonNode items = json(manager, NOTICES).path("items");

    assertThat(items.get(0).path("policyholderName").asString())
        .isEqualTo(MandateTestData.NEW_NAME);
    assertThat(items.get(1).path("policyholderName").asString()).isEqualTo(MandateTestData.NAME);
    assertThat(items.get(2).path("totalSum").asString()).isEqualTo("3400.00");
    JsonNode changed = open(manager, items.get(1).path("id").asString());
    assertThat(changed.path("version"))
        .isEqualTo(
            JSON.readTree(
                """
                {"number":2,"validFrom":"2026-11-29","totalSumBefore":"3400.00",
                 "totalSumAfter":"4400.00",
                 "sums":[{"field":"deadStock","before":"0.00","after":"1000.00"}],
                 "positions":{"added":1,"changed":0,"removed":0},"policyholderChanged":false,
                 "liftedAt":null}
                """));
    JsonNode transferred = open(manager, items.get(0).path("id").asString()).path("version");
    assertThat(transferred.path("policyholderChanged").asBoolean()).isTrue();
    assertThat(transferred.path("sums").size()).isZero();
  }

  /** Version 1 shows all sums above 0; no answer has positions or remarks (FR-010, SC-004). */
  @Test
  @DisplayName("Version 1: alle Summen über 0, vorher leer; weder Positionen noch Bemerkungen")
  void firstVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "1000.00");
    closeVersion(person, id);
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    MvcResult result = get(manager, NOTICES + "/" + notice);

    JsonNode version = json(result).path("version");
    assertThat(version.path("totalSumBefore").isNull()).isTrue();
    assertThat(version.path("sums").valueStream().map(sum -> sum.path("field").asString()))
        .containsExactly(
            "deadStock", "precautionaryCover", "fireBrigadeCosts", "clearanceAndSalvageCosts");
    assertThat(version.path("sums").get(0).path("before").isNull()).isTrue();
    assertThat(json(result).path("certificate").asBoolean()).isTrue();
    assertThat(json(result).path("termination").isNull()).isTrue();
    assertThat(json(result).path("queries").size()).isZero();
    assertThat(body(result) + body(get(manager, NOTICES)))
        .doesNotContain(
            "Testposition", "Bemerkung", MandateTestData.IBAN, "Musterweg", "example.org", id);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
  }

  /** Only a Geschäftsführer marks a notice as seen; the first one counts (FR-012, FR-013). */
  @Test
  @DisplayName("Schreibkraft ändert nichts, der erste Geschäftsführer macht „gesehen“")
  void seen() throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();

    TrustedPerson clerk = clerk();
    assertThat(progress(open(clerk, id)).path("status").asString()).isEqualTo("NEW");
    TrustedPerson manager = manager();
    assertThat(newItems(manager)).isEqualTo(1);
    JsonNode first = progress(open(manager, id));
    clock.advance(Duration.ofMinutes(5));
    JsonNode second = progress(open(manager(), id));

    assertThat(first)
        .isEqualTo(
            JSON.readTree(
                """
                {"status":"SEEN","query":null,
                 "seen":{"by":"%s","at":"2026-11-29T09:00:00Z"},"done":null}
                """
                    .formatted(manager.username())));
    assertThat(second).isEqualTo(first);
    assertThat(newItems(clerk)).isZero();
  }

  /** Completing and opening again (FR-012, FR-013, SC-006). */
  @Test
  @DisplayName("erledigen und wieder öffnen mit Person und Zeitpunkt; die Liste trennt beides")
  void completesAndReopens() throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson manager = manager();
    assertRefused(complete(manager, id), 409, "NOTICE_UNREAD");
    open(manager, id);
    clock.advance(Duration.ofMinutes(5));

    JsonNode done = json(complete(manager, id));

    assertThat(done.path("status").asString()).isEqualTo("DONE");
    assertThat(done.path("done"))
        .isEqualTo(
            JSON.readTree(
                "{\"by\":\"%s\",\"at\":\"2026-11-29T09:05:00Z\"}".formatted(manager.username())));
    assertThat(json(manager, NOTICES).path("items").size()).isZero();
    assertThat(json(manager, NOTICES + "?status=DONE").path("items").size()).isEqualTo(1);
    clock.advance(Duration.ofMinutes(5));
    TrustedPerson other = manager();
    assertThat(json(complete(other, id))).as("schon erledigt: gespeicherter Stand").isEqualTo(done);
    assertThat(events("OFFICE_NOTICE_CHANGED")).isEqualTo(1);

    JsonNode reopened = json(reopen(other, id));

    assertThat(reopened.path("status").asString()).isEqualTo("SEEN");
    assertThat(reopened.path("done").isNull()).isTrue();
    assertThat(reopened.path("seen").path("by").asString()).isEqualTo(manager.username());
    assertThat(json(reopen(other, id))).as("nicht erledigt: unverändert").isEqualTo(reopened);
    assertThat(events("OFFICE_NOTICE_CHANGED")).isEqualTo(2);
    assertThat(json(other, NOTICES).path("items").size()).isEqualTo(1);
  }

  /** Of two people completing at once the first counts, and it counts once (T-G8). */
  @Test
  @DisplayName("gleichzeitig erledigt: eine Person, ein Ereignis, beide sehen denselben Stand")
  void simultaneousCompletion() throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson one = manager();
    TrustedPerson two = manager();
    open(one, id);

    List<Callable<MvcResult>> requests = List.of(() -> complete(one, id), () -> complete(two, id));
    List<JsonNode> answers = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      for (Future<MvcResult> answer : pool.invokeAll(requests)) {
        answers.add(json(answer.get()));
      }
    }

    assertThat(answers.get(0)).isEqualTo(answers.get(1));
    assertThat(answers.getFirst().path("done").path("by").asString())
        .isIn(one.username(), two.username());
    assertThat(events("OFFICE_NOTICE_CHANGED")).isEqualTo(1);
  }

  /** A slow concurrent change delays, but does not end the request in an error. */
  @Test
  @DisplayName("fremde langsame Änderung: Öffnen und Erledigen gelingen trotzdem")
  void waitsForConcurrentChange() throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson manager = manager();
    Document notice = new Document("_id", id);

    open(manager, id);
    JsonNode done =
        json(SlowConcurrentWriter.during("office_notices", notice, () -> complete(manager, id)));

    assertThat(done.path("status").asString()).isEqualTo("DONE");
  }

  /** Notices are only for the two roles, changes only for the Geschäftsführer (FR-001, FR-002). */
  @Test
  @DisplayName("andere Rollen 403; Schreibkraft liest, ändert aber nichts")
  void roles() throws Exception {
    TrustedPerson owner = loggedIn();
    createClosedMandate(owner);
    String id = onlyNotice();
    TrustedPerson clerk = clerk();

    for (TrustedPerson other :
        List.of(owner, withRoles("ADMINISTRATOR"), withRoles("EXPORT", "DIRECT_DEBIT"))) {
      for (String path : List.of("", "/count", "/" + id, "/" + id + "/certificate")) {
        assertThat(get(other, NOTICES + path).getResponse().getStatus()).isEqualTo(403);
      }
      assertThat(complete(other, id).getResponse().getStatus()).isEqualTo(403);
    }
    open(clerk, id);
    assertThat(complete(clerk, id).getResponse().getStatus()).isEqualTo(403);
    assertThat(reopen(clerk, id).getResponse().getStatus()).isEqualTo(403);
    assertThat(ask(clerk, id, "Frage").getResponse().getStatus()).isEqualTo(403);
    TrustedPerson both = withRoles("OFFICE_CLERK", "OFFICE_MANAGER", "ADMINISTRATOR");
    assertThat(progress(open(both, id)).path("status").asString()).isEqualTo("SEEN");
  }

  /**
   * Unknown and malformed IDs behave alike (FR-017, T-G7).
   *
   * @param id the requested ID
   */
  @ParameterizedTest
  @ValueSource(strings = {UNKNOWN, "x", "%24ne", "AAAAAAAAAAAAAAAAAAAAAAA"})
  @DisplayName("unbekannte und falsch geformte Kennung: dieselbe 404")
  void unknownNotice(String id) throws Exception {
    TrustedPerson manager = manager();
    java.net.URI uri = java.net.URI.create(NOTICES + "/" + id);

    MvcResult result =
        manager
            .browser()
            .send(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(uri));

    assertThat(result.getResponse().getStatus()).isEqualTo(404);
    assertThat(JSON.readTree(body(result)).path("code").asString()).isEqualTo("NOT_FOUND");
    assertThat(events("OFFICE_NOTICE_READ")).isZero();
  }

  /**
   * Wrong parameters are refused; a page beyond the end is the last one.
   *
   * @param query the parameters
   * @param status the expected status
   */
  @ParameterizedTest
  @CsvSource({"status=ALL,400", "page=x,400", "page=-1,422", "page=100001,422", "page=7,200"})
  @DisplayName("falsche Eingaben abgewiesen, hinter dem Ende die letzte Seite")
  void parameters(String query, int status) throws Exception {
    MvcResult result = get(clerk(), NOTICES + "?" + query);

    assertThat(result.getResponse().getStatus()).isEqualTo(status);
    if (status == 200) {
      assertThat(json(result).path("page").asInt()).isZero();
    }
  }

  /** The list has pages of 50. */
  @Test
  @DisplayName("Blättern: 50 je Seite, jede Meldung genau einmal, auch bei gleichem Zeitpunkt")
  void pages() throws Exception {
    createClosedMandate(loggedIn());
    Document template = stored().getFirst();
    List<Document> copies = new ArrayList<>();
    for (int i = 0; i < 59; i++) {
      copies.add(new Document(template).append("_id", "copy%018d".formatted(i)));
    }
    mongo.getCollection("office_notices").insertMany(copies);
    TrustedPerson clerk = clerk();

    JsonNode first = json(clerk, NOTICES);
    JsonNode last = json(clerk, NOTICES + "?page=5");

    assertThat(first.path("items").size()).isEqualTo(50);
    assertThat(first.path("totalItems").asInt()).isEqualTo(60);
    assertThat(last.path("page").asInt()).isEqualTo(1);
    assertThat(last.path("items").size()).isEqualTo(10);
    assertThat(
            java.util.stream.Stream.of(first, last)
                .flatMap(page -> page.path("items").valueStream())
                .map(item -> item.path("id").asString()))
        .doesNotHaveDuplicates()
        .hasSize(60);
  }

  /** Every read is recorded with account and mandates; the number is not (FR-016). */
  @Test
  @DisplayName("Lesezugriffe mit Konto und Mandaten protokolliert, die Zahl nicht")
  void recordsReads() throws Exception {
    String mandate = createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson clerk = clerk();

    newItems(clerk);
    json(clerk, NOTICES);
    open(clerk, id);

    assertThat(events("OFFICE_NOTICES_READ")).isEqualTo(1);
    assertThat(
            count(
                "security_events",
                new Document("type", "OFFICE_NOTICES_READ")
                    .append("userId", clerk.id().value())
                    .append("subjectIds", List.of(mandate))))
        .isEqualTo(1);
    assertThat(
            count(
                "security_events",
                new Document("type", "OFFICE_NOTICE_READ")
                    .append("userId", clerk.id().value())
                    .append("subjectIds", List.of(id, mandate))))
        .isEqualTo(1);
  }

  /** Without the event there are no data, and nothing is marked as seen (T-G9). */
  @Test
  @DisplayName("ohne Protokolleintrag 503, keine Daten, und die Meldung bleibt neu")
  void noDataWithoutReadEvent() throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson manager = manager();
    SecurityEventLog target = getUltimateTargetObject(securityEvents);
    List<SecurityEventType> reads =
        List.of(
            SecurityEventType.OFFICE_NOTICES_READ,
            SecurityEventType.OFFICE_NOTICE_READ,
            SecurityEventType.OFFICE_CERTIFICATE_READ);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.OFFICE_NOTICE_READ, new IllegalStateException()))
        .when(target)
        .record(argThat(event -> event != null && reads.contains(event.type())));

    List<MvcResult> results = new ArrayList<>();
    for (String path : List.of("", "/" + id, "/" + id + "/certificate")) {
      results.add(get(manager, NOTICES + path));
    }
    reset(target);

    for (MvcResult result : results) {
      assertThat(result.getResponse().getStatus()).isEqualTo(503);
      assertThat(body(result)).doesNotContain(MandateTestData.NAME);
    }
    assertThat(newItems(manager)).isEqualTo(1);
  }

  /** A mandate that cannot be decrypted does not hide the others. */
  @Test
  @DisplayName("unlesbares Mandat: eigene Kennzeichnung, die übrigen Zeilen bleiben")
  void unreadable() throws Exception {
    TrustedPerson person = loggedIn();
    String damaged = createClosedMandate(person);
    clock.advance(Duration.ofMinutes(5));
    createClosedMandate(person);
    asAdministrator(
        "mandate_versions",
        versions ->
            versions.updateOne(
                new Document("mandateId", damaged),
                new Document("$set", new Document("content", new Binary(new byte[64])))));
    TrustedPerson manager = manager();

    JsonNode items = json(manager, NOTICES).path("items");

    assertThat(items.get(0).path("mandateState").asString()).isEqualTo("AVAILABLE");
    assertThat(items.get(1).path("mandateState").asString()).isEqualTo("UNREADABLE");
    assertThat(items.get(1).path("policyholderName").isNull()).isTrue();
    JsonNode details = open(manager, items.get(1).path("id").asString());
    assertThat(details.path("notice").path("mandateState").asString()).isEqualTo("UNREADABLE");
    assertThat(details.path("version").isNull()).isTrue();
  }

  /** Without stored details the user name stands for the trusted person. */
  @Test
  @DisplayName("Vertrauensperson ohne Angaben: Benutzerkennung")
  void withoutDetails() throws Exception {
    TrustedPerson person = loggedIn();
    createClosedMandate(person);
    asAdministrator("trusted_person_details", details -> details.deleteMany(new Document()));

    assertThat(json(clerk(), NOTICES).path("items").get(0).path("trustedPerson").asString())
        .isEqualTo(person.username());
  }

  /**
   * Reads and changes are limited per account (FR-017).
   *
   * @param kind the limit
   * @param change whether it concerns changes
   */
  @ParameterizedTest
  @CsvSource({"OFFICE_READ,false", "OFFICE_CHANGE,true"})
  @DisplayName("Grenze je Konto erreicht: 429")
  void limits(String kind, boolean change) throws Exception {
    createClosedMandate(loggedIn());
    String id = onlyNotice();
    TrustedPerson manager = manager();
    open(manager, id);
    if (change) {
      json(complete(manager, id));
    }
    mongo
        .getCollection("usage_limits")
        .updateMany(
            new Document("_id", new Document("$regex", kind)),
            new Document("$set", new Document("count", 1_000_000)));

    MvcResult result = change ? reopen(manager, id) : get(manager, NOTICES + "/count");

    assertRefused(result, 429, "USAGE_LIMIT_EXCEEDED");
  }

  /**
   * The progress of an opened notice.
   *
   * @param details the answer
   * @return the progress
   */
  private static JsonNode progress(JsonNode details) {
    return details.path("notice").path("progress");
  }

  /**
   * The number in the menu.
   *
   * @param person the logged in person
   * @return the number
   * @throws Exception if the request fails
   */
  private int newItems(TrustedPerson person) throws Exception {
    return json(person, NOTICES + "/count").path("newItems").asInt();
  }
}
