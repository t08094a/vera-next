package de.vera.next.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** Proposing positions as templates and deciding on them (048 US1, US2). */
class PositionProposalsIT extends ProposalIntegrationTest {

  private static final String STORED = "position_template_proposals";
  private static final String PLOUGH = "Pflug_AAAAAAAAAAAAAAAA";
  private static final String WITHDRAWN = "Egge_BBBBBBBBBBBBBBBBB";

  /** Only the ticked position is proposed, without amount and remarks (FR-001, FR-002). */
  @Test
  @DisplayName("nur die angehakte Position wird vorgeschlagen, ohne Betrag und Bemerkungen")
  void proposesOnlyWhenAsked() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    added(person, mandate, position("Einmalig"));
    added(
        person,
        mandate,
        position("Gülletechnik")
            .put("internalNote", "Geheime Notiz")
            .put("description", "Beschreibung")
            .put("proposeTemplate", true));

    JsonNode own = json(get(person, OWN)).path("proposals");

    assertThat(own).hasSize(1);
    assertThat(own.path(0).propertyNames())
        .containsExactlyInAnyOrder("id", "insuredSum", "title", "kind", "status", "proposedAt");
    assertThat(own.path(0).path("title").asString()).isEqualTo("Gülletechnik");
    assertThat(own.path(0).path("status").asString()).isEqualTo("OPEN");
    Document stored = mongo.getCollection(STORED).find().first();
    assertThat(stored)
        .containsOnlyKeys(
            "_id",
            "insuredSum",
            "title",
            "kind",
            "proposedBy",
            "proposedAt",
            "mandateId",
            "positionId",
            "openPositionId",
            "status",
            "expiresAt");
    assertThat(stored.getDate("expiresAt").toInstant())
        .isEqualTo(stored.getDate("proposedAt").toInstant().plus(Duration.ofDays(731)));
  }

  /** An existing position can be proposed without another change; only once at a time (FR-003). */
  @Test
  @DisplayName("vorhandene Position ohne weitere Änderung vorschlagen; zweiter offener abgewiesen")
  void proposesExistingPosition() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id = added(person, mandate, position("Gülletechnik"));
    long version = versionOf(person, mandate);
    ObjectNode proposed = position("Gülletechnik").put("proposeTemplate", true);

    json(change(person, mandate, id, proposed));

    assertThat(versionOf(person, mandate)).isEqualTo(version);
    assertThat(state(person, mandate, id).path("proposed").asBoolean()).isTrue();
    refused(change(person, mandate, id, proposed), 409, "ALREADY_PROPOSED");
    assertThat(json(get(person, OWN)).path("proposals")).hasSize(1);
  }

  /** A refused proposal keeps the position from being stored too (FR-001). */
  @Test
  @DisplayName("abgewiesener Vorschlag: auch die Änderung der Position ist nicht gespeichert")
  void togetherOrNotAtAll() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id = added(person, mandate, position("Gülletechnik").put("proposeTemplate", true));
    long version = versionOf(person, mandate);

    refused(
        change(person, mandate, id, position("Anderer Titel").put("proposeTemplate", true)),
        409,
        "ALREADY_PROPOSED");

    assertThat(versionOf(person, mandate)).isEqualTo(version);
    assertThat(body(get(person, "/api/mandates/" + mandate))).doesNotContain("Anderer Titel");
  }

  /** Positions with a template, their own or assigned, cannot be proposed (FR-003). */
  @Test
  @DisplayName("mit Vorlage oder Zuordnung kein Vorschlag")
  void refusesPositionsWithTemplate() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    ObjectNode made = position("Pflug").put("templateId", PLOUGH);
    String own = added(person, mandate, made);
    String assigned = added(person, mandate, position("Alter Pflug"));
    assign(mandate, assigned, PLOUGH);

    refused(
        add(person, mandate, made.deepCopy().put("proposeTemplate", true)),
        422,
        "proposeTemplate",
        "NOT_ALLOWED");
    refused(
        change(person, mandate, own, position("Pflug").put("proposeTemplate", true)),
        422,
        "proposeTemplate",
        "NOT_ALLOWED");
    refused(
        change(person, mandate, assigned, position("Alter Pflug").put("proposeTemplate", true)),
        409,
        "ALREADY_ASSIGNED");
    assertThat(state(person, mandate, assigned).path("templateId").asString()).isEqualTo(PLOUGH);
    assertThat(count(STORED, new Document())).isZero();
  }

  /** At most 50 proposals a day; the position beyond is not stored either (FR-003). */
  @Test
  @DisplayName("höchstens 50 Vorschläge je Tag")
  void limitsProposals() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    for (int i = 0; i < 50; i++) {
      added(person, mandate, position("Gerät " + i).put("proposeTemplate", true));
    }
    long version = versionOf(person, mandate);

    refused(
        add(person, mandate, position("Gerät 50").put("proposeTemplate", true)),
        429,
        "USAGE_LIMIT_EXCEEDED");

    assertThat(versionOf(person, mandate)).isEqualTo(version);
  }

  /** An open proposal can be withdrawn; others and unknown ones behave alike (FR-004). */
  @Test
  @DisplayName("zurückziehen löscht den Vorschlag; fremde und unbekannte gleich 404")
  void withdraws() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson other = loggedIn();
    String open = propose(person, "Gülletechnik");
    String decided = propose(person, "Heuraupe");
    json(send(manager(), PROPOSALS + "/" + decided + "/rejection", reason("Zu selten")));

    for (String id : List.of(open, "unbekannt", "AAAAAAAAAAAAAAAAAAAAAA")) {
      refused(withdraw(other, id), 404);
    }
    assertThat(json(get(other, OWN)).path("proposals")).isEmpty();
    refused(withdraw(person, decided), 409, "PROPOSAL_DECIDED");
    assertThat(withdraw(person, open).getResponse().getStatus()).isEqualTo(204);
    assertThat(count(STORED, new Document("_id", open))).isZero();
    refused(withdraw(person, open), 404);
  }

  /** Only Geschäftsführer and administrators read and decide (FR-005, T-S1). */
  @Test
  @DisplayName("Geschäftsführer und Administrator entscheiden, Schreibkraft und andere nicht")
  void onlyDeciders() throws Exception {
    TrustedPerson person = loggedIn();
    String id = propose(person, "Gülletechnik");

    for (TrustedPerson refused : List.of(withRoles("OFFICE_CLERK"), person)) {
      refused(get(refused, PROPOSALS + "?status=OPEN"), 403);
      refused(get(refused, PROPOSALS + "/count"), 403);
      refused(get(refused, PROPOSALS + "/templates"), 403);
      refused(send(refused, PROPOSALS + "/" + id + "/rejection", reason("Nein")), 403);
    }
    for (TrustedPerson decider : List.of(manager(), withRoles("ADMINISTRATOR"))) {
      JsonNode page = json(get(decider, PROPOSALS + "?status=OPEN"));
      assertThat(page.path("totalItems").asInt()).isEqualTo(1);
      assertThat(page.path("items").path(0).path("proposedBy").asString())
          .isEqualTo("Test " + person.username());
      assertThat(page.path("items").path(0).propertyNames())
          .doesNotContain("mandateId", "positionId", "decidedBy");
      assertThat(json(get(decider, PROPOSALS + "/count")).path("open").asInt()).isEqualTo(1);
      refused(get(decider, OWN), 403);
    }
  }

  /** Acceptance creates the template for everybody and assigns the position (FR-006, FR-009). */
  @Test
  @DisplayName(
      "annehmen mit geändertem Titel: Vorlage für alle, Position zugeordnet, Mandat gleich")
  void accepts() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String positionId =
        added(person, mandate, position("gülletechnik").put("proposeTemplate", true));
    String id = json(get(person, OWN)).path("proposals").path(0).path("id").asString();
    String before = body(get(person, "/api/mandates/" + mandate));
    TrustedPerson manager = manager();

    JsonNode decided =
        json(send(manager, PROPOSALS + "/" + id + "/acceptance", template("Gülletechnik")));

    assertThat(decided.path("status").asString()).isEqualTo("ACCEPTED");
    assertThat(decided.path("templateTitle").asString()).isEqualTo("Gülletechnik");
    assertThat(decided.path("decidedBy").asString()).isEqualTo(manager.username());
    JsonNode offered = json(get(loggedIn(), "/api/position-templates")).path("templates");
    assertThat(offered).hasSize(1);
    assertThat(offered.path(0).path("title").asString()).isEqualTo("Gülletechnik");
    JsonNode state = state(person, mandate, positionId);
    assertThat(state.path("templateId")).isEqualTo(offered.path(0).path("id"));
    assertThat(state.path("proposed").asBoolean()).isFalse();
    assertThat(JSON.readTree(body(get(person, "/api/mandates/" + mandate))).path("version"))
        .isEqualTo(JSON.readTree(before).path("version"));
    assertThat(history().getFirst())
        .containsEntry("action", "PROPOSAL_ACCEPTED")
        .containsEntry("title", "Gülletechnik")
        .containsEntry("userName", manager.username());
    assertThat(recordedActions()).containsExactly("PROPOSAL_ACCEPTED");
  }

  /** The rules for templates apply; a refused acceptance leaves the proposal open (FR-006). */
  @Test
  @DisplayName("gleiche Vorlage oder voller Katalog: abgewiesen, Vorschlag bleibt offen")
  void acceptanceFollowsTheRules() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    String id = propose(loggedIn(), "Pflug");
    TrustedPerson manager = manager();
    String path = PROPOSALS + "/" + id + "/acceptance";

    refused(send(manager, path, template("PFLUG")), 422, "title", "DUPLICATE");
    refused(send(manager, path, template("")), 422, "title");
    mongo
        .getCollection("position_templates")
        .insertMany(
            java.util.stream.IntStream.range(0, 1999)
                .mapToObj(i -> new Document("_id", "voll-" + i).append("activeKey", "k" + i))
                .toList());
    refused(send(manager, path, template("Neu")), 422, "templates", "TOO_MANY");

    assertThat(count(STORED, new Document("status", "OPEN"))).isEqualTo(1);
    assertThat(history()).isEmpty();
    assertThat(recordedActions()).isEmpty();
  }

  /** Merging assigns the position to a valid template of the same sum (FR-007). */
  @Test
  @DisplayName("zusammenführen: nur mit gültiger Vorlage derselben Summe")
  void merges() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    storeTemplate(WITHDRAWN, "Egge", false);
    mongo.insert(
        new Document("_id", "Kuh_CCCCCCCCCCCCCCCCCC")
            .append("insuredSum", "livestock")
            .append("title", "Kuh")
            .append("kind", "GENERAL")
            .append("active", true)
            .append("version", 1L)
            .append("updatedAt", java.util.Date.from(clock.instant())),
        "position_templates");
    TrustedPerson person = loggedIn();
    String id = propose(person, "Pflug alt");
    TrustedPerson manager = manager();
    String path = PROPOSALS + "/" + id + "/merge";

    assertThat(json(get(manager, PROPOSALS + "/templates")).path("templates")).hasSize(2);
    refused(send(manager, path, merge(WITHDRAWN)), 422, "templateId", "UNKNOWN");
    refused(send(manager, path, merge("x")), 422, "templateId", "UNKNOWN");
    refused(send(manager, path, JSON.createObjectNode()), 422, "templateId", "REQUIRED");
    refused(
        send(manager, path, merge("Kuh_CCCCCCCCCCCCCCCCCC")), 422, "templateId", "SUM_MISMATCH");
    JsonNode decided = json(send(manager, path, merge(PLOUGH)));

    assertThat(decided.path("status").asString()).isEqualTo("MERGED");
    assertThat(count("position_assignments", new Document("templateId", PLOUGH))).isEqualTo(1);
    assertThat(history().getFirst())
        .containsEntry("action", "PROPOSAL_MERGED")
        .containsEntry("title", "Pflug");
    JsonNode own = json(get(person, OWN)).path("proposals").path(0);
    assertThat(own.path("templateTitle").asString()).isEqualTo("Pflug");
    assertThat(own.has("decidedBy")).isFalse();
  }

  /** A rejection needs a readable reason; neither history nor event names it (FR-008, FR-022). */
  @Test
  @DisplayName("ablehnen nur mit Begründung von 1 bis 500 Zeichen, die nur der Vorschlag nennt")
  void reasonRules() throws Exception {
    TrustedPerson person = loggedIn();
    String id = propose(person, "Geheimtitel");
    TrustedPerson manager = manager();
    String path = PROPOSALS + "/" + id + "/rejection";

    refused(send(manager, path, JSON.createObjectNode()), 422, "reason", "REQUIRED");
    refused(send(manager, path, reason("  ")), 422, "reason", "REQUIRED");
    refused(send(manager, path, reason("x".repeat(501))), 422, "reason", "TOO_LONG");
    refused(send(manager, path, reason("a\u202Eb")), 422, "reason", "INVALID_CHARACTERS");
    refused(send(manager, path, reason("a\u0000b")), 422, "reason", "INVALID_CHARACTERS");
    json(send(manager, path, reason(" Zu selten,\nbitte frei eintragen. ")));

    JsonNode own = json(get(person, OWN)).path("proposals").path(0);
    assertThat(own.path("status").asString()).isEqualTo("REJECTED");
    assertThat(own.path("reason").asString()).isEqualTo("Zu selten,\nbitte frei eintragen.");
    assertThat(history()).hasSize(1);
    assertThat(history().getFirst().toJson()).doesNotContain("Geheimtitel", "Zu selten");
    assertThat(recordedActions()).containsExactly("PROPOSAL_REJECTED");
    assertThat(
            mongo
                .getCollection("security_events")
                .find()
                .map(Document::toJson)
                .into(new java.util.ArrayList<>()))
        .noneMatch(event -> event.contains("Geheimtitel") || event.contains("Zu selten"));
    assertThat(count("position_assignments", new Document())).isZero();
    Document stored = mongo.getCollection(STORED).find().first();
    assertThat(stored.getDate("expiresAt").toInstant())
        .isEqualTo(stored.getDate("decidedAt").toInstant().plus(Duration.ofDays(731)));
  }

  /** Decisions are final; unknown and malformed IDs behave alike (FR-010, FR-024). */
  @Test
  @DisplayName("eine Entscheidung ist endgültig; unbekannt und falsch geformt gleich 404")
  void decisionsAreFinal() throws Exception {
    storeTemplate(PLOUGH, "Pflug", true);
    String id = propose(loggedIn(), "Gülletechnik");
    TrustedPerson manager = manager();
    json(send(manager, PROPOSALS + "/" + id + "/rejection", reason("Nein")));

    refused(
        send(manager, PROPOSALS + "/" + id + "/rejection", reason("Doch nicht")),
        409,
        "PROPOSAL_DECIDED");
    refused(send(manager, PROPOSALS + "/" + id + "/merge", merge(PLOUGH)), 409, "PROPOSAL_DECIDED");
    refused(
        send(manager, PROPOSALS + "/" + id + "/acceptance", template("Neu")),
        409,
        "PROPOSAL_DECIDED");
    for (String unknown : List.of("AAAAAAAAAAAAAAAAAAAAAA", "kurz")) {
      refused(send(manager, PROPOSALS + "/" + unknown + "/rejection", reason("Nein")), 404);
    }
    assertThat(count("position_template_proposals", new Document("status", "REJECTED")))
        .isEqualTo(1);
    assertThat(count("position_templates", new Document())).isEqualTo(1);
  }

  /** Of two decisions at the same time exactly one counts, without a leftover template (FR-010). */
  @Test
  @DisplayName("gleichzeitige Entscheidungen: genau eine gilt, keine übrige Vorlage")
  void simultaneousDecisions() throws Exception {
    String id = propose(loggedIn(), "Gülletechnik");
    LoginBrowser first = manager().browser();
    LoginBrowser second = withRoles("ADMINISTRATOR").browser();

    try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
      Future<MvcResult> accepted =
          pool.submit(() ->
              first.sendJson(
                  MockMvcRequestBuilders.post(PROPOSALS + "/" + id + "/acceptance"),
                  template("Gülletechnik").toString()));
      Future<MvcResult> rejected =
          pool.submit(() ->
              second.sendJson(
                  MockMvcRequestBuilders.post(PROPOSALS + "/" + id + "/rejection"),
                  reason("Nein").toString()));

      assertThat(
              List.of(
                  accepted.get().getResponse().getStatus(),
                  rejected.get().getResponse().getStatus()))
          .containsExactlyInAnyOrder(200, 409);
      long templates = count("position_templates", new Document());
      assertThat(templates).isEqualTo(accepted.get().getResponse().getStatus() == 200 ? 1 : 0);
    }
    assertThat(history()).hasSize(1);
  }

  /** A write conflict with another transaction is repeated, not answered with 500. */
  @Test
  @DisplayName("Schreibkonflikt mit einer anderen Transaktion wird wiederholt")
  void repeatsAfterConflict() throws Exception {
    String id = propose(loggedIn(), "Gülletechnik");
    LoginBrowser browser = manager().browser();

    MvcResult result =
        SlowConcurrentWriter.during(
            STORED,
            new Document("_id", id),
            () ->
                browser.sendJson(
                    MockMvcRequestBuilders.post(PROPOSALS + "/" + id + "/rejection"),
                    reason("Nein").toString()));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /** A proposal outlives its position; then nothing is assigned (FR-009). */
  @Test
  @DisplayName("Position inzwischen gelöscht: annehmen geht, ohne Zuordnung")
  void positionGone() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String position = added(person, mandate, position("Gülletechnik").put("proposeTemplate", true));
    String id = json(get(person, OWN)).path("proposals").path(0).path("id").asString();
    removePosition(person, mandate, position, versionOf(person, mandate));

    json(send(manager(), PROPOSALS + "/" + id + "/acceptance", template("Gülletechnik")));

    assertThat(count("position_templates", new Document())).isEqualTo(1);
    assertThat(count("position_assignments", new Document())).isZero();
  }

  /**
   * A template belongs to one sum, so a position of another one is never assigned to it (FR-009).
   */
  @Test
  @DisplayName("Summe bei der Annahme oder seither an der Position geändert: keine Zuordnung")
  void otherSum() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson manager = manager();
    String changed = propose(person, "Futtertisch");

    json(
        send(
            manager,
            PROPOSALS + "/" + changed + "/acceptance",
            template("Futtertisch").put("insuredSum", "livestock")));

    assertThat(count("position_assignments", new Document())).isZero();

    String mandate = createMandate(person);
    String position = added(person, mandate, position("Heuraupe").put("proposeTemplate", true));
    String moved = json(get(person, OWN)).path("proposals").path(0).path("id").asString();
    json(change(person, mandate, position, position("Heuraupe").put("insuredSum", "livestock")));
    storeTemplate(PLOUGH, "Pflug", true);

    json(send(manager, PROPOSALS + "/" + moved + "/merge", merge(PLOUGH)));

    assertThat(count("position_assignments", new Document())).isZero();
  }

  /** The trusted person is told of decisions until she has seen them (FR-011). */
  @Test
  @DisplayName("Hinweis auf Entscheidungen, bis die Vertrauensperson sie gesehen hat")
  void tellsOfDecisions() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson other = loggedIn();
    String id = propose(person, "Gülletechnik");
    propose(other, "Heuraupe");
    assertThat(unseen(person)).isZero();

    json(send(manager(), PROPOSALS + "/" + id + "/rejection", reason("Nein")));

    assertThat(unseen(person)).isEqualTo(1);
    assertThat(unseen(other)).isZero();
    MvcResult seen = person.browser().send(MockMvcRequestBuilders.post(OWN + "/seen"));
    assertThat(seen.getResponse().getStatus()).isEqualTo(204);
    assertThat(unseen(person)).isZero();
  }

  /** Open ones oldest first, decided ones newest first; the page stays in range (FR-005). */
  @Test
  @DisplayName("Reihenfolge und Seiten der Vorschläge")
  void pages() throws Exception {
    TrustedPerson person = loggedIn();
    String first = propose(person, "Erster");
    String second = propose(person, "Zweiter");
    TrustedPerson manager = manager();

    JsonNode open = json(get(manager, PROPOSALS + "?status=OPEN&page=7"));
    assertThat(open.path("page").asInt()).isZero();
    assertThat(open.path("pageSize").asInt()).isEqualTo(50);
    assertThat(open.path("items").path(0).path("title").asString()).isEqualTo("Erster");
    json(send(manager, PROPOSALS + "/" + first + "/rejection", reason("Nein")));
    json(send(manager, PROPOSALS + "/" + second + "/rejection", reason("Nein")));

    JsonNode decided = json(get(manager, PROPOSALS + "?status=DECIDED")).path("items");
    assertThat(decided.path(0).path("title").asString()).isEqualTo("Zweiter");
    assertThat(decided.path(1).path("title").asString()).isEqualTo("Erster");
    refused(get(manager, PROPOSALS + "?status=OPEN&page=-1"), 422, "page", "OUT_OF_RANGE");
    refused(get(manager, PROPOSALS + "?status=ALLE"), 400);
  }

  /** The state of a position belongs to its owner (FR-003, FR-019). */
  @Test
  @DisplayName("Stand einer Position nur für ihre Vertrauensperson")
  void stateIsPrivate() throws Exception {
    TrustedPerson person = loggedIn();
    String mandate = createMandate(person);
    String id = added(person, mandate, position("Frei"));
    String path = "/api/mandates/" + mandate + "/positions/";

    assertThat(body(get(person, path + id + "/template"))).isEqualTo("{\"proposed\":false}");
    refused(get(person, path + "AAAAAAAAAAAAAAAAAAAAAA/template"), 404);
    refused(get(loggedIn(), path + id + "/template"), 404);
  }

  /**
   * Withdraws a proposal.
   *
   * @param person the trusted person
   * @param id the proposal
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  private static MvcResult withdraw(TrustedPerson person, String id) throws Exception {
    return person.browser().send(MockMvcRequestBuilders.delete(OWN + "/" + id));
  }

  /**
   * The number of decisions not seen yet.
   *
   * @param person the trusted person
   * @return the number
   * @throws Exception if the request fails or is refused
   */
  private int unseen(TrustedPerson person) throws Exception {
    return json(get(person, OWN + "/unseen-count")).path("unseen").asInt();
  }

  /**
   * What the catalog knows of a position.
   *
   * @param person the owner
   * @param mandate the mandate
   * @param position the position
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  private JsonNode state(TrustedPerson person, String mandate, String position) throws Exception {
    return json(get(person, "/api/mandates/" + mandate + "/positions/" + position + "/template"));
  }

  /**
   * Stores an assignment directly.
   *
   * @param mandate the mandate
   * @param position the position
   * @param template the template
   */
  private void assign(String mandate, String position, String template) {
    mongo.insert(
        new Document("_id", position)
            .append("mandateId", mandate)
            .append("templateId", template)
            .append("assignedAt", java.util.Date.from(clock.instant())),
        "position_assignments");
  }

  /**
   * A template of the dead stock.
   *
   * @param title the title
   * @return the body
   */
  private static ObjectNode template(String title) {
    return JSON.createObjectNode()
        .put("insuredSum", "deadStock")
        .put("title", title)
        .put("kind", "GENERAL");
  }

  /**
   * The body of a merge.
   *
   * @param templateId the template
   * @return the body
   */
  private static ObjectNode merge(String templateId) {
    return JSON.createObjectNode().put("templateId", templateId);
  }

  /**
   * The body of a rejection.
   *
   * @param reason the reason
   * @return the body
   */
  private static ObjectNode reason(String reason) {
    return JSON.createObjectNode().put("reason", reason);
  }
}
