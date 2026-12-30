package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.TransferRequests;
import de.vera.next.support.SlowConcurrentWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** The questions from the view of the trusted person (050 US1 to US3). */
class QuestionIT extends QuestionIntegrationTest {

  private static final String UNKNOWN = "AAAAAAAAAAAAAAAAAAAAAA";

  /** The answer confirms the question; it is trimmed and keeps its line breaks (FR-003). */
  @Test
  @DisplayName("Frage gestellt: bestätigt mit Zeitpunkt und Stand, in der eigenen Liste")
  void asks() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result =
        ask(person, "  Rabatt für Silo  ", " Gilt der Rabatt?\n„20 %“ steht da. \n", null);

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    JsonNode details = JSON.readTree(body(result));
    JsonNode question = details.path("question");
    assertThat(question.path("subject").asString()).isEqualTo("Rabatt für Silo");
    assertThat(question.path("mandateNumber").isNull()).isTrue();
    assertThat(question.path("status").asString()).isEqualTo("WAITING");
    assertThat(Instant.parse(question.path("askedAt").asString())).isEqualTo(clock.instant());
    assertThat(question.path("unread").asBoolean()).isFalse();
    JsonNode entry = details.path("entries").get(0);
    assertThat(details.path("entries").size()).isEqualTo(1);
    assertThat(entry.path("side").asString()).isEqualTo("TRUSTED_PERSON");
    assertThat(entry.path("writtenBy").isNull()).isTrue();
    assertThat(entry.path("text").asString()).isEqualTo("Gilt der Rabatt?\n„20 %“ steht da.");
    assertThat(subjects(read(person, OWN))).containsExactly("Rabatt für Silo");
    assertThat(
            count(
                "security_events",
                new Document("type", "QUESTION_CHANGED")
                    .append("userId", person.id().value())
                    .append("subjectIds", List.of(question.path("id").asString()))
                    .append("details.action", "ASKED")))
        .isEqualTo(1);
  }

  /** Wrong values are answered at their field, and nothing is stored (FR-002, T-Q6). */
  @Test
  @DisplayName("Betreff und Text: fehlend, zu kurz, zu lang, Steuerzeichen, Zeilenumbruch")
  void refusesInvalidTexts() throws Exception {
    TrustedPerson person = loggedIn();
    String text = "Was gilt?";

    assertInvalid(ask(person, null, text, null), "subject", "REQUIRED");
    assertInvalid(ask(person, "  ", text, null), "subject", "REQUIRED");
    assertInvalid(ask(person, "ab", text, null), "subject", "LENGTH");
    assertInvalid(ask(person, "x".repeat(121), text, null), "subject", "LENGTH");
    assertInvalid(ask(person, "Zeile\nzwei", text, null), "subject", "INVALID_CHARACTERS");
    assertInvalid(ask(person, "Rabatt", null, null), "text", "REQUIRED");
    assertInvalid(ask(person, "Rabatt", "x".repeat(2001), null), "text", "LENGTH");
    assertInvalid(ask(person, "Rabatt", "a\u0000b", null), "text", "INVALID_CHARACTERS");
    assertInvalid(ask(person, "Rabatt", "a\u202Eb", null), "text", "INVALID_CHARACTERS");
    MvcResult both = ask(person, "ab", null, null);
    assertThat(JSON.readTree(body(both)).path("errors").size()).isEqualTo(2);
    assertThat(count(COLLECTION, new Document())).isZero();

    assertThat(ask(person, "🚜".repeat(120), "🚜".repeat(2000), null).getResponse().getStatus())
        .isEqualTo(201);
  }

  /** Only the own questions, the last changed first, page by page (FR-004). */
  @Test
  @DisplayName("eigene Liste: zuletzt geänderte zuerst, je 50, hinter dem Ende die letzte Seite")
  void listsOwn() throws Exception {
    TrustedPerson person = loggedIn();
    String first = asked(person, "Erste");
    clock.advance(Duration.ofMinutes(1));
    asked(person, "Zweite");
    asked(loggedIn(), "Fremde");
    assertThat(subjects(read(person, OWN))).containsExactly("Zweite", "Erste");

    clock.advance(Duration.ofMinutes(1));
    ok(write(person, OWN, first, "Noch etwas", 1));
    assertThat(subjects(read(person, OWN))).containsExactly("Erste", "Zweite");

    copies(first, 49);
    JsonNode last = read(person, OWN + "?page=7");
    assertThat(last.path("page").asInt()).isEqualTo(1);
    assertThat(last.path("size").asInt()).isEqualTo(50);
    assertThat(last.path("totalItems").asInt()).isEqualTo(51);
    assertThat(last.path("items").size()).isEqualTo(1);
    assertInvalid(get(person, OWN + "?page=-1"), "page", "OUT_OF_RANGE");
    assertInvalid(get(person, OWN + "?page=100001"), "page", "OUT_OF_RANGE");
  }

  /** Foreign, unknown and malformed IDs cannot be told apart (FR-004, FR-021, T-Q1). */
  @Test
  @DisplayName("fremde, unbekannte und falsch geformte Kennung: gleich 404, nichts geändert")
  void hidesForeignQuestions() throws Exception {
    String foreign = asked(loggedIn(), "Fremde");
    TrustedPerson person = loggedIn();
    Document before = stored(foreign);
    String expected = withoutCorrelation(get(person, OWN + "/" + UNKNOWN));

    for (String id : List.of(foreign, UNKNOWN, "x")) {
      for (MvcResult result :
          List.of(
              get(person, OWN + "/" + id),
              write(person, OWN, id, "Hallo", 1),
              close(person, OWN, id, 1))) {
        assertThat(result.getResponse().getStatus()).as(id).isEqualTo(404);
        assertThat(withoutCorrelation(result)).isEqualTo(expected);
      }
    }
    assertThat(stored(foreign)).isEqualTo(before);
  }

  /** The hint stays until the question is opened (FR-014, SC-002). */
  @Test
  @DisplayName("Antwort zählt als neu, bis die Frage geöffnet ist; Verfasser bleibt ungenannt")
  void showsNews() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    String id = asked(person, "Rabatt");
    assertThat(unread(person)).isZero();

    ok(write(manager, OFFICE, id, "Ja, ab drei Silos.", 1));

    assertThat(unread(person)).isEqualTo(1);
    assertThat(read(person, OWN).path("items").get(0).path("unread").asBoolean()).isTrue();
    assertThat(unread(person)).isEqualTo(1);
    MvcResult opened = get(person, OWN + "/" + id);
    JsonNode answer = ok(opened).path("entries").get(1);
    assertThat(answer.path("side").asString()).isEqualTo("OFFICE");
    assertThat(answer.path("writtenBy").isNull()).isTrue();
    assertThat(answer.path("text").asString()).isEqualTo("Ja, ab drei Silos.");
    assertThat(body(opened)).doesNotContain(manager.username());
    assertThat(unread(person)).isZero();
    assertThat(read(person, OWN).path("items").get(0).path("unread").asBoolean()).isFalse();
  }

  /** Nothing readable is stored, and no ciphertext can be moved (FR-017, T-Q5). */
  @Test
  @DisplayName("verschlüsselt gespeichert; vertauschte Texte sind nicht lesbar, der Rest schon")
  void encryptsTexts() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Geheimer Betreff");
    ok(write(person, OWN, id, "Zweiter Beitrag", 1));
    Document stored = stored(id);
    assertThat(stored.toJson()).doesNotContain("Geheim", "gilt", "Zweiter");

    Binary second = stored.getList("entries", Document.class).get(1).get("text", Binary.class);
    mongo
        .getCollection(COLLECTION)
        .updateOne(
            new Document("_id", id),
            new Document("$set", new Document("entries.0.text", second).append("subject", second)));

    JsonNode details = read(person, OWN + "/" + id);
    assertThat(details.path("question").path("subject").isNull()).isTrue();
    assertThat(details.path("entries").get(0).path("text").isNull()).isTrue();
    assertThat(details.path("entries").get(1).path("text").asString()).isEqualTo("Zweiter Beitrag");
  }

  /** Both sides write under one question; the status follows who wrote last (FR-011, FR-012). */
  @Test
  @DisplayName("hin und her schreiben: Stand, Beginn des Stands und Ablauf folgen dem Beitrag")
  void repliesUntilClosed() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    String id = asked(person, "Rabatt");
    Instant asked = clock.instant();
    assertThat(stored(id)).doesNotContainKey("expiresAt");

    clock.advance(Duration.ofMinutes(1));
    ok(write(person, OWN, id, "Es geht um das neue Silo.", 1));
    assertThat(stored(id).getDate("since").toInstant()).isEqualTo(asked);

    clock.advance(Duration.ofMinutes(1));
    ok(write(manager, OFFICE, id, "Welche Bauart?", 2));
    Instant answered = clock.instant();
    assertThat(stored(id)).containsEntry("status", "ANSWERED").containsEntry("unread", true);
    assertThat(stored(id).getDate("since").toInstant()).isEqualTo(answered);
    assertThat(stored(id).getDate("expiresAt")).isEqualTo(in731Days(answered));

    clock.advance(Duration.ofMinutes(1));
    JsonNode replied = ok(write(person, OWN, id, "Beton.", 3));
    assertThat(replied.path("question").path("status").asString()).isEqualTo("WAITING");
    assertThat(stored(id)).doesNotContainKey("expiresAt").containsEntry("unread", false);

    clock.advance(Duration.ofMinutes(1));
    JsonNode closed = ok(close(person, OWN, id, 4));
    assertThat(closed.path("question").path("status").asString()).isEqualTo("CLOSED");
    assertThat(closed.path("entries").size()).isEqualTo(4);
    assertThat(stored(id).getDate("expiresAt")).isEqualTo(in731Days(clock.instant()));
    assertRefused(write(person, OWN, id, "Doch noch etwas", 4), 409, "QUESTION_CLOSED");
    assertRefused(close(person, OWN, id, 4), 409, "QUESTION_CLOSED");
  }

  /** Nobody writes past an entry he has not seen; a number must be sent (FR-015, T-Q7). */
  @Test
  @DisplayName("nicht gesehener Beitrag: 409 QUESTION_CHANGED, nichts gespeichert")
  void refusesUnseen() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Rabatt");
    ok(write(manager(), OFFICE, id, "Ja.", 1));
    Document before = stored(id);

    assertRefused(write(person, OWN, id, "Hallo?", 1), 409, "QUESTION_CHANGED");
    assertRefused(close(person, OWN, id, 1), 409, "QUESTION_CHANGED");
    assertInvalid(write(person, OWN, id, "Hallo?", null), "seenEntries", "REQUIRED");
    assertInvalid(write(person, OWN, id, "Hallo?", 0), "seenEntries", "OUT_OF_RANGE");
    assertInvalid(close(person, OWN, id, 51), "seenEntries", "OUT_OF_RANGE");
    assertInvalid(write(person, OWN, id, " ", 2), "text", "REQUIRED");

    assertThat(stored(id)).isEqualTo(before);
  }

  /** The last of 50 entries can still be followed by the closing (FR-011). */
  @Test
  @DisplayName("höchstens 50 Beiträge; abschließen geht danach noch")
  void limitsEntries() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Rabatt");
    for (int seen = 1; seen < 50; seen++) {
      ok(write(person, OWN, id, "Beitrag", seen));
    }

    assertRefused(write(person, OWN, id, "Beitrag", 50), 409, "TOO_MANY_ENTRIES");
    ok(close(person, OWN, id, 50));
  }

  /** A concurrent change makes the request start again instead of overwriting it (FR-015). */
  @Test
  @DisplayName("gleichzeitige Änderung: Beitrag wird wiederholt und geht nicht verloren")
  void survivesConcurrentChange() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Rabatt");

    MvcResult result =
        SlowConcurrentWriter.during(
            COLLECTION, new Document("_id", id), () -> write(person, OWN, id, "Nachtrag", 1));

    assertThat(ok(result).path("entries").size()).isEqualTo(2);
    assertThat(stored(id).getList("entries", Document.class)).hasSize(2);
  }

  /** An own mandate the office knows is stored with its number (FR-005). */
  @Test
  @DisplayName("Bezug auf ein eigenes abgeschlossenes Mandat: nur die Nummer in der Antwort")
  void refersToMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createClosedMandate(person);

    String id = asked(person, "Zum Schein", mandate);

    MvcResult opened = get(person, OWN + "/" + id);
    assertThat(ok(opened).path("question").path("mandateNumber").asInt()).isEqualTo(30000);
    assertThat(body(opened)).doesNotContain(mandate);
    assertThat(stored(id)).containsEntry("mandateId", mandate);
    assertThat(count("security_events", new Document("subjectIds", List.of(id, mandate))))
        .isEqualTo(1);
  }

  /** Every other mandate is refused alike, so nothing is learned about it (FR-005, T-Q3). */
  @Test
  @DisplayName("fremdes, unbekanntes, nie abgeschlossenes, eingeschränktes Mandat: gleich 422")
  void refusesOtherMandates() throws Exception {
    TrustedPerson person = loggedIn();
    String foreign = createClosedMandate(loggedIn());
    String neverClosed = createMandate(person);
    String restricted = createClosedMandate(person);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));

    for (String mandate : List.of(foreign, neverClosed, restricted, UNKNOWN, "x", "")) {
      MvcResult result = ask(person, "Zum Schein", "Was gilt?", mandate);
      assertInvalid(result, "mandateId", "NOT_ALLOWED");
      assertThat(body(result)).doesNotContain("30000", "30001", "30002");
    }
    assertThat(count(COLLECTION, new Document())).isZero();
  }

  /** The question stays with who asked it when its mandate changes hands (Assumptions). */
  @Test
  @DisplayName("Übergabe des Mandats: die Frage bleibt bei der fragenden Person")
  void staysAfterTransfer() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String id = asked(from, "Zum Schein", mandate);

    TransferRequests.handOver(from, to, mandate);

    assertThat(get(to, OWN + "/" + id).getResponse().getStatus()).isEqualTo(404);
    ok(write(from, OWN, id, "Noch etwas", 1));
    assertInvalid(ask(from, "Zum Schein", "Was gilt?", mandate), "mandateId", "NOT_ALLOWED");
  }

  /**
   * Used up limits refuse further requests (FR-021, T-Q9).
   *
   * @param kind the limit
   */
  @ParameterizedTest
  @ValueSource(strings = {"QUESTION_ASK", "QUESTION_REPLY", "QUESTION_READ"})
  @DisplayName("Grenze erreicht: 429")
  void limits(String kind) throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Rabatt");
    ok(write(person, OWN, id, "Nachtrag", 1));
    read(person, OWN);
    mongo
        .getCollection("usage_limits")
        .updateMany(
            new Document("_id", new Document("$regex", kind)),
            new Document("$set", new Document("count", 10_000)));

    MvcResult result =
        switch (kind) {
          case "QUESTION_ASK" -> ask(person, "Rabatt", "Was gilt?", null);
          case "QUESTION_REPLY" -> write(person, OWN, id, "Nachtrag", 2);
          default -> get(person, OWN + "/count");
        };

    assertRefused(result, 429, "USAGE_LIMIT_EXCEEDED");
  }

  /**
   * The number in the hint.
   *
   * @param person the trusted person
   * @return the number of questions with news
   * @throws Exception if the request fails
   */
  private int unread(TrustedPerson person) throws Exception {
    return read(person, OWN + "/count").path("unread").asInt();
  }

  /**
   * Stores copies of a question.
   *
   * @param id the question
   * @param number how many
   */
  private void copies(String id, int number) {
    for (int i = 0; i < number; i++) {
      Document copy = new Document(stored(id));
      copy.put("_id", String.format("copy%018d", i));
      mongo.getCollection(COLLECTION).insertOne(copy);
    }
  }

  /**
   * The body of a refusal without its correlation ID.
   *
   * @param result the refusal
   * @return the body
   * @throws Exception if it cannot be read
   */
  private static String withoutCorrelation(MvcResult result) throws Exception {
    return body(result).replaceAll("\"correlationId\":\"[^\"]*\"", "");
  }

  /**
   * When a question changed now expires.
   *
   * @param changedAt the last change
   * @return 731 days later
   */
  private static Date in731Days(Instant changedAt) {
    return Date.from(changedAt.plus(Duration.ofDays(731)));
  }
}
