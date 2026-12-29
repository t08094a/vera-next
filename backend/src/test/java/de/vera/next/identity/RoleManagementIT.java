package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.internal.RoleChanges;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Roles managed by administrators (002 tasks.md T062; US6; FR-023; data-model.md:
 * invitation_counter._id {@code admins}; contracts/openapi.yaml: AccountRoles; 003 tasks.md T015).
 */
class RoleManagementIT extends RegistrationIntegrationTest {

  private Administrator admin;

  @Autowired private RoleChanges roleChanges;

  /**
   * One logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** The list names user names and roles of active accounts only, no access data. */
  @Test
  @DisplayName("Liste freigeschalteter Konten mit Rollen, ohne Zugangsdaten")
  void listsAccounts() throws Exception {
    Person person = person();
    pendingAccount();

    JsonNode list = json(admin.browser().send(get("/api/admin/accounts")));

    assertThat(list.size()).isEqualTo(2);
    assertThat(list.toString())
        .contains(person.username())
        .contains("TRUSTED_PERSON")
        .doesNotContain("passwordHash");
  }

  /**
   * An administrator gives and takes roles after a renewed login; changes act with the next request
   * (US6-1, US6-2, US6-5).
   */
  @Test
  @DisplayName("Rollen vergeben und entziehen nach erneuter Anmeldung, Wirkung sofort")
  void changesRoles() throws Exception {
    Person person = person();
    long grantedBefore = events("ROLE_GRANTED");
    long revokedBefore = events("ROLE_REVOKED");
    assertThat(
            change(person.id(), "[\"TRUSTED_PERSON\",\"ADMINISTRATOR\"]").getResponse().getStatus())
        .isEqualTo(403);

    admin.reauthenticate();
    assertThat(
            change(person.id(), "[\"TRUSTED_PERSON\",\"ADMINISTRATOR\"]").getResponse().getStatus())
        .isEqualTo(204);

    assertThat(person.browser().send(get("/api/admin/invitations")).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(person.browser().listMandates()).isEqualTo(200);
    assertThat(events("ROLE_GRANTED") - grantedBefore).isEqualTo(1);

    assertThat(change(person.id(), "[\"TRUSTED_PERSON\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(person.browser().send(get("/api/admin/invitations")).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(events("ROLE_REVOKED") - revokedBefore).isEqualTo(1);
  }

  /** The own roles and the last administrator are protected; only active accounts (US6-3/4). */
  @Test
  @DisplayName("eigenes Konto, letzter Administrator und nicht freigeschaltete Konten geschützt")
  void protectsInvariants() throws Exception {
    admin.reauthenticate();
    String adminId = account(admin.username()).get("_id").toString();
    MvcResult own = change(adminId, "[\"TRUSTED_PERSON\"]");
    assertThat(own.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(own).path("code").asString()).isEqualTo("OWN_ACCOUNT");

    Pending pending = pendingAccount();
    MvcResult notActive = change(pending.id(), "[\"ADMINISTRATOR\"]");
    assertThat(notActive.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(notActive).path("code").asString()).isEqualTo("NOT_ACTIVE");
    assertThat(change(pending.id(), "[]").getResponse().getStatus()).isEqualTo(400);

    Person other = person();
    change(other.id(), "[\"ADMINISTRATOR\"]");
    other.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, other.passkey());
    MvcResult firstDemotion =
        other
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + adminId + "/roles"),
                "{\"roles\":[\"TRUSTED_PERSON\"]}");
    assertThat(firstDemotion.getResponse().getStatus()).isEqualTo(204);
    MvcResult last = change(other.id(), "[\"TRUSTED_PERSON\"]");
    assertThat(last.getResponse().getStatus()).isIn(403, 409);
  }

