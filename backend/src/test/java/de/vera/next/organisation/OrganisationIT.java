package de.vera.next.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.AccountRole;
import de.vera.next.identity.ContextWordSource;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.identity.InvitationPrerequisite;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Creation, display and change of the organisation and the lock of invitation codes (006 US1 to
 * US3; FR-001 to FR-016; plan T-O1, T-O4, T-O6 to T-O9).
 */
@ExtendWith(OutputCaptureExtension.class)
class OrganisationIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String ADMIN = "/api/admin/organisation";

  @Autowired private InvitationPrerequisite prerequisite;

  @Autowired private ContextWordSource contextWords;

  private Administrator admin;

  /** Every test starts with a logged in administrator and an instance without organisation. */
  @BeforeEach
  void administratorWithoutOrganisation() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    MongoTestSupport.removeOrganisation();
  }

  /** US1: ohne Organisation kein Einladungscode, Ersteinrichtung nicht betroffen. */
  @Test
  @DisplayName("US1: ohne Organisation kein Einladungscode, Ersteinrichtung nicht betroffen")
  void invitationsNeedTheOrganisation() throws Exception {
    admin.reauthenticate();

    MvcResult refused = invite();

    assertThat(refused.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(refused).path("code").asString()).isEqualTo("ORGANISATION_MISSING");
    assertThat(mongo.getCollection("invitations").countDocuments()).isZero();
    assertThat(mongo.getCollection("usage_limits").countDocuments()).isZero();
    assertThat(
            mongo
                .getCollection("security_events")
                .countDocuments(
                    new Document("type", "ACCESS_DENIED")
                        .append("details.reason", "ORGANISATION_MISSING")))
        .isEqualTo(1);

    assertThat(create(valid()).getResponse().getStatus()).isEqualTo(201);
    assertThat(invite().getResponse().getStatus()).isEqualTo(201);
  }

  /** US1: Anlage schreibt Dokument, Verlauf und Ereignis; zweite Anlage 409. */
  @Test
  @DisplayName("US1: Anlage schreibt Dokument, Verlauf und Ereignis; zweite Anlage 409")
  void createsOnce() throws Exception {
    admin.reauthenticate();

    MvcResult created = create(valid());

    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    JsonNode body = json(created);
    assertThat(body.path("name").asString()).isEqualTo("Versicherungsverein für Brandfälle");
    assertThat(body.path("version").asLong()).isZero();
    assertThat(body.path("lastChangedBy").asString()).isEqualTo(admin.username());
    Document entry = mongo.getCollection("organisation_history").find().first();
    assertThat(entry).isNotNull();
    assertThat(entry.getString("action")).isEqualTo("CREATED");
    assertThat(entry.getList("changes", Document.class)).hasSize(4);
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CREATED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("ALL");
    assertThat(event.getList("subjectIds", String.class)).containsExactly(entry.getString("_id"));

    MvcResult again = create(valid().put("name", "Zweiter Verein"));

    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("ORGANISATION_EXISTS");
    assertThat(mongo.getCollection("organisation").countDocuments()).isEqualTo(1);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(1);
  }

  /** US1/US3: ohne erneute Anmeldung 403, nichts gespeichert, Abweisung protokolliert. */
  @Test
  @DisplayName("US1/US3: ohne erneute Anmeldung 403, nichts gespeichert, Abweisung protokolliert")
  void needsRenewedLogin() throws Exception {
    MvcResult refused = create(valid());

    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(mongo.getCollection("organisation").countDocuments()).isZero();
    assertThat(
            mongo
                .getCollection("security_events")
                .countDocuments(
                    new Document("type", "ACCESS_DENIED")
                        .append("details.reason", "REAUTHENTICATION_REQUIRED")))
        .isEqualTo(1);

    withTestOrganisation();
    MvcResult change = change(valid().put("version", 0));

    assertThat(change.getResponse().getStatus()).isEqualTo(403);
    assertThat(adminView().path("name").asString()).isEqualTo("Testverein für Brandfälle");
  }

  /** US1: ungültige Eingaben 422, unbekannte Felder 400, nichts gespeichert. */
  @Test
  @DisplayName("US1: ungültige Eingaben 422, unbekannte Felder 400, nichts gespeichert")
  void validation() throws Exception {
    admin.reauthenticate();
    List<ObjectNode> invalid = new ArrayList<>();
    invalid.add(valid().put("name", "<script>alert(1)</script>"));
    invalid.add(valid().put("shortName", "K"));
    invalid.add(valid().put("name", "Verein" + (char) 0x202E));
    invalid.add(valid().put("version", 0));
    ObjectNode withoutContact = valid();
    withoutContact.remove("accessContact");
    invalid.add(withoutContact);

    for (ObjectNode body : invalid) {
      MvcResult result = create(body);
      assertThat(result.getResponse().getStatus()).as(body.toString()).isEqualTo(422);
      assertThat(result.getResponse().getContentAsString()).doesNotContain("script");
    }
    assertThat(create(valid().put("logo", "x")).getResponse().getStatus()).isEqualTo(400);
    ObjectNode nestedUnknown = valid();
    ((ObjectNode) nestedUnknown.get("accessContact")).put("fax", "0911 1234");
    assertThat(create(nestedUnknown).getResponse().getStatus()).isEqualTo(400);
    assertThat(mongo.getCollection("organisation").countDocuments()).isZero();
  }

  /** US2: öffentliche Angaben ohne Anmeldung, nur Name, Kurzname und Kontakt. */
  @Test
  @DisplayName("US2: öffentliche Angaben ohne Anmeldung, nur Name, Kurzname und Kontakt")
  void publicDetails() throws Exception {
    MvcResult none = mvc.perform(get("/api/organisation")).andReturn();
    assertThat(none.getResponse().getStatus()).isEqualTo(204);

    admin.reauthenticate();
    create(valid().put("shortName", "Brand & \"Sturm\""));
    MvcResult result = mvc.perform(get("/api/organisation")).andReturn();

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-cache");
    JsonNode body = json(result);
    assertThat(body.propertyNames())
        .containsExactlyInAnyOrder("name", "shortName", "accessContact");
    assertThat(body.path("shortName").asString()).isEqualTo("Brand & \"Sturm\"");
    assertThat(body.path("accessContact").path("email").asString()).isEqualTo("zugang@example.org");
    assertThat(result.getResponse().getContentAsString()).doesNotContain(admin.username());
  }

  /**
   * US3: Änderung mit Verlauf; Ereignis nur mit Feldgruppen, ohne Werte.
   *
   * @param output the log output
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("US3: Änderung mit Verlauf; Ereignis nur mit Feldgruppen, ohne Werte")
  void changesWithHistory(CapturedOutput output) throws Exception {
    withTestOrganisation();
    admin.reauthenticate();
    ObjectNode body = valid().put("version", 0).put("shortName", "Geheimkurzname");
    ((ObjectNode) body.get("accessContact")).remove("email");
    ((ObjectNode) body.get("accessContact")).put("phone", "+49 911 123456");

    MvcResult changed = change(body);

    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("version").asLong()).isEqualTo(1);
    JsonNode visible = json(mvc.perform(get("/api/organisation")).andReturn());
    assertThat(visible.path("shortName").asString()).isEqualTo("Geheimkurzname");
    assertThat(visible.path("accessContact").has("email")).isFalse();
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ORGANISATION_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind"))
        .isEqualTo("NAME_SHORT_NAME_ACCESS_CONTACT");
    assertThat(event.toJson()).doesNotContain("Geheimkurzname").doesNotContain("123456");
    assertThat(output.getAll()).doesNotContain("Geheimkurzname").doesNotContain("911 123456");
    JsonNode history = json(admin.browser().send(get(ADMIN + "/history")));
    assertThat(history).hasSize(1);
    assertThat(history.get(0).path("action").asString()).isEqualTo("CHANGED");
    assertThat(history.get(0).path("userName").asString()).isEqualTo(admin.username());
    List<String> fields = new ArrayList<>();
    for (JsonNode change : history.get(0).path("changes")) {
      fields.add(change.path("field").asString());
    }
    assertThat(fields)
        .containsExactly("NAME", "SHORT_NAME", "ACCESS_CONTACT_EMAIL", "ACCESS_CONTACT_PHONE");
    assertThat(history.get(0).path("changes").get(1).path("before").asString())
        .isEqualTo("Testverein");
    assertThat(history.get(0).path("changes").get(1).path("after").asString())
        .isEqualTo("Geheimkurzname");
    Document entry = mongo.getCollection("organisation_history").find().first();
    assertThat(entry.getDate("expiresAt").toInstant())
        .isEqualTo(entry.getDate("occurredAt").toInstant().plus(java.time.Duration.ofDays(731)));
  }

  /** US3: Änderung ohne Unterschied schreibt weder Verlauf noch Ereignis. */
  @Test
  @DisplayName("US3: Änderung ohne Unterschied schreibt weder Verlauf noch Ereignis")
  void unchangedChange() throws Exception {
    withTestOrganisation();
    admin.reauthenticate();
    ObjectNode same =
        JSON.createObjectNode()
            .put("name", "Testverein für Brandfälle")
            .put("shortName", "Testverein")
            .put("version", 0);
    same.putObject("accessContact")
        .put("label", "Geschäftsstelle")
        .put("email", "zugang@example.org");

    MvcResult result = change(same);

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(result).path("version").asLong()).isZero();
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isZero();
    assertThat(events("ORGANISATION_CHANGED")).isZero();
  }

  /**
   * R-19: after a change every other administrator sees a notice until they confirm the check; the
   * author of the change and the creation need none.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("R-19: Hinweis an die anderen Administratoren bis zur Bestätigung")
  void otherAdministratorsReviewChanges() throws Exception {
    admin.reauthenticate();
    create(valid());
    Administrator other = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    assertThat(json(other.browser().send(get(ADMIN))).path("reviewPending").asBoolean()).isFalse();

    ObjectNode changed = valid().put("version", 0L);
    changed.withObject("accessContact").put("email", "andere@example.org");
    assertThat(change(changed).getResponse().getStatus()).isEqualTo(200);

    assertThat(adminView().path("reviewPending").asBoolean()).isFalse();
    JsonNode seen = json(other.browser().send(get(ADMIN)));
    assertThat(seen.path("reviewPending").asBoolean()).isTrue();

    MvcResult stale = other.browser().sendJson(post(ADMIN + "/review"), "{\"version\":0}");
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    MvcResult confirmed = other.browser().sendJson(post(ADMIN + "/review"), "{\"version\":1}");
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(204);
    assertThat(json(other.browser().send(get(ADMIN))).path("reviewPending").asBoolean()).isFalse();
  }

  /** US3: veraltete Version 409 STALE_VERSION; gleichzeitige Änderungen verlieren nichts. */
  @Test
  @DisplayName(
      "US3: veraltete Version 409 STALE_VERSION; gleichzeitige Änderungen verlieren nichts")
  void staleVersion() throws Exception {
    withTestOrganisation();
    admin.reauthenticate();
    assertThat(change(valid().put("version", 0)).getResponse().getStatus()).isEqualTo(200);

    MvcResult stale = change(valid().put("version", 0).put("shortName", "Anders"));

    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(stale).path("code").asString()).isEqualTo("STALE_VERSION");
    assertThat(adminView().path("shortName").asString()).isEqualTo("Brandversicherung");

    List<Callable<Integer>> parallel = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      String shortName = "Parallel " + i;
      parallel.add(() ->
          change(valid().put("version", 1).put("shortName", shortName)).getResponse().getStatus());
    }
    List<Integer> statuses = new ArrayList<>();
    try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
      for (Future<Integer> status : pool.invokeAll(parallel)) {
        statuses.add(status.get());
      }
    }
    assertThat(statuses).containsOnlyOnce(200).containsOnly(200, 409);
    assertThat(adminView().path("version").asLong()).isEqualTo(2);
    assertThat(mongo.getCollection("organisation_history").countDocuments()).isEqualTo(2);
  }

  /** US3: Änderung ohne Organisation 404. */
  @Test
  @DisplayName("US3: Änderung ohne Organisation 404")
  void changeWithoutOrganisation() throws Exception {
    admin.reauthenticate();

    assertThat(change(valid().put("version", 0)).getResponse().getStatus()).isEqualTo(404);
  }

  /** FR-002: Vertrauensperson und Rolle Export dürfen weder lesen noch ändern. */
  @Test
  @DisplayName("FR-002: Vertrauensperson und Rolle Export dürfen weder lesen noch ändern")
  void onlyAdministrators() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, AccountRole.EXPORT);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    assertThat(browser.send(get(ADMIN)).getResponse().getStatus()).isEqualTo(403);
    assertThat(browser.send(get(ADMIN + "/history")).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            browser
                .sendJson(post(ADMIN), JSON.writeValueAsString(valid()))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(mongo.getCollection("organisation").countDocuments()).isZero();
    assertThat(mvc.perform(get(ADMIN)).andReturn().getResponse().getStatus()).isEqualTo(401);
  }

  /** US4: Kurzname der Organisation im Passwort abgewiesen. */
  @Test
  @DisplayName("US4: Kurzname der Organisation im Passwort abgewiesen")
  void organisationWordsInPasswords() throws Exception {
    admin.reauthenticate();
    create(valid().put("shortName", "Musterverein"));

    MvcResult refused =
        admin
            .browser()
            .sendJson(
                put("/api/account/password"),
                JSON.writeValueAsString(
                    JSON.createObjectNode()
                        .put("currentPassword", IdentityTestSupport.OWN_PASSWORD)
                        .put("newPassword", "MusterVerein2026!xyz-lang")));

    assertThat(refused.getResponse().getContentAsString()).contains("CONTAINS_CONTEXT_WORD");
  }

  /** Ports von identity werden in der Anwendung von organisation umgesetzt (T-O11). */
  @Test
  @DisplayName("Ports von identity werden in der Anwendung von organisation umgesetzt (T-O11)")
  void portsComeFromOrganisation() {
    assertThat(prerequisite.getClass().getPackageName())
        .isEqualTo("de.vera.next.organisation.internal");
    assertThat(contextWords.getClass().getPackageName())
        .isEqualTo("de.vera.next.organisation.internal");
  }

  /**
   * Starts again with the test organisation of {@link MongoTestSupport#testOrganisation()}.
   *
   * @throws Exception if a request fails
   */
  private void withTestOrganisation() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Creates the organisation as administrator.
   *
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult create(ObjectNode body) throws Exception {
    return admin.browser().sendJson(post(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * Changes the organisation as administrator.
   *
   * @param body the body with version
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(ADMIN), JSON.writeValueAsString(body));
  }

  /**
   * Creates an invitation code as administrator.
   *
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult invite() throws Exception {
    return admin.browser().sendJson(post("/api/admin/invitations"), "{\"note\":\"Bezirk Nord\"}");
  }

  /**
   * Reads the view of administrators.
   *
   * @return the answer
   * @throws Exception if the request fails
   */
  private JsonNode adminView() throws Exception {
    return json(admin.browser().send(get(ADMIN)));
  }

  /**
   * A valid creation body.
   *
   * @return the body
   */
  private static ObjectNode valid() {
    ObjectNode body =
        JSON.createObjectNode()
            .put("name", "Versicherungsverein für Brandfälle")
            .put("shortName", "Brandversicherung");
    body.putObject("accessContact")
        .put("label", "Geschäftsstelle")
        .put("email", "zugang@example.org");
    return body;
  }

  /**
   * Reads the answer as JSON.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the answer is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
