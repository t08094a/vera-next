package de.vera.next.question;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.util.AopTestUtils.getUltimateTargetObject;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateTestData;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** The questions from the view of the office (050 US1 to US3). */
class OfficeQuestionIT extends QuestionIntegrationTest {

  @MockitoSpyBean private SecurityEventLog securityEvents;

  /** Waiting ones by waiting time, the others newest first (FR-006, FR-009). */
  @Test
  @DisplayName(
      "Listen: am längsten wartende zuerst, beantwortete und abgeschlossene neueste zuerst")
  void lists() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    List<String> ids = new ArrayList<>();
    for (String subject : List.of("Eins", "Zwei", "Drei", "Vier")) {
      ids.add(asked(person, subject));
      clock.advance(Duration.ofMinutes(1));
    }
    ok(write(person, OWN, ids.getFirst(), "Eilt!", 1));
    assertThat(subjects(read(manager, OFFICE))).containsExactly("Eins", "Zwei", "Drei", "Vier");

    ok(write(manager, OFFICE, ids.get(1), "Ja.", 1));
    clock.advance(Duration.ofMinutes(1));
    ok(write(manager, OFFICE, ids.get(2), "Nein.", 1));
    ok(close(person, OWN, ids.get(3), 1));

    assertThat(subjects(read(manager, OFFICE + "?status=WAITING"))).containsExactly("Eins");
    assertThat(subjects(read(manager, OFFICE + "?status=ANSWERED")))
        .containsExactly("Drei", "Zwei");
    assertThat(subjects(read(manager, OFFICE + "?status=CLOSED"))).containsExactly("Vier");
    assertThat(read(manager, OFFICE + "/count").path("waiting").asInt()).isEqualTo(1);
    assertInvalid(get(manager, OFFICE + "?page=-1"), "page", "OUT_OF_RANGE");
    assertThat(get(manager, OFFICE + "?status=ALLE").getResponse().getStatus()).isEqualTo(400);
  }

  /** The office sees who asked, the phone number and who answered, never more of the mandate. */
  @Test
  @DisplayName("geöffnete Frage: Name, Telefon, Mandatsnummer und Verfasser, sonst nichts")
  void opens() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    String mandate = createClosedMandate(person);
    String id = asked(person, "Zum Schein", mandate);
    ok(write(manager, OFFICE, id, "Ist unterwegs.", 1));

    MvcResult result = get(clerk(), OFFICE + "/" + id);

    JsonNode details = ok(result);
    assertThat(details.path("question").path("trustedPerson").asString())
        .isEqualTo("Test " + person.username());
    assertThat(details.path("question").path("mandateNumber").asInt()).isEqualTo(30000);
    assertThat(details.path("phone").asString()).isEqualTo("+49 911 000000");
    assertThat(details.path("entries").get(0).path("writtenBy").isNull()).isTrue();
    assertThat(details.path("entries").get(1).path("writtenBy").asString())
        .isEqualTo(manager.username());
    String list = body(get(clerk(), OFFICE + "?status=ANSWERED"));
    assertThat(body(result) + list).doesNotContain(mandate, MandateTestData.NAME);
  }

  /** Without stored details the user name stands for the trusted person. */
  @Test
  @DisplayName("Vertrauensperson ohne Angaben: Benutzerkennung, keine Telefonnummer")
  void withoutDetails() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    String id = asked(person, "Rabatt");

    JsonNode details = read(clerk(), OFFICE + "/" + id);

    assertThat(details.path("question").path("trustedPerson").asString())
        .isEqualTo(person.username());
    assertThat(details.path("phone").isNull()).isTrue();
  }

  /** The clerk answers and closes too; everybody else is refused (FR-008, FR-010, SC-003, T-Q2). */
  @Test
  @DisplayName("Schreibkraft antwortet und schließt ab; Administrator und Vertrauensperson nicht")
  void checksRoles() throws Exception {
    String id = asked(loggedIn(), "Rabatt");
    TrustedPerson clerk = clerk();

    read(clerk, OFFICE + "/" + id);
    JsonNode answered = ok(write(clerk, OFFICE, id, "Ja.", 1));
    assertThat(answered.path("entries").path(1).path("writtenBy").asString())
        .isEqualTo(clerk.username());
    for (TrustedPerson other : List.of(loggedIn(), withRoles("ADMINISTRATOR"))) {
      for (String path : List.of("", "/count", "/" + id)) {
        assertThat(get(other, OFFICE + path).getResponse().getStatus()).isEqualTo(403);
      }
      assertThat(write(other, OFFICE, id, "Nein.", 2).getResponse().getStatus()).isEqualTo(403);
      assertThat(close(other, OFFICE, id, 2).getResponse().getStatus()).isEqualTo(403);
    }
    assertThat(get(clerk, OWN).getResponse().getStatus()).isEqualTo(403);
    assertThat(stored(id).getList("entries", Document.class)).hasSize(2);
    assertThat(ok(close(clerk, OFFICE, id, 2)).path("question").path("status").asString())
        .isEqualTo("CLOSED");
  }

  /** The office cannot close what it never answered; the asker is told of the closing (FR-013). */
  @Test
  @DisplayName("abschließen erst nach einer Antwort; die Vertrauensperson erfährt davon")
  void closesAfterAnswer() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    String id = asked(person, "Rabatt");

    assertRefused(close(manager, OFFICE, id, 1), 409, "QUESTION_UNANSWERED");
    ok(write(manager, OFFICE, id, "Ja.", 1));
    ok(write(person, OWN, id, "Danke!", 2));
    assertRefused(close(manager, OFFICE, id, 2), 409, "QUESTION_CHANGED");
    JsonNode closed = ok(close(manager, OFFICE, id, 3));

    assertThat(closed.path("question").path("status").asString()).isEqualTo("CLOSED");
    assertThat(read(person, OWN + "/count").path("unread").asInt()).isEqualTo(1);
    assertRefused(write(manager, OFFICE, id, "Noch etwas", 3), 409, "QUESTION_CLOSED");
    assertThat(actions(id)).containsExactly("ASKED", "ANSWERED", "REPLIED", "CLOSED");
  }

  /** Reads name questions and mandates; the number in the menu is no read (FR-018). */
  @Test
  @DisplayName("Lesen protokolliert mit Frage und Mandat, die Zahl im Menü nicht")
  void recordsReads() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createClosedMandate(person);
    String id = asked(person, "Zum Schein", mandate);
    TrustedPerson clerk = clerk();
    Document reads =
        new Document("type", "QUESTIONS_READ")
            .append("userId", clerk.id().value())
            .append("subjectIds", List.of(id, mandate));

    read(clerk, OFFICE + "/count");
    assertThat(count("security_events", reads)).isZero();
    read(clerk, OFFICE);
    assertThat(count("security_events", reads)).isEqualTo(1);
    read(clerk, OFFICE + "/" + id);
    assertThat(count("security_events", reads)).isEqualTo(2);
  }

  /** Without the event there are no data and no change (FR-018, T-Q8). */
  @Test
  @DisplayName("ohne Protokolleintrag 503, keine Daten und keine Änderung")
  void nothingWithoutEvent() throws Exception {
    TrustedPerson person = loggedIn();
    String id = asked(person, "Geheimer Betreff");
    TrustedPerson manager = manager();
    SecurityEventLog target = getUltimateTargetObject(securityEvents);
    SecurityEventNotRecordedException failure =
        new SecurityEventNotRecordedException(
            SecurityEventType.QUESTIONS_READ, new IllegalStateException());
    doThrow(failure)
        .when(target)
        .record(
            argThat(event -> event != null && event.type() == SecurityEventType.QUESTIONS_READ));
    doThrow(failure)
        .when(target)
        .recordInTransaction(
            argThat(event -> event != null && event.type() == SecurityEventType.QUESTION_CHANGED));

    List<MvcResult> results =
        List.of(
            get(manager, OFFICE),
            get(manager, OFFICE + "/" + id),
            write(manager, OFFICE, id, "Ja.", 1),
            ask(person, "Zweite", "Was gilt?", null),
            close(person, OWN, id, 1));
    reset(target);

    for (MvcResult result : results) {
      assertThat(result.getResponse().getStatus()).isEqualTo(503);
      assertThat(body(result)).doesNotContain("Geheim");
    }
    assertThat(count(COLLECTION, new Document())).isEqualTo(1);
    assertThat(stored(id)).containsEntry("status", "WAITING");
    assertThat(stored(id).getList("entries", Document.class)).hasSize(1);
  }

  /** Unknown and malformed IDs behave alike (FR-021). */
  @Test
  @DisplayName("unbekannte und falsch geformte Kennung: 404")
  void unknownQuestion() throws Exception {
    TrustedPerson manager = manager();
    for (String id : List.of("AAAAAAAAAAAAAAAAAAAAAA", "x")) {
      assertThat(get(manager, OFFICE + "/" + id).getResponse().getStatus()).isEqualTo(404);
      assertThat(write(manager, OFFICE, id, "Ja.", 1).getResponse().getStatus()).isEqualTo(404);
      assertThat(close(manager, OFFICE, id, 1).getResponse().getStatus()).isEqualTo(404);
    }
  }

  /**
   * Reads and changes count towards the limits of the office (FR-021).
   *
   * @param kind the limit
   * @param change whether it concerns changes
   */
  @ParameterizedTest
  @CsvSource({"OFFICE_READ,false", "OFFICE_CHANGE,true"})
  @DisplayName("Grenzen der Geschäftsstelle: 429")
  void limits(String kind, boolean change) throws Exception {
    String id = asked(loggedIn(), "Rabatt");
    TrustedPerson manager = manager();
    read(manager, OFFICE);
    ok(write(manager, OFFICE, id, "Ja.", 1));
    mongo
        .getCollection("usage_limits")
        .updateMany(
            new Document("_id", new Document("$regex", kind)),
            new Document("$set", new Document("count", 10_000)));

    MvcResult result =
        change ? write(manager, OFFICE, id, "Doch nicht.", 2) : get(manager, OFFICE + "/count");

    assertRefused(result, 429, "USAGE_LIMIT_EXCEEDED");
  }

  /**
   * The recorded actions of a question in their order.
   *
   * @param id the question
   * @return the actions
   */
  private List<String> actions(String id) {
    return mongo
        .getCollection("security_events")
        .find(new Document("type", "QUESTION_CHANGED").append("subjectIds", id))
        .sort(new Document("occurredAt", 1))
        .map(event -> event.get("details", Document.class).getString("action"))
        .into(new ArrayList<>());
  }
}