  /**
   * The role „Export“: given and taken with renewed login and events, up to three roles, also as
   * the only role; shown in the overview; it opens {@code /api/exports} at the next request (005
   * tasks.md T019, US5, FR-018 to FR-020).
   */
  @Test
  @DisplayName("005: Rolle Export vergeben und entziehen, auch als einzige oder dritte Rolle")
  void exportRole() throws Exception {
    Person person = person();
    admin.reauthenticate();
    assertThat(person.browser().send(get("/api/exports")).getResponse().getStatus()).isEqualTo(403);

    assertThat(change(person.id(), "[\"TRUSTED_PERSON\",\"EXPORT\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(roleEvents("ROLE_GRANTED", "EXPORT")).isEqualTo(1);
    assertThat(person.browser().send(get("/api/exports")).getResponse().getStatus())
        .isNotIn(401, 403);
    assertThat(json(admin.browser().send(get("/api/admin/accounts"))).toString())
        .contains("EXPORT");

    assertThat(
            change(person.id(), "[\"TRUSTED_PERSON\",\"ADMINISTRATOR\",\"EXPORT\"]")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat(change(person.id(), "[\"EXPORT\"]").getResponse().getStatus()).isEqualTo(204);
    assertThat(person.browser().listMandates()).isEqualTo(403);
    assertThat(person.browser().send(get("/api/exports")).getResponse().getStatus())
        .isNotIn(401, 403);

    assertThat(change(person.id(), "[\"TRUSTED_PERSON\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(roleEvents("ROLE_REVOKED", "EXPORT")).isEqualTo(1);
    assertThat(person.browser().send(get("/api/exports")).getResponse().getStatus()).isEqualTo(403);
  }

  /**
   * At the own account an administrator may only add or remove „Export“; refused attempts are
   * recorded with their reason (005 FR-018).
   */
  @Test
  @DisplayName("005: am eigenen Konto nur Export änderbar; Abweisungen protokolliert")
  void ownAccountOnlyExport() throws Exception {
    String adminId = account(admin.username()).get("_id").toString();
    MvcResult withoutRenewal = change(adminId, "[\"ADMINISTRATOR\",\"EXPORT\"]");
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(rejections("REAUTHENTICATION_REQUIRED")).isEqualTo(1);

    admin.reauthenticate();
    assertThat(change(adminId, "[\"ADMINISTRATOR\",\"EXPORT\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(roleEvents("ROLE_GRANTED", "EXPORT")).isEqualTo(1);
    assertThat(admin.browser().send(get("/api/exports")).getResponse().getStatus())
        .isNotIn(401, 403);

    MvcResult other = change(adminId, "[\"ADMINISTRATOR\",\"EXPORT\",\"TRUSTED_PERSON\"]");
    assertThat(other.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(other).path("code").asString()).isEqualTo("OWN_ACCOUNT");
    MvcResult swap = change(adminId, "[\"EXPORT\"]");
    assertThat(swap.getResponse().getStatus()).isEqualTo(403);
    assertThat(rejections("OWN_ACCOUNT")).isEqualTo(2);

    assertThat(change(adminId, "[\"ADMINISTRATOR\"]").getResponse().getStatus()).isEqualTo(204);
    assertThat(roleEvents("ROLE_REVOKED", "EXPORT")).isEqualTo(1);
  }

  /**
   * The role „Lastschrift“: given and taken like „Export“, also as the only role and at the own
   * account; it opens {@code /api/contribution} and nothing else (009 FR-002, FR-003).
   */
  @Test
  @DisplayName(
      "009: Rolle Lastschrift vergeben und entziehen, auch als einzige und am eigenen Konto")
  void directDebitRole() throws Exception {
    Person person = person();
    admin.reauthenticate();
    assertThat(person.browser().send(get("/api/contribution")).getResponse().getStatus())
        .isEqualTo(403);

    assertThat(change(person.id(), "[\"DIRECT_DEBIT\"]").getResponse().getStatus()).isEqualTo(204);
    assertThat(roleEvents("ROLE_GRANTED", "DIRECT_DEBIT")).isEqualTo(1);
    assertThat(person.browser().send(get("/api/contribution")).getResponse().getStatus())
        .isNotIn(401, 403);
    assertThat(person.browser().listMandates()).isEqualTo(403);
    assertThat(person.browser().send(get("/api/exports")).getResponse().getStatus()).isEqualTo(403);

    assertThat(change(person.id(), "[\"TRUSTED_PERSON\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(roleEvents("ROLE_REVOKED", "DIRECT_DEBIT")).isEqualTo(1);
    assertThat(person.browser().send(get("/api/contribution")).getResponse().getStatus())
        .isEqualTo(403);

    String adminId = account(admin.username()).get("_id").toString();
    assertThat(
            change(adminId, "[\"ADMINISTRATOR\",\"EXPORT\",\"DIRECT_DEBIT\"]")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat(admin.browser().send(get("/api/contribution")).getResponse().getStatus())
        .isNotIn(401, 403);
    MvcResult swap = change(adminId, "[\"DIRECT_DEBIT\"]");
    assertThat(json(swap).path("code").asString()).isEqualTo("OWN_ACCOUNT");
    assertThat(change(adminId, "[\"ADMINISTRATOR\"]").getResponse().getStatus()).isEqualTo(204);
  }

  /**
   * The roles of the office: given by an administrator and effective at once, also without any
   * other role; they open {@code /api/office} and nothing else (046 FR-002, FR-003).
   */
  @Test
  @DisplayName("046: Geschäftsführer und Schreibkraft vergeben und entziehen, Wirkung sofort")
  void officeRoles() throws Exception {
    admin.reauthenticate();
    for (String role : List.of("OFFICE_MANAGER", "OFFICE_CLERK")) {
      Person person = person();
      assertThat(status(person, "/api/office/notices/count")).isEqualTo(403);

      assertThat(change(person.id(), "[\"" + role + "\"]").getResponse().getStatus())
          .isEqualTo(204);
      assertThat(roleEvents("ROLE_GRANTED", role)).isEqualTo(1);
      assertThat(status(person, "/api/office/notices/count")).isNotIn(401, 403);
      assertThat(person.browser().listMandates()).isEqualTo(403);
      for (String closed : List.of("/api/exports", "/api/contribution", "/api/admin/accounts")) {
        assertThat(status(person, closed)).as(role + " " + closed).isEqualTo(403);
      }

      assertThat(change(person.id(), "[\"TRUSTED_PERSON\"]").getResponse().getStatus())
          .isEqualTo(204);
      assertThat(roleEvents("ROLE_REVOKED", role)).isEqualTo(1);
      assertThat(status(person, "/api/office/notices/count")).isEqualTo(403);
    }
  }

  /**
   * An administrator neither gives a role of the office to the own account nor takes it, but
   * another administrator may, together with every other role (046 FR-004, T-G3).
   */
  @Test
  @DisplayName("046: Rollen der Geschäftsstelle nie am eigenen Konto, sonst mit jeder verbunden")
  void officeRolesOfAdministrator() throws Exception {
    admin.reauthenticate();
    String adminId = account(admin.username()).get("_id").toString();
    for (String role : List.of("OFFICE_MANAGER", "OFFICE_CLERK")) {
      MvcResult own = change(adminId, "[\"ADMINISTRATOR\",\"" + role + "\"]");
      assertThat(own.getResponse().getStatus()).isEqualTo(403);
      assertThat(json(own).path("code").asString()).isEqualTo("OWN_ACCOUNT");
    }
    assertThat(admin.browser().send(get("/api/office/notices")).getResponse().getStatus())
        .isEqualTo(403);

    Person other = person();
    assertThat(
            change(
                    other.id(),
                    "[\"TRUSTED_PERSON\",\"ADMINISTRATOR\",\"EXPORT\",\"DIRECT_DEBIT\","
                        + "\"OFFICE_MANAGER\",\"OFFICE_CLERK\"]")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
    assertThat(status(other, "/api/office/notices/count")).isNotIn(401, 403);
    assertThat(status(other, "/api/admin/accounts")).isEqualTo(200);
  }

  /**
   * The status of a read by a person.
   *
   * @param person the person
   * @param path the path
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  private static int status(Person person, String path) throws Exception {
    return person.browser().send(get(path)).getResponse().getStatus();
  }

  /**
   * Counts granted or taken roles of one kind.
   *
   * @param type {@code ROLE_GRANTED} or {@code ROLE_REVOKED}
   * @param role the role
   * @return the number of events
   */
  private long roleEvents(String type, String role) {
    return mongo
        .getCollection("security_events")
        .countDocuments(new Document("type", type).append("details.role", role));
  }

  /**
   * Counts refused role changes with a reason.
   *
   * @param reason the reason
   * @return the number of events
   */
  private long rejections(String reason) {
    return mongo
        .getCollection("security_events")
        .countDocuments(
            new Document("type", "ROLE_CHANGE_REJECTED").append("details.reason", reason));
  }

  /**
   * Roles of locked accounts and of accounts waiting for a reset cannot be changed; locked
   * administrators do not count as capable (003 tasks.md T015, FR-002, FR-008, research R7).
   */
  @Test
  @DisplayName(
      "gesperrt oder Zurücksetzen ausstehend: Rollen unveränderlich, kein handlungsfähiger Administrator")
  void lockedAndResetPendingAccounts() throws Exception {
    admin.reauthenticate();
    Person locked = person();
    Person resetPending = person();
    change(locked.id(), "[\"ADMINISTRATOR\",\"TRUSTED_PERSON\"]");
    assertThat(roleChanges.activeAdministrators()).isEqualTo(2);

    setAccount(
        locked.username(),
        new Document(
            "lock",
            new Document("lockedAt", java.util.Date.from(clock.instant()))
                .append("lockedBy", "SYSTEM")
                .append("note", "Verdacht")));
    setAccount(resetPending.username(), new Document("status", "RESET_PENDING"));

    assertThat(roleChanges.activeAdministrators()).isEqualTo(1);
    for (Person person : List.of(locked, resetPending)) {
      MvcResult refused = change(person.id(), "[\"TRUSTED_PERSON\"]");
      assertThat(refused.getResponse().getStatus()).isEqualTo(409);
      assertThat(json(refused).path("code").asString()).isEqualTo("NOT_ACTIVE");
    }
    assertThat(account(locked.username()).getList("roles", String.class))
        .containsExactlyInAnyOrder("ADMINISTRATOR", "TRUSTED_PERSON");
  }

  /**
   * Changes stored fields of an account directly.
   *
   * @param username the user name
   * @param set the fields to set
   */
  private void setAccount(String username, Document set) {
    mongo
        .getCollection("accounts")
        .updateOne(new Document("username", username), new Document("$set", set));
  }

  /** An active account without stored roles gets a controlled answer (finding 6). */
  @Test
  @DisplayName("Konto ohne gespeicherte Rollen: geordnete Antwort statt Fehler 500")
  void handlesAccountWithoutRoles() throws Exception {
    Person person = person();
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", person.username()),
            new Document("$set", new Document("roles", List.of())));
    admin.reauthenticate();

    assertThat(change(person.id(), "[\"TRUSTED_PERSON\"]").getResponse().getStatus())
        .isEqualTo(204);
    assertThat(account(person.username()).getList("roles", String.class))
        .containsExactly("TRUSTED_PERSON");
  }

  /** Two simultaneous demotions of the last two administrators: one administrator remains. */
  @Test
  @DisplayName("zwei gleichzeitige Entzüge: ein Administrator bleibt")
  void keepsOneAdministratorUnderConcurrency() throws Exception {
    Person other = person();
    admin.reauthenticate();
    change(other.id(), "[\"ADMINISTRATOR\",\"TRUSTED_PERSON\"]");
    Administrator third = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    third.reauthenticate();
    String adminId = account(admin.username()).get("_id").toString();

    ExecutorService executor = Executors.newFixedThreadPool(2);
    List<Callable<Integer>> demotions = new ArrayList<>();
    demotions.add(() ->
        third
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + adminId + "/roles"),
                "{\"roles\":[\"TRUSTED_PERSON\"]}")
            .getResponse()
            .getStatus());
    demotions.add(() ->
        admin
            .browser()
            .sendJson(
                put("/api/admin/accounts/" + other.id() + "/roles"),
                "{\"roles\":[\"TRUSTED_PERSON\"]}")
            .getResponse()
            .getStatus());
    long revokedBefore = events("ROLE_REVOKED");
    long adminsBefore =
        mongo
            .getCollection("accounts")
            .countDocuments(new Document("roles", "ADMINISTRATOR").append("status", "ACTIVE"));
    executor.invokeAll(demotions);
    executor.shutdown();
    long adminsAfter =
        mongo
            .getCollection("accounts")
            .countDocuments(new Document("roles", "ADMINISTRATOR").append("status", "ACTIVE"));
    assertThat(events("ROLE_REVOKED") - revokedBefore).isEqualTo(adminsBefore - adminsAfter);

    assertThat(
            mongo
                .getCollection("accounts")
                .countDocuments(new Document("roles", "ADMINISTRATOR").append("status", "ACTIVE")))
        .isGreaterThanOrEqualTo(1);
  }

  /**
   * Sends {@code changeRoles} as the administrator.
   *
   * @param id the account
   * @param roles the roles as JSON array
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult change(String id, String roles) throws Exception {
    return admin
        .browser()
        .sendJson(put("/api/admin/accounts/" + id + "/roles"), "{\"roles\":" + roles + "}");
  }

  /**
   * Creates a logged in trusted person.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  private Person person() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);
    return new Person(username, account(username).get("_id").toString(), browser, passkey);
  }

  /**
   * A logged in person.
   *
   * @param username the user name
   * @param id the account ID
   * @param browser the browser
   * @param passkey the passkey
   */
  private record Person(
      String username, String id, LoginBrowser browser, SoftwarePasskey passkey) {}
}
