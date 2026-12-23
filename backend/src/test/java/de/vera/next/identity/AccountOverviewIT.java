package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.lang.reflect.RecordComponent;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/**
 * Overview of the accounts for administrators (003 tasks.md T018, US4, FR-003, FR-004, research
 * R11, contracts/openapi.yaml: ManagedAccount, contracts/modules.md: architecture rules).
 */
class AccountOverviewIT extends RegistrationIntegrationTest {

  /** Fields of contracts/openapi.yaml: ManagedAccount; nothing else may appear. */
  private static final Set<String> FIELDS =
      Set.of(
          "id",
          "username",
          "roles",
          "status",
          "locked",
          "lockedAt",
          "lockedBy",
          "lockNote",
          "resetCodeExpiresAt",
          "contactName",
          "contactPhone");

  private Administrator admin;

  /**
   * One logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Active, locked and reset accounts appear with their state; accounts waiting for approval do not
   * (US4-1, FR-004).
   */
  @Test
  @DisplayName("Übersicht: freigeschaltet, gesperrt, Zurücksetzen ausstehend – sonst nichts")
  void listsAllStates() throws Exception {
    String active = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String lockedByAdmin = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String lockedByOperator = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String resetOpen = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String resetExpired = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    Pending pending = pendingAccount();
    Instant lockedAt = clock.instant().minus(Duration.ofHours(3));
    String adminId = account(admin.username()).get("_id").toString();
    lock(lockedByAdmin, lockedAt, adminId, "Verdacht auf Weitergabe");
    lock(lockedByOperator, lockedAt, "OPERATOR", "Anweisung Vorstand");
    Instant openUntil = clock.instant().plus(Duration.ofHours(20));
    Instant expiredAt = clock.instant().minus(Duration.ofHours(1));
    reset(resetOpen, "OPEN", openUntil);
    reset(resetOpen, "REPLACED", clock.instant().plus(Duration.ofHours(10)));
    reset(resetExpired, "EXPIRED", expiredAt);

    MvcResult result = admin.browser().send(get("/api/admin/accounts"));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    JsonNode list = json(result);
    Map<String, JsonNode> byName = new HashMap<>();
    list.forEach(entry -> byName.put(entry.path("username").asString(), entry));
    assertThat(byName.keySet())
        .containsExactlyInAnyOrder(
            admin.username(), active, lockedByAdmin, lockedByOperator, resetOpen, resetExpired)
        .doesNotContain(pending.username());
    List<String> order = list.valueStream().map(e -> e.path("username").asString()).toList();
    assertThat(order).isSorted();
    list.forEach(entry -> assertThat(entry.propertyNames()).isSubsetOf(FIELDS));

    assertThat(byName.get(active).path("status").asString()).isEqualTo("ACTIVE");
    assertThat(byName.get(active).path("locked").asBoolean()).isFalse();
    assertThat(byName.get(active).path("lockNote").isNull()).isTrue();
    assertThat(byName.get(active).path("roles").get(0).asString()).isEqualTo("TRUSTED_PERSON");

    JsonNode locked = byName.get(lockedByAdmin);
    assertThat(locked.path("status").asString()).isEqualTo("ACTIVE");
    assertThat(locked.path("locked").asBoolean()).isTrue();
    assertThat(locked.path("lockedAt").asString()).isEqualTo(lockedAt.toString());
    assertThat(locked.path("lockedBy").asString()).isEqualTo(admin.username());
    assertThat(locked.path("lockNote").asString()).isEqualTo("Verdacht auf Weitergabe");
    assertThat(byName.get(lockedByOperator).path("lockedBy").asString()).isEqualTo("Betreiber");

    assertThat(byName.get(resetOpen).path("status").asString()).isEqualTo("RESET_PENDING");
    assertThat(byName.get(resetOpen).path("resetCodeExpiresAt").asString())
        .isEqualTo(openUntil.toString());
    assertThat(byName.get(resetExpired).path("resetCodeExpiresAt").asString())
        .isEqualTo(expiredAt.toString());
    assertThat(byName.get(active).path("resetCodeExpiresAt").isNull()).isTrue();
  }

