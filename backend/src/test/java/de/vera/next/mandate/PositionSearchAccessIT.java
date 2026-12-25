package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;

/**
 * The search never says anything about mandates of others (026 US4; FR-014, FR-015, FR-017; SC-004;
 * plan T-S1, T-S4, T-S9; tasks.md T025).
 */
class PositionSearchAccessIT extends MandateIntegrationTest {

  private static final String PATH = "/api/mandates/position-search";

  @MockitoSpyBean private SecurityEventLog events;

  /**
   * Searches one mandate.
   *
   * @param person the person
   * @param mandateId the mandate
   * @param options further fields
   * @return the answer
   * @throws Exception if the request fails
   */
  private MvcResult in(TrustedPerson person, String mandateId, String options) throws Exception {
    return postJson(
        person,
        PATH,
        "{\"query\":\"testposition\",\"mandateId\":\"" + mandateId + "\"" + options + "}");
  }

  /** The same position in a foreign mandate changes neither hits nor numbers. */
  @Test
  @DisplayName("gleiche Werte in fremdem Mandat ohne Einfluss auf Treffer und Anzahl")
  void foreignMandatesHaveNoInfluence() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String own = createMandate(a);
    addGeneralPosition(a, own, 0, "deadStock", "10.00");
    String before = PositionSearchIT.search(this, a, "testposition", "");
    String foreign = createMandate(b);
    addGeneralPosition(b, foreign, 0, "deadStock", "10.00");

    String after =
        PositionSearchIT.search(
            this, a, "testposition", ",\"includeArchived\":true,\"includeEarlierVersions\":true");

    assertThat(after).isEqualTo(before).doesNotContain(foreign);
    assertThat((Integer) JsonPath.read(after, "$.total")).isEqualTo(1);
  }

  /** Foreign, restricted, deleted, unknown and malformed IDs give the same answer. */
  @Test
  @DisplayName("fremd, eingeschränkt, gelöscht, unbekannt, falsch geformt: gleiche 404, Ereignis")
  void inaccessibleMandates() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);
    addGeneralPosition(b, foreign, 0, "deadStock", "10.00");
    String restricted = createMandate(a);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    String deleted = createMandate(a);
    storeDirectly(deleted, new Document("status", "DELETED"));

    List<String> answers = new ArrayList<>();
    for (String id :
        List.of(foreign, restricted, deleted, "Z".repeat(22), "kurz", "../../x", "$ne")) {
      MvcResult result = in(a, id, "");
      assertThat(result.getResponse().getStatus()).as(id).isEqualTo(404);
      answers.add(body(result).replaceAll("\"correlationId\":\"[^\"]*\"", ""));
    }

    assertThat(answers).allMatch(answers.getFirst()::equals);
    assertThat(count("security_events", new Document("type", "MANDATE_NOT_ACCESSIBLE")))
        .isEqualTo(7);
    // The three malformed IDs are not repeated in the event.
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_NOT_ACCESSIBLE")
                    .append("subjectIds", new Document("$exists", false))))
        .isEqualTo(3);
    assertThat(count("security_events", new Document("type", "POSITION_SEARCHED"))).isZero();
  }

  /** Searches in foreign mandates use up the limit, so guessing IDs is bounded (FR-017). */
  @Test
  @DisplayName("Suchen in fremden Mandaten zählen zur Grenze")
  void foreignSearchesCount() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 60; i++) {
      assertThat(in(person, "Z".repeat(22), "").getResponse().getStatus()).isEqualTo(404);
    }

    assertThat(in(person, "Z".repeat(22), "").getResponse().getStatus()).isEqualTo(429);
  }

  /** A version that does not exist is answered like a missing mandate. */
  @Test
  @DisplayName("unbekannte Version: 404")
  void unknownVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);

    for (String number : List.of("2", "0", "-1")) {
      assertThat(in(person, id, ",\"versionNumber\":" + number).getResponse().getStatus())
          .as(number)
          .isEqualTo(404);
    }
    assertThat(in(person, id, ",\"versionNumber\":1").getResponse().getStatus()).isEqualTo(200);
  }

  /** Unknown fields and wrong types are refused before anything is searched. */
  @Test
  @DisplayName("unbekannte Felder und falsche Typen: 400")
  void malformedBody() throws Exception {
    TrustedPerson person = loggedIn();
    for (String json :
        List.of(
            "{\"query\":\"pflug\",\"owner\":\"x\"}",
            "{\"query\":{\"$ne\":null}}",
            "{\"query\":\"pflug\",\"includeArchived\":\"ja\"}",
            "[]")) {
      assertThat(postJson(person, PATH, json).getResponse().getStatus()).as(json).isEqualTo(400);
    }
  }

  /** Without recorded read there are no hits (FR-015). */
  @Test
  @DisplayName("ohne Protokolleintrag 503 und keine Treffer")
  void noHitsWithoutEvent() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, 0, "deadStock", "10.00");
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.POSITION_SEARCHED, new IllegalStateException()))
        .when(events)
        .record(argThat(event -> event.type() == SecurityEventType.POSITION_SEARCHED));

    MvcResult result = postJson(person, PATH, "{\"query\":\"testposition\"}");

    assertThat(result.getResponse().getStatus()).isEqualTo(503);
    assertThat(body(result)).doesNotContain("Testposition").doesNotContain(id);
  }
}
