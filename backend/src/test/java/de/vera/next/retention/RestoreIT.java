package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mongodb.client.MongoClient;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * The web application after a restore (tasks.md T060; spec 004 FR-016, US5 scenarios 1 and 2,
 * SC-006; research R12; plan T-L8): the mandates are blocked until the run has caught up, login and
 * administration stay reachable, and an administrator confirms the holds. The run itself is checked
 * by {@code RestoreRunIT}.
 */
class RestoreIT extends RetentionWebTest {

  /** Longest time the web application may keep the state of the restore. */
  private static final Duration CACHE = Duration.ofSeconds(10);

  private static final String CONFIRMATION = "/api/admin/retention/restore/confirmation";

  private @Nullable LoginBrowser person;

  /**
   * Leaves no restore behind for other tests: removes it and lets the web application read the
   * state again.
   *
   * @throws Exception if a request fails
   */
  @AfterEach
  void noRestoreLeft() throws Exception {
    unsetRestore();
    clock.advance(CACHE);
    if (person != null) {
      person.listMandates("{}");
    }
  }

  /**
   * While the restore lasts, the mandates answer 503 to trusted persons and nothing about the state
   * to anonymous users; login and administration work. The confirmation needs a renewed login,
   * works once, and alone does not open the mandates; they are available again when the run has
   * removed the state.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Mandate gesperrt bis zum Abschluss, Bestätigung mit erneuter Anmeldung")
  void mandatesBlockedUntilCompleted() throws Exception {
    LoginBrowser trusted = trustedPerson();
    assertThat(trusted.listMandates()).isEqualTo(200);

    restored();
    clock.advance(CACHE);

    assertThat(trustedPerson().listMandates()).as("Anmeldung erreichbar").isEqualTo(503);
    MvcResult blocked = trusted.listMandates("{}");
    assertThat(blocked.getResponse().getStatus()).isEqualTo(503);
    assertThat(blocked.getResponse().getContentType()).startsWith("application/problem+json");
    assertThat(json(blocked).path("code").asString()).isEqualTo("RESTORE_IN_PROGRESS");
    // 026 FR-013: the search is blocked like every other function of the mandates.
    MvcResult search =
        trusted.sendJson(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/api/mandates/position-search"),
            "{\"query\":\"pflug\"}");
    assertThat(search.getResponse().getStatus()).isEqualTo(503);
    assertThat(json(search).path("code").asString()).isEqualTo("RESTORE_IN_PROGRESS");
    assertThat(status(trusted, "/api/mandates/0b3c3e1e-0000-4000-8000-000000000001"))
        .isEqualTo(503);
    assertThat(new LoginBrowser(mvc).listMandates()).isEqualTo(401);
    for (String variant :
        java.util.List.of(
            "/api/%6Dandates", "/api/mandates/", "/api/mandates;x=1", "/api/./mandates")) {
      assertThat(trusted.send(get(java.net.URI.create(variant))).getResponse().getStatus())
          .as(variant)
          .isNotEqualTo(200);
    }

    JsonNode overview = overview();
    assertThat(overview.path("restore").path("startedAt").asString()).isNotEmpty();
    assertThat(overview.path("restore").has("holdsConfirmedAt")).isFalse();

    MvcResult withoutRenewal = confirm();
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(withoutRenewal).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(rejections("CONFIRM_HOLDS", "REAUTHENTICATION_REQUIRED")).isEqualTo(1);
    assertThat(restore()).doesNotContainKey("holdsConfirmedAt");

    long guardBefore = guard();
    admin.reauthenticate();
    MvcResult confirmed = confirm();
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(confirmed).path("holdsConfirmedBy").asString()).isEqualTo(admin.username());
    assertThat(json(confirmed).path("holdsConfirmedAt").asString()).isNotEmpty();
    assertThat(restore())
        .containsKeys("holdsConfirmedAt", "holdsConfirmedBy")
        .containsEntry("holdsConfirmedByName", admin.username());
    assertThat(events("RETENTION_HOLDS_CONFIRMED")).isEqualTo(1);
    assertThat(guard()).isGreaterThan(guardBefore);
    assertThat(overview().path("restore").path("holdsConfirmedBy").asString())
        .isEqualTo(admin.username());

    MvcResult again = confirm();
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("ALREADY_CONFIRMED");
    assertThat(rejections("CONFIRM_HOLDS", "ALREADY_CONFIRMED")).isEqualTo(1);
    assertThat(events("RETENTION_HOLDS_CONFIRMED")).isEqualTo(1);
    assertThat(trusted.listMandates()).as("erst nach dem Lauf").isEqualTo(503);

    unsetRestore();
    clock.advance(CACHE);
    assertThat(trusted.listMandates()).isEqualTo(200);
  }

  /**
   * While the restore lasts, creating, listing and downloading exports answer 503 (005 tasks.md
   * T035, FR-015).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Exporte gesperrt bis zum Abschluss")
  void exportsBlocked() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, de.vera.next.identity.AccountRole.EXPORT);
    LoginBrowser exporter = new LoginBrowser(mvc);
    assertThat(exporter.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(exporter.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    assertThat(status(exporter, "/api/exports")).isEqualTo(200);

    restored();
    clock.advance(CACHE);

    MvcResult create =
        exporter.sendJson(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                "/api/exports"),
            "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\"}}");
    assertThat(create.getResponse().getStatus()).isEqualTo(503);
    assertThat(json(create).path("code").asString()).isEqualTo("RESTORE_IN_PROGRESS");
    assertThat(status(exporter, "/api/exports")).isEqualTo(503);
    assertThat(status(exporter, "/api/exports/0b3c3e1e-0000-4000-8000-000000000001/file"))
        .isEqualTo(503);
    assertThat(count("exports", new org.bson.Document())).isZero();

    unsetRestore();
    clock.advance(CACHE);
    assertThat(status(exporter, "/api/exports")).isEqualTo(200);
  }

  /**
   * While the restore lasts, the collection of the contribution and the totals at the cutoffs
   * answer 503: mandates whose deletion is due must not be collected (027 tasks.md T036, FR-022).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("027: Beitragseinzug und Untergrenzen gesperrt bis zum Abschluss")
  void contributionBlocked() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, de.vera.next.identity.AccountRole.DIRECT_DEBIT);
    LoginBrowser holder = new LoginBrowser(mvc);
    assertThat(holder.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(holder.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    String floors = "/api/mandates/AAAAAAAAAAAAAAAAAAAAAA/versions/open/contribution-floors";
    assertThat(status(holder, "/api/contribution")).isEqualTo(200);
    assertThat(status(trustedPerson(), floors)).isEqualTo(404);

    restored();
    clock.advance(CACHE);

    String choice =
        "{\"referenceDate\":\"2026-11-29\",\"formatVersion\":\"pain.008.001.08\","
            + "\"dueDate\":\"2026-12-01\"}";
    for (MvcResult blocked :
        java.util.List.of(
            holder.send(get("/api/contribution")),
            holder.sendJson(post("/api/contribution/preview"), choice),
            holder.sendJson(post("/api/contribution/file"), choice),
            trustedPerson().send(get(floors)))) {
      assertThat(blocked.getResponse().getStatus()).isEqualTo(503);
      assertThat(json(blocked).path("code").asString()).isEqualTo("RESTORE_IN_PROGRESS");
    }
    assertThat(events("CONTRIBUTION_PREVIEWED")).isZero();

    unsetRestore();
    clock.advance(CACHE);
    assertThat(status(holder, "/api/contribution")).isEqualTo(200);
  }

  /**
   * While the restore lasts, the notices of the office answer 503: they show mandates whose
   * deletion may be due (046, 004 FR-016).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("046: Meldungen der Geschäftsstelle gesperrt bis zum Abschluss")
  void officeBlocked() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, de.vera.next.identity.AccountRole.OFFICE_MANAGER);
    LoginBrowser manager = new LoginBrowser(mvc);
    assertThat(manager.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(manager.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    restored();
    clock.advance(CACHE);

    MvcResult blocked = manager.send(get("/api/office/notices"));
    assertThat(blocked.getResponse().getStatus()).isEqualTo(503);
    assertThat(json(blocked).path("code").asString()).isEqualTo("RESTORE_IN_PROGRESS");

    unsetRestore();
    clock.advance(CACHE);
    assertThat(status(manager, "/api/office/notices")).isNotEqualTo(503);
  }

  /**
   * While the restore lasts, transfers answer 503, also those after an absence: they name mandates
   * whose deletion may be due (049, 004 FR-016).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("049: Übergaben gesperrt bis zum Abschluss")
  void transfersBlocked() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, de.vera.next.identity.AccountRole.OFFICE_MANAGER);
    LoginBrowser manager = new LoginBrowser(mvc);
    assertThat(manager.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(manager.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    restored();
    clock.advance(CACHE);

    for (String path : java.util.List.of("/api/absence-transfers", "/api/mandates/transfers")) {
      assertThat(status(manager, path)).as(path).isEqualTo(503);
    }

    unsetRestore();
    clock.advance(CACHE);
    assertThat(status(manager, "/api/absence-transfers")).isEqualTo(200);
  }

  /**
   * While the restore lasts, the questions to the office answer 503 on both sides: a restore may
   * bring back questions about removed mandates (050 research R10).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("050: Fragen an die Geschäftsstelle gesperrt bis zum Abschluss")
  void questionsBlocked() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    provisioning.grantRole(username, de.vera.next.identity.AccountRole.OFFICE_MANAGER);
    LoginBrowser both = new LoginBrowser(mvc);
    assertThat(both.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(both.loginWithPasskey(passkey, true, false)).isEqualTo(200);

    restored();
    clock.advance(CACHE);

    for (String path : java.util.List.of("/api/questions", "/api/office/questions")) {
      assertThat(status(both, path)).as(path).isEqualTo(503);
    }

    unsetRestore();
    clock.advance(CACHE);
    assertThat(status(both, "/api/questions")).isEqualTo(200);
  }

  /**
   * Without a restore there is nothing to confirm.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Wiederherstellung: 409 NO_RESTORE_IN_PROGRESS")
  void nothingToConfirm() throws Exception {
    admin.reauthenticate();

    MvcResult result = confirm();

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(result).path("code").asString()).isEqualTo("NO_RESTORE_IN_PROGRESS");
    assertThat(rejections("CONFIRM_HOLDS", "NO_RESTORE_IN_PROGRESS")).isEqualTo(1);
    assertThat(events("RETENTION_HOLDS_CONFIRMED")).isZero();
  }

  /**
   * Logs in a new trusted person.
   *
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser trustedPerson() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    person = browser;
    return browser;
  }

  /**
   * Sends a GET request.
   *
   * @param browser the browser
   * @param path the path
   * @return the status
   * @throws Exception if the request fails
   */
  private static int status(LoginBrowser browser, String path) throws Exception {
    return browser.send(get(path)).getResponse().getStatus();
  }

  /**
   * Confirms the holds as the administrator.
   *
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult confirm() throws Exception {
    return admin.browser().send(post(CONFIRMATION));
  }

  /** Stores the state as the command {@code restored} does. */
  private static void restored() {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_state")
          .insertOne(
              new Document("_id", "state")
                  .append(
                      "restore",
                      new Document("startedAt", Date.from(Instant.parse("2026-11-29T08:00:00Z")))));
    }
  }

  /** Removes the state as the run does after catching up. */
  private static void unsetRestore() {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_state")
          .updateOne(
              new Document("_id", "state"), new Document("$unset", new Document("restore", "")));
    }
  }

  /**
   * The stored state of the restore.
   *
   * @return the subdocument
   */
  private static Document restore() {
    Document state = find("retention_state", "state");
    assertThat(state).isNotNull();
    return state.get("restore", Document.class);
  }
}
