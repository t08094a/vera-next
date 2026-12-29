package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateTestData;
import de.vera.next.support.SlowConcurrentWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Queries of the office (046 US4; FR-020 to FR-025, SC-007; plan T-G12, T-G13, T-G15): asking,
 * answering, and the notice in between.
 */
class OfficeQueriesIT extends OfficeIntegrationTest {

  private static final String UNKNOWN = "AAAAAAAAAAAAAAAAAAAAAA";
  private static final String QUESTION = "Welche Halle ist gemeint?\nBitte kurz erläutern.";

  /** The whole way: ask, hint at the list, answer, new notice, done (SC-007). */
  @Test
  @DisplayName("Rückfrage, Hinweis, Antwort: Meldung wird wieder neu und zeigt beide Texte")
  void askAndAnswer() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);

    JsonNode asked = json(ask(manager, notice, "  " + QUESTION + " "));

    assertThat(asked.path("status").asString()).isEqualTo("SEEN");
    assertThat(asked.path("query").asString()).isEqualTo("OPEN");
    assertThat(json(person, "/api/mandates/queries"))
        .isEqualTo(
            JSON.readTree(
                """
                {"mandates":[{"mandateId":"%s","mandateNumber":%d,"policyholderName":"%s",
                 "askedAt":"2026-11-29T09:00:00Z"}]}
                """
                    .formatted(id, number(id), MandateTestData.NAME)));
    MvcResult own = get(person, "/api/mandates/" + id + "/queries");
    JsonNode query = json(own).path("queries").get(0);
    assertThat(query.path("question").asString()).isEqualTo(QUESTION);
    assertThat(query.path("status").asString()).isEqualTo("OPEN");
    assertThat(query.path("answer").isNull()).isTrue();
    assertThat(body(own)).doesNotContain(manager.username(), notice);

    clock.advance(Duration.ofMinutes(3));
    JsonNode answered =
        json(answer(person, id, query.path("id").asString(), " Die östliche. ")).path("queries");

    assertThat(answered.get(0).path("status").asString()).isEqualTo("ANSWERED");
    assertThat(json(person, "/api/mandates/queries").path("mandates").size()).isZero();
    assertThat(json(manager, NOTICES + "/count").path("newItems").asInt()).isEqualTo(1);
    assertRefused(complete(manager, notice), 409, "NOTICE_UNREAD");
    assertThat(open(manager, notice).path("queries"))
        .isEqualTo(
            JSON.readTree(
                """
                [{"question":"Welche Halle ist gemeint?\\nBitte kurz erläutern.","askedBy":"%s",
                  "askedAt":"2026-11-29T09:00:00Z","status":"ANSWERED",
                  "answer":"Die östliche.","answeredAt":"2026-11-29T09:03:00Z"}]
                """
                    .formatted(manager.username())));
    assertThat(json(complete(manager, notice)).path("status").asString()).isEqualTo("DONE");
  }

  /** Texts are stored encrypted; events and logs name no text (FR-018, FR-024). */
  @Test
  @DisplayName("Datenbank und Protokoll enthalten weder Frage noch Antwort im Klartext")
  void encryptedAndRecorded() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);
    json(ask(manager, notice, "Fragewort"));
    json(person, "/api/mandates/queries");
    String query = queryId(person, id);
    json(answer(person, id, query, "Antwortwort"));

    Document stored = query(query);
    assertThat(stored.keySet())
        .containsExactlyInAnyOrder(
            "_id",
            "mandateId",
            "noticeId",
            "status",
            "question",
            "askedBy",
            "askedAt",
            "answer",
            "answeredBy",
            "answeredAt");
    assertThat(stored.get("question")).isInstanceOf(Binary.class);
    assertThat(stored.get("answer")).isInstanceOf(Binary.class);
    assertThat(
            new String(stored.get("question", Binary.class).getData(), StandardCharsets.ISO_8859_1))
        .doesNotContain("Fragewort");
    assertThat(event("OFFICE_QUERIES_READ").getList("subjectIds", String.class))
        .containsExactly(id);
    assertThat(event("OFFICE_QUERY_ANSWERED").getList("subjectIds", String.class))
        .containsExactly(query, id);
    assertThat(event("OFFICE_NOTICE_CHANGED").toString()).contains("QUERY_ASKED");
    assertThat(
            mongo
                .getCollection("security_events")
                .find()
                .into(new java.util.ArrayList<>())
                .toString())
        .doesNotContain("Fragewort", "Antwortwort");
  }

  /** Foreign and unknown mandates and queries are refused alike (FR-021, FR-022, T-G12). */
  @Test
  @DisplayName("fremde Vertrauensperson: kein Hinweis, 404 wie bei unbekannter Kennung")
  void foreign() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    TrustedPerson other = loggedIn();
    String own = createMandate(other);

    assertThat(json(other, "/api/mandates/queries").path("mandates").size()).isZero();
    for (String mandate : List.of(id, UNKNOWN)) {
      assertRefused(get(other, "/api/mandates/" + mandate + "/queries"), 404, "NOT_FOUND");
      assertRefused(answer(other, mandate, query, "Text"), 404, "NOT_FOUND");
    }
    // The query of a foreign mandate below an own one, and an invented one.
    assertRefused(answer(other, own, query, "Text"), 404, "NOT_FOUND");
    assertRefused(answer(person, id, UNKNOWN, "Text"), 404, "NOT_FOUND");
    assertThat(query(query).getString("status")).isEqualTo("OPEN");
  }

  /** Only a Geschäftsführer asks, and nobody of the office answers. */
  @Test
  @DisplayName("Schreibkraft und Vertrauensperson fragen nicht, Geschäftsstelle antwortet nicht")
  void roles() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    String notice = onlyNotice();
    TrustedPerson clerk = clerk();

    assertThat(ask(clerk, notice, "Text").getResponse().getStatus()).isEqualTo(403);
    assertThat(ask(person, notice, "Text").getResponse().getStatus()).isEqualTo(403);
    assertThat(answer(clerk, id, query, "Text").getResponse().getStatus()).isEqualTo(403);
    assertThat(get(clerk, "/api/mandates/queries").getResponse().getStatus()).isEqualTo(403);
    assertThat(open(clerk, notice).path("queries").size()).isEqualTo(1);
  }

  /**
   * Both texts follow the same rules (FR-020, FR-022).
   *
   * @param text the text
   * @param code the code at the field
   */
  @ParameterizedTest
  @CsvSource({"'   ', REQUIRED", "LONG, LENGTH", "'a\u0007b', INVALID_CHARACTERS"})
  @DisplayName("leere, zu lange und unzulässige Texte: 422 am Feld, nichts gespeichert")
  void textRules(String text, String code) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);
    String sent = "LONG".equals(text) ? "ä".repeat(2001) : text;

    assertField(ask(manager, notice, sent), code);
    assertThat(count("mandate_queries", new Document())).isZero();

    json(ask(manager, notice, "ä".repeat(2000)));
    String query = queryId(person, id);
    assertField(answer(person, id, query, sent), code);
    assertThat(query(query).getString("status")).isEqualTo("OPEN");
  }

  /** Every state that refuses a query has its own code (contracts/api.md). */
  @Test
  @DisplayName("Rückfrage: ungelesen, offen, erledigt und Mandat nicht verfügbar je 409")
  void refusedStates() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    assertRefused(ask(manager, UNKNOWN, "Text"), 404, "NOT_FOUND");
    assertRefused(ask(manager, notice, "Text"), 409, "NOTICE_UNREAD");
    open(manager, notice);
    json(ask(manager, notice, "Text"));
    assertRefused(ask(manager, notice, "Text"), 409, "QUERY_OPEN");
    json(complete(manager, notice));
    assertRefused(ask(manager, notice, "Text"), 409, "NOTICE_DONE");
    json(reopen(manager, notice));
    restrict(id);
    assertRefused(ask(manager, notice, "Text"), 409, "MANDATE_NOT_AVAILABLE");
    assertThat(open(manager, notice).path("queries").size()).isZero();
    assertThat(count("mandate_queries", new Document())).isEqualTo(1);
  }

  /** A notice takes 20 queries at most (FR-020). */
  @Test
  @DisplayName("höchstens 20 Rückfragen je Meldung")
  void tooMany() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    json(answer(person, id, query, "Text"));
    open(manager, notice);
    Document first = query(query);
    for (int i = 1; i < 20; i++) {
      mongo
          .getCollection("mandate_queries")
          .insertOne(new Document(first).append("_id", "copy-" + i));
    }

    assertRefused(ask(manager, notice, "Text"), 409, "TOO_MANY_QUERIES");
  }

  /** Completing closes the query; reopening does not open it again (FR-023). */
  @Test
  @DisplayName("Erledigen schließt die Rückfrage mit Ablauf, Wiederöffnen hält sie geschlossen")
  void completionCloses() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    assertThat(json(complete(manager, notice)).path("query").asString()).isEqualTo("CLOSED");

    assertThat(query(query).getDate("expiresAt"))
        .isNotNull()
        .isEqualTo(stored().getFirst().getDate("expiresAt"));
    assertRefused(answer(person, id, query, "Text"), 409, "QUERY_NOT_OPEN");
    assertThat(json(person, "/api/mandates/queries").path("mandates").size()).isZero();
    assertThat(json(person, "/api/mandates/" + id + "/queries").path("queries").size())
        .isEqualTo(1);

    json(reopen(manager, notice));
    assertThat(query(query).keySet()).doesNotContain("expiresAt");
    assertThat(query(query).getString("status")).isEqualTo("CLOSED");
    json(ask(manager, notice, "Noch einmal"));
  }

  /** An answer counts once, also at an archived mandate (FR-022). */
  @Test
  @DisplayName("eine Antwort je Rückfrage, auch am archivierten Mandat")
  void onceAndArchived() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    storeDirectly(id, new Document("status", "ARCHIVED"));

    json(answer(person, id, query, "Erste"));

    assertRefused(answer(person, id, query, "Zweite"), 409, "QUERY_NOT_OPEN");
    assertThat(
            json(person, "/api/mandates/" + id + "/queries")
                .path("queries")
                .get(0)
                .path("answer")
                .asString())
        .isEqualTo("Erste");
    assertThat(events("OFFICE_QUERY_ANSWERED")).isEqualTo(1);
  }

  /** An answer and a completion at the same time leave a consistent state (T-G15). */
  @Test
  @DisplayName("Antwort während einer anderen Änderung der Meldung: wiederholt, nicht verloren")
  void simultaneousAnswer() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    String notice = onlyNotice();

    MvcResult answered =
        SlowConcurrentWriter.during(
            "office_notices", new Document("_id", notice), () -> answer(person, id, query, "Text"));

    assertThat(answered.getResponse().getStatus()).as(body(answered)).isEqualTo(200);
    assertThat(stored().getFirst().getString("status")).isEqualTo("NEW");
    assertThat(stored().getFirst().getString("query")).isEqualTo("ANSWERED");
  }

  /** The texts go with the mandate, and none is written while it goes (FR-024, T-G14). */
  @Test
  @DisplayName("Löschung des Mandats entfernt die Rückfragen; nach der Kürzung keine neue")
  void removedWithMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    openQuery(person, id);
    String notice = onlyNotice();
    TrustedPerson manager = manager();
    json(complete(manager, notice));
    json(reopen(manager, notice));
    storeDirectly(id, new Document("retention.reducedAt", Date.from(clock.instant())));
    assertRefused(ask(manager, notice, "Text"), 409, "MANDATE_NOT_AVAILABLE");

    MvcResult deleted =
        postJson(
            person,
            "/api/mandates/" + id + "/deletion",
            "{\"version\":%d,\"confirmed\":true}".formatted(versionOf(person, id)));

    assertThat(deleted.getResponse().getStatus()).as(body(deleted)).isEqualTo(204);
    assertThat(count("mandate_queries", new Document())).isZero();
  }

  /** The first asked mandate comes first; one with two queries is named once (FR-021). */
  @Test
  @DisplayName("Hinweisliste: älteste zuerst, je Mandat einmal, höchstens 100")
  void hintOrder() throws Exception {
    TrustedPerson person = loggedIn();
    final String first = createClosedMandate(person);
    clock.advance(Duration.ofMinutes(1));
    final String second = createClosedMandate(person);
    clock.advance(Duration.ofMinutes(1));
    terminate(person, second, "2026-09-30");
    TrustedPerson manager = manager();
    for (int i : new int[] {1, 0, 2}) {
      String notice = stored().get(i).getString("_id");
      clock.advance(Duration.ofMinutes(1));
      open(manager, notice);
      json(ask(manager, notice, "Text " + i));
    }

    JsonNode mandates = json(person, "/api/mandates/queries").path("mandates");

    assertThat(mandates.valueStream().map(entry -> entry.path("mandateId").asString()))
        .containsExactly(second, first);
    assertThat(
            json(person, "/api/mandates/" + second + "/queries")
                .path("queries")
                .valueStream()
                .map(entry -> entry.path("question").asString()))
        .containsExactly("Text 2", "Text 1");
  }

  /** Nothing may refuse a request whose answer is stored already. */
  @Test
  @DisplayName("Antwort trotz erreichter Lesegrenze: gespeichert und bestätigt")
  void answerNeedsNoRead() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String query = openQuery(person, id);
    mongo
        .getCollection("usage_limits")
        .updateMany(
            new Document("_id", new Document("$regex", "MANDATE_READ")),
            new Document("$set", new Document("count", 1_000_000)));
    assertRefused(get(person, "/api/mandates/" + id + "/queries"), 429, "USAGE_LIMIT_EXCEEDED");

    JsonNode answered = json(answer(person, id, query, "Text")).path("queries").get(0);

    assertThat(answered.path("status").asString()).isEqualTo("ANSWERED");
    assertThat(answered.path("answer").asString()).isEqualTo("Text");
  }

  /** An unreadable version does not hide the answer that makes the notice new (FR-023). */
  @Test
  @DisplayName("Version unlesbar: Die Meldung zeigt die Antwort trotzdem")
  void answerWithoutReadableVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    json(answer(person, id, openQuery(person, id), "Die östliche."));
    damage("mandate_versions", "content", id);

    JsonNode details = open(manager(), onlyNotice());

    assertThat(details.path("notice").path("mandateState").asString()).isEqualTo("UNREADABLE");
    assertThat(details.path("queries").get(0).path("answer").asString()).isEqualTo("Die östliche.");
  }

  /** A notice whose answer could not be shown stays new (FR-023, SC-007). */
  @Test
  @DisplayName("Antwort unlesbar: Die Meldung bleibt neu und lässt sich nicht erledigen")
  void unreadableAnswerStaysNew() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    json(answer(person, id, openQuery(person, id), "Text"));
    damage("mandate_queries", "answer", id);
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    MvcResult result = get(manager, NOTICES + "/" + notice);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(500);
    assertThat(stored().getFirst().getString("status")).isEqualTo("NEW");
    assertRefused(complete(manager, notice), 409, "NOTICE_UNREAD");
  }

  /**
   * Makes an encrypted field of a mandate unreadable.
   *
   * @param collection the collection
   * @param field the field
   * @param mandateId the mandate
   */
  private void damage(String collection, String field, String mandateId) {
    asAdministrator(
        collection,
        stored ->
            stored.updateMany(
                new Document("mandateId", mandateId),
                new Document("$set", new Document(field, new Binary(new byte[64])))));
  }

  /**
   * Opens the only notice and asks a query.
   *
   * @param person the owner of the mandate
   * @param id the mandate
   * @return the query
   * @throws Exception if a request fails or is refused
   */
  private String openQuery(TrustedPerson person, String id) throws Exception {
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);
    json(ask(manager, notice, "Welche Halle?"));
    return queryId(person, id);
  }

  /**
   * The newest query of a mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @return its ID
   * @throws Exception if the request fails or is refused
   */
  private String queryId(TrustedPerson person, String id) throws Exception {
    return json(person, "/api/mandates/" + id + "/queries")
        .path("queries")
        .get(0)
        .path("id")
        .asString();
  }

  /**
   * A stored query.
   *
   * @param id the query
   * @return the document
   */
  private Document query(String id) {
    Document found = mongo.getCollection("mandate_queries").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * The first security event of a type.
   *
   * @param type the type
   * @return the document
   */
  private Document event(String type) {
    Document found =
        mongo.getCollection("security_events").find(new Document("type", type)).first();
    assertThat(found).as(type).isNotNull();
    return found;
  }

  /**
   * Checks an error at the field {@code text}.
   *
   * @param result the result
   * @param code the expected code
   * @throws Exception if the body cannot be read
   */
  private static void assertField(MvcResult result, String code) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    JsonNode errors = JSON.readTree(body(result)).path("errors");
    assertThat(errors.size()).isEqualTo(1);
    assertThat(errors.get(0).path("field").asString()).isEqualTo("text");
    assertThat(errors.get(0).path("code").asString()).isEqualTo(code);
  }
}
