package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Setting deletion holds in the web application (tasks.md T040; spec 004 FR-011, FR-011a, US2
 * scenarios 4, 5, 7 and 9; plan T-L6). The web part never reads mandates; that is fixed by {@code
 * ModuleStructureTest.retentionWebPartKnowsNoMandates}, this test checks the answers.
 */
class DeletionHoldIT extends RetentionWebTest {

  /**
   * Without a renewed login nothing is set and the refusal is recorded.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne erneute Anmeldung: 403, nichts gesetzt, Abweisung protokolliert")
  void needsRenewedLogin() throws Exception {
    MvcResult result = set(mandateHold(12345));

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(result).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(count("deletion_holds", new Document())).isZero();
    assertThat(rejections("HOLD_SET", "REAUTHENTICATION_REQUIRED")).isEqualTo(1);
  }

  /**
   * Every rule of data-model.md: Validierungsregeln; unknown fields 400, field rules 422, each
   * refusal in the controller recorded.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Eingabeprüfung: Umfang, Nummer, Grund, Vermerk, unbekannte Felder")
  void validation() throws Exception {
    admin.reauthenticate();
    List<ObjectNode> invalid = new ArrayList<>();
    invalid.add(mandateHold(12345).put("scope", "ALLES"));
    invalid.add(mandateHold(12345).putNull("scope"));
    ObjectNode withoutNumber = mandateHold(12345);
    withoutNumber.remove("mandateNumber");
    invalid.add(withoutNumber);
    invalid.add(instanceHold().put("mandateNumber", 12345));
    invalid.add(mandateHold(9999));
    invalid.add(mandateHold(100000));
    invalid.add(mandateHold(12345).put("reasonKind", "WUNSCH"));
    invalid.add(mandateHold(12345).put("note", ""));
    invalid.add(mandateHold(12345).put("note", "x".repeat(201)));
    invalid.add(mandateHold(12345).put("note", "<script>"));
    invalid.add(mandateHold(12345).put("note", "Zeile\nzwei"));
    ObjectNode withoutNote = mandateHold(12345);
    withoutNote.remove("note");
    invalid.add(withoutNote);
    List<String> failures = new ArrayList<>();

    for (ObjectNode body : invalid) {
      MvcResult result = set(body);
      if (result.getResponse().getStatus() != 422) {
        failures.add(body + ": " + result.getResponse().getStatus());
      }
    }
    MvcResult unknown = set(mandateHold(12345).put("mandateId", "AAAA"));
    MvcResult text = set(mandateHold(12345).put("mandateNumber", "12345"));

    assertThat(failures).isEmpty();
    assertThat(unknown.getResponse().getStatus()).isEqualTo(400);
    assertThat(text.getResponse().getStatus()).isEqualTo(400);
    assertThat(count("deletion_holds", new Document())).isZero();
    assertThat(rejections("HOLD_SET", "INVALID_INPUT")).isEqualTo(invalid.size());
    assertThat(set(mandateHold(10000)).getResponse().getStatus()).isEqualTo(201);
    assertThat(set(mandateHold(99999)).getResponse().getStatus()).isEqualTo(201);
    assertThat(set(mandateHold(12345).put("note", "Az. 12/34-5 (Prüfung), Stand ä")))
        .extracting(r -> r.getResponse().getStatus())
        .isEqualTo(201);
  }

  /**
   * An existing, a never assigned and a deleted number get the same answer and the same list entry
   * (US2 scenario 5, FR-011a).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("vorhandene, nie vergebene und gelöschte Nummer: gleiche Antwort und Liste")
  void sameAnswerForUnknownNumber() throws Exception {
    storeMandate(23456, "ACTIVE");
    storeMandate(34567, "DELETED");
    admin.reauthenticate();
    List<String> answers = new ArrayList<>();

    for (int number : List.of(23456, 34567, 45678)) {
      MvcResult result = set(mandateHold(number));
      assertThat(result.getResponse().getStatus()).isEqualTo(201);
      answers.add(withoutNumber(json(result)));
    }

    assertThat(answers).hasSize(3).allMatch(answers.getFirst()::equals);
    List<String> listed = new ArrayList<>();
    for (JsonNode hold : overview().path("holds")) {
      listed.add(withoutNumber(hold));
    }
    assertThat(listed).hasSize(3).allMatch(listed.getFirst()::equals);
  }

  /**
   * One hold per scope; holds for the instance and for a number exist side by side (FR-011).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("zweite Sperre derselben Nummer: 409 HOLD_EXISTS; Instanz und Nummer nebeneinander")
  void oneHoldPerScope() throws Exception {
    admin.reauthenticate();
    assertThat(set(mandateHold(12345)).getResponse().getStatus()).isEqualTo(201);
    assertThat(set(instanceHold()).getResponse().getStatus()).isEqualTo(201);

    MvcResult again = set(mandateHold(12345).put("reasonKind", "CLAIM"));
    MvcResult instanceAgain = set(instanceHold());

    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("HOLD_EXISTS");
    assertThat(instanceAgain.getResponse().getStatus()).isEqualTo(409);
    assertThat(rejections("HOLD_SET", "HOLD_EXISTS")).isEqualTo(2);
    assertThat(count("deletion_holds", new Document())).isEqualTo(2);
    assertThat(find("deletion_holds", "M-12345")).containsEntry("reasonKind", "TAX_AUDIT");
  }

  /**
   * The list shows scope, reason, note, time and the setting administrator; the event names scope,
   * number and reason but never the note (US2 scenarios 4 and 7).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Liste mit Vermerk und Setzendem; Ereignis ohne Vermerk; Wächter erhöht")
  void listAndEvent() throws Exception {
    admin.reauthenticate();
    MvcResult result = set(mandateHold(12345).put("note", "Außenprüfung Az. 4711"));

    JsonNode hold = json(result);
    assertThat(hold.path("id").asString()).isEqualTo("M-12345");
    assertThat(hold.path("scope").asString()).isEqualTo("MANDATE");
    assertThat(hold.path("mandateNumber").asInt()).isEqualTo(12345);
    assertThat(hold.path("reasonKind").asString()).isEqualTo("TAX_AUDIT");
    assertThat(hold.path("note").asString()).isEqualTo("Außenprüfung Az. 4711");
    assertThat(hold.path("setBy").asString()).isEqualTo(admin.username());
    assertThat(Instant.parse(hold.path("setAt").asString()))
        .isEqualTo(clock.instant().truncatedTo(ChronoUnit.MILLIS));
    assertThat(hold.has("liftEffectiveAt")).isFalse();
    assertThat(overview().path("holds")).hasSize(1);
    assertThat(overview().path("holds").get(0)).isEqualTo(hold);

    Document event = event("DELETION_HOLD_SET");
    assertThat(event.get("details", Document.class))
        .containsEntry("scope", "MANDATE")
        .containsEntry("mandateNumber", "12345")
        .containsEntry("kind", "TAX_AUDIT");
    assertThat(event.toJson()).doesNotContain("4711").doesNotContain("Außenprüfung");
    assertThat(guard()).isEqualTo(1L);
  }

  /**
   * Sets a hold as the administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult set(ObjectNode body) throws Exception {
    return set(admin.browser(), body);
  }

  /**
   * An answer without the parts that name the number.
   *
   * @param hold the hold
   * @return the rest as text
   */
  private static String withoutNumber(JsonNode hold) {
    ObjectNode copy = (ObjectNode) hold.deepCopy();
    copy.remove(List.of("id", "mandateNumber"));
    return copy.toString();
  }

  /**
   * Stores a mandate directly, as existing or deleted.
   *
   * @param number the number
   * @param status the status
   */
  private static void storeMandate(int number, String status) {
    try (var client = MongoTestSupport.openAdministratorClientWithUuids()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("mandates")
          .insertOne(
              new Document("_id", "m-" + number)
                  .append("mandateNumber", number)
                  .append("ownerId", UUID.randomUUID())
                  .append("status", status)
                  .append("version", 1L)
                  .append("creationRequestId", UUID.randomUUID())
                  .append("createdAt", Date.from(Instant.parse("2020-01-01T10:00:00Z"))));
    }
  }

  /**
   * The only event of a type.
   *
   * @param type the type
   * @return the event
   */
  private static Document event(String type) {
    try (var client = MongoTestSupport.openAdministratorClientWithUuids()) {
      List<Document> found =
          client
              .getDatabase(MongoTestSupport.DATABASE)
              .getCollection("security_events")
              .find(new Document("type", type))
              .into(new ArrayList<>());
      assertThat(found).hasSize(1);
      return found.getFirst();
    }
  }
}
