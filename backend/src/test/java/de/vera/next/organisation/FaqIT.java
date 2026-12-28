package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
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
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Frequently asked questions: reading by trusted persons and maintenance by administrators (038
 * US1, US2; plan T-F2 to T-F6).
 */
@ExtendWith(OutputCaptureExtension.class)
class FaqIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation/faq";

  private static final String TRUSTED = "/api/organisation/faq";

  /** Three entries as topic, question and answer. */
  private static final String[][] THREE = {
    {"Beitrag", "Wann wird abgebucht?", "Im Herbst."},
    {"Beitrag", "Wer erstellt die Datei?", "Die Geschäftsstelle.\n\nEinmal im Jahr."},
    {"Schaden", "Wen rufe ich an?", "Die <b>Geschäftsstelle</b>."}
  };

  @MockitoSpyBean private SecurityEventLog eventsSpy;

  private Administrator admin;

  /** Every test starts with a logged in administrator and the shipped questions. */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** Vertrauenspersonen lesen die mitgelieferten Fragen, ohne Angaben zur letzten Änderung. */
  @Test
  @DisplayName("ohne Änderung gelten die mitgelieferten Fragen mit Version 0")
  void shipped() throws Exception {
    JsonNode read = json(trustedPerson().send(get(TRUSTED)));

    assertThat(read.propertyNames()).containsExactly("entries");
    assertThat(read.path("entries")).hasSize(16);
    assertThat(read.path("entries").get(0).propertyNames())
        .containsExactlyInAnyOrder("topic", "question", "answer");
    JsonNode view = json(admin.browser().send(get(ADMIN)));
    assertThat(view.path("version").asLong()).isZero();
    assertThat(view.has("lastChangedAt")).isFalse();
    assertThat(view.path("entries")).isEqualTo(read.path("entries"));
  }

  /** Lesen nur für Vertrauenspersonen, Pflege nur für Administratoren (T-F2). */
  @Test
  @DisplayName("Lesen nur für Vertrauenspersonen, Pflege nur für Administratoren")
  void roles() throws Exception {
    LoginBrowser trusted = trustedPerson();

    assertThat(admin.browser().send(get(TRUSTED)).getResponse().getStatus()).isEqualTo(403);
    assertThat(mvc.perform(get(TRUSTED)).andReturn().getResponse().getStatus()).isEqualTo(401);
    assertThat(trusted.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            trusted
                .sendJson(put(ADMIN), JSON.writeValueAsString(body(0, THREE)))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(mvc.perform(get(ADMIN)).andReturn().getResponse().getStatus()).isEqualTo(401);
  }

  /** Eine Änderung gilt sofort und lässt die Texte unverändert, auch Auszeichnungen. */
  @Test
  @DisplayName("eine Änderung gilt sofort, Texte bleiben wie eingegeben")
  void change() throws Exception {
    admin.reauthenticate();

    JsonNode stored = json(change(0, THREE));

    assertThat(stored.path("version").asLong()).isEqualTo(1);
    assertThat(stored.path("lastChangedBy").asString()).isEqualTo(admin.username());
    JsonNode read = json(trustedPerson().send(get(TRUSTED)));
    assertThat(read.path("entries")).hasSize(3);
    assertThat(read.path("entries").get(1).path("answer").asString()).isEqualTo(THREE[1][2]);
    assertThat(read.path("entries").get(2).path("answer").asString()).isEqualTo(THREE[2][2]);

    // Without a difference nothing is written.
    assertThat(json(change(1, THREE)).path("version").asLong()).isEqualTo(1);
    assertThat(history()).hasSize(1);

    // All entries may go; the shipped questions do not come back.
    assertThat(json(change(1)).path("version").asLong()).isEqualTo(2);
    assertThat(json(trustedPerson().send(get(TRUSTED))).path("entries")).isEmpty();
  }

  /** Der Verlauf nennt nur die betroffenen Einträge (data-model.md: Verlauf). */
  @Test
  @DisplayName("der Verlauf nennt betroffene Einträge alt und neu und die Reihenfolge")
  void changeHistory() throws Exception {
    admin.reauthenticate();
    change(0, THREE);

    String[] other = {"Beitrag", "Wann wird abgebucht?", "Im Oktober."};
    change(1, other, THREE[1], THREE[2]);
    change(2, other, THREE[2]);
    change(3, THREE[2], other);
    change(4, THREE[2], other, THREE[1]);

    List<Document> history = history();
    assertThat(history)
        .hasSize(5)
        .allSatisfy(change -> assertThat(change.getString("field")).isEqualTo("FAQ"));
    assertChange(
        history.get(1),
        "Beitrag – Wann wird abgebucht?: Im Herbst.",
        "Beitrag – Wann wird abgebucht?: Im Oktober.");
    assertChange(
        history.get(2),
        "Beitrag – Wer erstellt die Datei?: Die Geschäftsstelle.\n\nEinmal im Jahr.",
        null);
    assertChange(
        history.get(3),
        "Reihenfolge: Wann wird abgebucht?; Wen rufe ich an?",
        "Reihenfolge: Wen rufe ich an?; Wann wird abgebucht?");
    assertChange(
        history.get(4),
        null,
        "Beitrag – Wer erstellt die Datei?: Die Geschäftsstelle.\n\nEinmal im Jahr.");
  }

  /**
   * Ereignis, Logs und Fehler enthalten keinen Text (T-F6).
   *
   * @param output die Ausgabe der Anwendung
   */
  @Test
  @DisplayName("Ereignis, Logs und Fehlerantworten enthalten keinen Text")
  void noTextOutside(CapturedOutput output) throws Exception {
    admin.reauthenticate();

    change(0, new String[] {"Markerthema", "Markerfrage?", "Markerantwort"});
    MvcResult invalid =
        change(1, new String[] {"Markerthema", "Markerfrage?", "Marker\u202eantwort"});

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("FAQ");
    assertThat(event.toJson()).doesNotContain("Marker");
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(invalid.getResponse().getContentAsString(StandardCharsets.UTF_8))
        .contains("entries[0].answer")
        .contains("INVALID_CHARACTERS")
        .doesNotContain("Marker");
    assertThat(output.getAll()).doesNotContain("Marker");
  }

  /** Ohne erneute Anmeldung 403; veraltet 409; unbekanntes Feld 400; nichts gespeichert. */
  @Test
  @DisplayName("ohne erneute Anmeldung 403; veraltet 409; unbekanntes Feld 400")
  void refusals() throws Exception {
    MvcResult refused = change(0, THREE);
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    admin.reauthenticate();
    MvcResult stale = change(3, THREE);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");
    assertThat(send(body(0, THREE).put("owner", "x")).getResponse().getStatus()).isEqualTo(400);
    assertNothingStored();
  }

  /** Ohne Sicherheitsereignis bleibt alles beim Alten (FR-009). */
  @Test
  @DisplayName("scheitert das Sicherheitsereignis, bleiben Fragen und Verlauf unverändert")
  void allOrNothing() throws Exception {
    admin.reauthenticate();
    doThrow(new IllegalStateException("event store down"))
        .when(eventsSpy)
        .recordInTransaction(any());

    assertThat(change(0, THREE).getResponse().getStatus()).isGreaterThanOrEqualTo(500);

    assertNothingStored();
  }

  /** Die größte erlaubte Liste passt auch mit Zeichen aus drei Byte in eine Anfrage (R5). */
  @Test
  @DisplayName("die größte erlaubte Liste passt in eine Anfrage")
  void largest() throws Exception {
    admin.reauthenticate();
    String[][] entries = new String[50][];
    for (int i = 0; i < entries.length; i++) {
      entries[i] = new String[] {"€€", "€%02d".formatted(i), "€".repeat(395)};
    }

    assertThat(change(0, entries).getResponse().getStatus()).isEqualTo(200);
  }

  /** Asserts that the shipped questions still apply and no history exists. */
  private void assertNothingStored() {
    assertThat(mongo.getCollection("organisation").countDocuments(new Document("_id", "faq")))
        .isZero();
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isZero();
  }

  /**
   * Asserts old and new text of a change.
   *
   * @param change the change
   * @param before the expected old text
   * @param after the expected new text
   */
  private static void assertChange(
      Document change, @Nullable String before, @Nullable String after) {
    assertThat(change.getString("before")).isEqualTo(before);
    assertThat(change.getString("after")).isEqualTo(after);
  }

  /**
   * The changes of the history, oldest first.
   *
   * @return the first change of every entry
   */
  private List<Document> history() {
    return mongo
        .getCollection("organisation_history")
        .find()
        .sort(new Document("$natural", 1))
        .map(entry -> entry.getList("changes", Document.class).getFirst())
        .into(new ArrayList<>());
  }

  /**
   * Logs in a trusted person.
   *
   * @return the logged in browser
   * @throws Exception if a request fails
   */
  private LoginBrowser trustedPerson() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    return browser;
  }

  /**
   * Replaces the questions as administrator.
   *
   * @param version the version
   * @param entries the entries as topic, question and answer
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(long version, String[]... entries) throws Exception {
    return send(body(version, entries));
  }

  /**
   * Sends a change as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult send(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * The body of a change.
   *
   * @param version the version
   * @param entries the entries as topic, question and answer
   * @return the body
   */
  private static ObjectNode body(long version, String[]... entries) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    ArrayNode list = body.putArray("entries");
    for (String[] entry : entries) {
      list.addObject().put("topic", entry[0]).put("question", entry[1]).put("answer", entry[2]);
    }
    return body;
  }

  /**
   * Reads the answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the answer is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }
}
