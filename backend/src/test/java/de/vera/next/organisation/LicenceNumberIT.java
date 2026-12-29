package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Licence number of the association (043 US3, FR-020 to FR-022; plan T-S1 to T-S3, T-S7). */
@ExtendWith(OutputCaptureExtension.class)
class LicenceNumberIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String LICENCE = "/api/admin/organisation/licence";

  @MockitoSpyBean private SecurityEventLog eventsSpy;

  @Autowired private InsurerLicence licence;

  private Administrator admin;

  /** Every test starts with a logged in administrator and without number. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Speichern, unverändert lassen, entfernen; jede Änderung steht im Verlauf (US3.1 bis 3). */
  @Test
  @DisplayName("speichern, unverändert, entfernen; Verlauf mit altem und neuem Wert")
  void change() throws Exception {
    JsonNode empty = json(admin.browser().send(get(LICENCE)));
    assertThat(empty.path("number").isNull()).isTrue();
    assertThat(empty.path("version").asLong()).isZero();
    assertThat(empty.has("lastChangedAt")).isFalse();
    assertThat(licence.number()).isEmpty();

    admin.reauthenticate();
    JsonNode stored = json(change("  VAG 12.3-4/5 (Ä) ", 0));
    assertThat(stored.path("number").asString()).isEqualTo("VAG 12.3-4/5 (Ä)");
    assertThat(stored.path("version").asLong()).isEqualTo(1);
    assertThat(stored.path("lastChangedBy").asString()).isEqualTo(admin.username());
    assertThat(stored.has("lastChangedAt")).isTrue();
    assertThat(licence.number()).contains("VAG 12.3-4/5 (Ä)");
    assertThat(json(change("VAG 12.3-4/5 (Ä)", 1)).path("version").asLong()).isEqualTo(1);

    JsonNode removed = json(change("", 1));
    assertThat(removed.path("number").isNull()).isTrue();
    assertThat(removed.path("version").asLong()).isEqualTo(2);
    assertThat(licence.number()).isEmpty();
    assertThat(json(change(null, 2)).path("version").asLong()).isEqualTo(2);

    List<Document> history =
        mongo
            .getCollection("organisation_history")
            .find()
            .sort(new Document("$natural", 1))
            .map(entry -> entry.getList("changes", Document.class).getFirst())
            .into(new ArrayList<>());
    assertThat(history)
        .extracting(
            entry -> entry.getString("field"),
            entry -> entry.getString("before"),
            entry -> entry.getString("after"))
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("LICENCE_NUMBER", null, "VAG 12.3-4/5 (Ä)"),
            org.assertj.core.groups.Tuple.tuple("LICENCE_NUMBER", "VAG 12.3-4/5 (Ä)", null));
  }

  /** Nur erlaubte Zeichen und höchstens 60; nichts wird gespeichert (FR-020, T-S3). */
  @Test
  @DisplayName("ungültige Eingaben 422 mit Code, Unbekanntes 400")
  void invalid() throws Exception {
    admin.reauthenticate();
    assertThat(string(change("1".repeat(61), 0))).contains("\"number\"", "TOO_LONG");
    for (String number :
        List.of("-1", ".1", "(1)", "1\n2", "1\t", "1_2", "<b>1</b>", "1\u202e2", "Ł1", "\u00a01")) {
      MvcResult result = change(number, 0);
      assertThat(result.getResponse().getStatus()).as(number).isEqualTo(422);
      assertThat(string(result)).as(number).contains("\"number\"", "INVALID_CHARACTERS");
    }
    assertThat(string(change("1", -1))).contains("\"version\"", "OUT_OF_RANGE");
    assertThat(string(send(JSON.createObjectNode().put("number", "1"))))
        .contains("\"version\"", "REQUIRED");
    assertThat(
            send(JSON.createObjectNode().put("number", "1").put("version", 0).put("owner", "x"))
                .getResponse()
                .getStatus())
        .isEqualTo(400);
    assertNothingStored();
    assertThat(json(change("1".repeat(60), 0)).path("version").asLong()).isEqualTo(1);
  }

  /** Ohne erneute Anmeldung 403, veraltet 409 (FR-022, US3.4). */
  @Test
  @DisplayName("ohne erneute Anmeldung 403, veraltet 409")
  void refusals() throws Exception {
    MvcResult refused = change("1", 0);
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(string(refused)).contains("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change("1", 3);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(string(stale)).contains("STALE_VERSION");
    assertNothingStored();
  }

  /** Ohne Sicherheitsereignis entsteht weder Nummer noch Verlauf (FR-022). */
  @Test
  @DisplayName("scheitert das Sicherheitsereignis, bleibt alles unverändert")
  void allOrNothing() throws Exception {
    admin.reauthenticate();
    doThrow(new IllegalStateException("event store down"))
        .when(eventsSpy)
        .recordInTransaction(any());

    assertThat(change("1", 0).getResponse().getStatus()).isGreaterThanOrEqualTo(500);

    assertNothingStored();
  }

  /**
   * Ereignis und Log enthalten die Nummer nicht (T-S7).
   *
   * @param output die Ausgabe der Anwendung
   */
  @Test
  @DisplayName("Ereignis nennt die Art der Änderung, nicht die Nummer")
  void event(CapturedOutput output) throws Exception {
    admin.reauthenticate();
    json(change("Marker 77", 0));

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("LICENCE_NUMBER");
    assertThat(event.toJson()).doesNotContain("Marker");
    assertThat(output.getAll()).doesNotContain("Marker 77");
  }

  /** Asserts that neither number nor history exist. */
  private void assertNothingStored() {
    assertThat(mongo.getCollection("organisation").countDocuments(new Document("_id", "licence")))
        .isZero();
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isZero();
  }

  /**
   * Changes the number.
   *
   * @param number the number or {@code null}
   * @param version the version read before
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(@Nullable String number, long version) throws Exception {
    return send(JSON.createObjectNode().put("number", number).put("version", version));
  }

  /**
   * Sends a change.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult send(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(LICENCE), JSON.writeValueAsString(body));
  }

  /**
   * The body as text.
   *
   * @param result the result
   * @return the text
   * @throws Exception if it cannot be read
   */
  private static String string(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }

  /**
   * The body as JSON.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(string(result)).isEqualTo(200);
    return JSON.readTree(string(result));
  }
}