  /** The overview contains neither factors nor mandates (FR-003, threat T-K12). */
  @Test
  @DisplayName("keine Zugangsdaten, keine Mandatsangaben")
  void containsNoFactorsOrMandates() throws Exception {
    activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));

    String body =
        admin.browser().send(get("/api/admin/accounts")).getResponse().getContentAsString();

    assertThat(body)
        .doesNotContain("passwordHash")
        .doesNotContain("recovery")
        .doesNotContain("passkey")
        .doesNotContain("webAuthn")
        .doesNotContain("mandate")
        .doesNotContain("lastLogin");
  }

  /**
   * The response type of the overview has exactly the fields of the contract (contracts/modules.md:
   * Antworttypen der Kontenübersicht).
   *
   * @throws Exception if the type is missing
   */
  @Test
  @DisplayName("Antworttyp ManagedAccountView hat genau die Felder des Vertrags")
  void viewHasOnlyContractFields() throws Exception {
    RecordComponent[] components =
        Class.forName("de.vera.next.identity.internal.administration.ManagedAccountView")
            .getRecordComponents();

    assertThat(Arrays.stream(components).map(RecordComponent::getName))
        .containsExactlyInAnyOrderElementsOf(FIELDS);
  }

  /**
   * Administrators see name and phone of trusted persons, read only, and nothing else of their
   * details; without details both are null (023 US4, FR-005; data-model.md:
   * ManagedAccountView.contactName, ManagedAccountView.contactPhone).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("023: Name und Telefon der Vertrauensperson, sonst keine Angaben")
  void showsNameAndPhoneOnly() throws Exception {
    String withDetails = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    String without = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    de.vera.next.shared.UserId detailed =
        de.vera.next.shared.UserId.of(account(withDetails).get("_id", java.util.UUID.class));
    try (com.mongodb.client.MongoClient client =
        de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      var details =
          client
              .getDatabase(de.vera.next.support.MongoTestSupport.DATABASE)
              .getCollection("trusted_person_details");
      details.deleteOne(new org.bson.Document("_id", detailed.value().toString()));
      details.deleteOne(
          new org.bson.Document(
              "_id", account(without).get("_id", java.util.UUID.class).toString()));
    }
    trustedPersonDetails.seedIfAbsent(
        detailed,
        new de.vera.next.trustedperson.internal.TrustedPersonDetails(
            "Erika Übersicht",
            "09123 777",
            "0171 555",
            "erika@example.org",
            new de.vera.next.trustedperson.internal.TrustedPersonDetails.Address(
                "Geheimgasse", "7", "91999", "Musterdorf"),
            new de.vera.next.trustedperson.internal.TrustedPersonDetails.BankAccount(
                "Erika Übersicht", "DE75512108001245126199")),
        clock.instant());

    MvcResult result = admin.browser().send(get("/api/admin/accounts"));

    String body = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    Map<String, JsonNode> byName = new HashMap<>();
    json(result).forEach(entry -> byName.put(entry.path("username").asString(), entry));
    assertThat(byName.get(withDetails).path("contactName").asString()).isEqualTo("Erika Übersicht");
    assertThat(byName.get(withDetails).path("contactPhone").asString()).isEqualTo("09123 777");
    assertThat(byName.get(without).path("contactName").isNull()).isTrue();
    assertThat(byName.get(without).path("contactPhone").isNull()).isTrue();
    assertThat(body)
        .doesNotContain("0171 555")
        .doesNotContain("erika@example.org")
        .doesNotContain("Geheimgasse")
        .doesNotContain("DE75");
  }

  /**
   * Unreadable details appear as not stored; reading the overview writes no event in the name of
   * the trusted person (code review 023).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "023: nicht lesbare Angaben als nicht gepflegt, kein Ereignis beim Lesen der Übersicht")
  void unreadableDetailsWithoutEvent() throws Exception {
    String damaged = activeAccount(new SoftwarePasskey(LoginBrowser.ORIGIN));
    try (com.mongodb.client.MongoClient client =
        de.vera.next.support.MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(de.vera.next.support.MongoTestSupport.DATABASE)
          .getCollection("trusted_person_details")
          .updateOne(
              new org.bson.Document(
                  "_id", account(damaged).get("_id", java.util.UUID.class).toString()),
              new org.bson.Document(
                  "$set",
                  new org.bson.Document(
                      "content", new org.bson.types.Binary(new byte[] {1, 2, 3}))));
    }

    MvcResult result = admin.browser().send(get("/api/admin/accounts"));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    Map<String, JsonNode> byName = new HashMap<>();
    json(result).forEach(entry -> byName.put(entry.path("username").asString(), entry));
    assertThat(byName.get(damaged).path("contactName").isNull()).isTrue();
    assertThat(events("TRUSTED_PERSON_DETAILS_UNREADABLE")).isZero();
  }

  /** A trusted person is refused and the attempt is recorded (US4-2, FR-001). */
  @Test
  @DisplayName("Vertrauensperson → 403, Versuch protokolliert")
  void trustedPersonRefused() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);
    long before = events("ACCESS_DENIED");

    MvcResult result = browser.send(get("/api/admin/accounts"));

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(result.getResponse().getContentAsString()).doesNotContain(admin.username());
    assertThat(events("ACCESS_DENIED") - before).isEqualTo(1);
  }

  /**
   * Locks an account directly.
   *
   * @param username the user name
   * @param at time of the lock
   * @param by actor
   * @param note the note
   */
  private void lock(String username, Instant at, String by, String note) {
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(at))
                        .append("lockedBy", by)
                        .append("note", note))));
  }

  /**
   * Sets an account to wait for a reset and stores a reset code as feature 003 stores it.
   *
   * @param username the user name
   * @param status status of the code
   * @param expiresAt end of the code
   */
  private void reset(String username, String status, Instant expiresAt) {
    UUID accountId = account(username).get("_id", UUID.class);
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("username", username),
            new Document("$set", new Document("status", "RESET_PENDING")));
    byte[] hash = new byte[32];
    UUID id = UUID.randomUUID();
    System.arraycopy(
        java.nio.ByteBuffer.allocate(16)
            .putLong(id.getMostSignificantBits())
            .putLong(id.getLeastSignificantBits())
            .array(),
        0,
        hash,
        0,
        16);
    mongo
        .getCollection("invitations")
        .insertOne(
            new Document("_id", id)
                .append("kind", "RESET")
                .append("codeHash", new Binary(hash))
                .append("status", status)
                .append("accountId", accountId)
                .append("createdAt", Date.from(clock.instant().minus(Duration.ofHours(1))))
                .append("createdBy", "OPERATOR")
                .append("expiresAt", Date.from(expiresAt)));
  }
}
