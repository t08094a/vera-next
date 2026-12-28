package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Invitation codes of administrators (002 tasks.md T023; US1, FR-001 to FR-007, FR-021;
 * contracts/openapi.yaml, tag admin).
 */
class InvitationIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private Administrator admin;

  /**
   * Times after the real date, so the TTL monitor of MongoDB removes nothing during the test; one
   * logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 10, 0));
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /** A code is shown exactly once, listed without value, its creation recorded (US1-1). */
  @Test
  @DisplayName("Code einmal angezeigt, in der Liste ohne Wert, Erzeugung protokolliert")
  void createsCode() throws Exception {
    admin.reauthenticate();

    MvcResult created = create("Bezirk Nord");

    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    assertThat(created.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode body = json(created);
    String code = body.path("code").asString();
    assertThat(code).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
    assertThat(body.path("note").asString()).isEqualTo("Bezirk Nord");
    assertThat(body.path("createdBy").asString()).isEqualTo(admin.username());
    assertThat(body.path("expiresAt").asString()).isEqualTo("2030-01-08T09:00:00Z");

    JsonNode list = json(admin.browser().send(get("/api/admin/invitations")));
    assertThat(list.size()).isEqualTo(1);
    assertThat(list.get(0).has("code")).isFalse();
    assertThat(list.get(0).path("id").asString()).isEqualTo(body.path("id").asString());
    assertThat(stored().toJson()).doesNotContain(code).doesNotContain(code.replace("-", ""));
    Document event = event("INVITATION_CREATED");
    assertThat(event.toJson()).doesNotContain("Bezirk").doesNotContain(code.replace("-", ""));
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(body.path("id").asString());
  }

  /** Creating a code needs a renewed login; listing and revoking do not (FR-001). */
  @Test
  @DisplayName("Erzeugen nur nach erneuter Anmeldung")
  void createNeedsReauthentication() throws Exception {
    MvcResult refused = create("Bezirk Nord");

    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(mongo.getCollection("invitations").countDocuments()).isZero();
    assertThat(admin.browser().send(get("/api/admin/invitations")).getResponse().getStatus())
        .isEqualTo(200);
  }

  /** An open code can be revoked once; afterwards it is no longer listed (US1-2). */
  @Test
  @DisplayName("offener Code widerrufbar, danach nicht mehr in der Liste")
  void revokesCode() throws Exception {
    admin.reauthenticate();
    String id = json(create("Bezirk Süd")).path("id").asString();

    MvcResult revoked = revoke(id);
    MvcResult again = revoke(id);

    assertThat(revoked.getResponse().getStatus()).isEqualTo(204);
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("NOT_OPEN");
    assertThat(json(admin.browser().send(get("/api/admin/invitations"))).size()).isZero();
    assertThat(events("INVITATION_REVOKED")).isEqualTo(1);
    assertThat(stored().containsKey("note")).isFalse();
    assertThat(revoke("6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11").getResponse().getStatus())
        .isEqualTo(404);
  }

  /** Ten codes per day; the eleventh is refused and recorded (US1-4, FR-007). */
  @Test
  @DisplayName("Tagesgrenze 10 Codes, der 11. abgewiesen")
  void limitsCodesPerDay() throws Exception {
    admin.reauthenticate();
    for (int i = 0; i < 10; i++) {
      assertThat(create("Code " + i).getResponse().getStatus()).isEqualTo(201);
    }

    MvcResult refused = create("Code 10");

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(events("USAGE_LIMIT_EXCEEDED")).isEqualTo(1);
    assertThat(mongo.getCollection("invitations").countDocuments()).isEqualTo(10);
  }

  /** At most 20 open codes, also from two administrators (FR-007). */
  @Test
  @DisplayName("höchstens 20 offene Codes")
  void limitsOpenCodes() throws Exception {
    Administrator second = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    admin.reauthenticate();
    second.reauthenticate();
    for (int i = 0; i < 10; i++) {
      assertThat(create("Code A" + i).getResponse().getStatus()).isEqualTo(201);
      assertThat(
              second
                  .browser()
                  .sendJson(post("/api/admin/invitations"), "{\"note\":\"Code B" + i + "\"}")
                  .getResponse()
                  .getStatus())
          .isEqualTo(201);
    }
    admin.reauthenticate();
    String id =
        json(admin.browser().send(get("/api/admin/invitations"))).get(0).path("id").asString();
    assertThat(revoke(id).getResponse().getStatus()).isEqualTo(204);
    MvcResult refusedByDay = create("Code 21");

    assertThat(refusedByDay.getResponse().getStatus()).isEqualTo(429);
    assertThat(json(admin.browser().send(get("/api/admin/invitations"))).size()).isEqualTo(19);
    Administrator third = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
    third.reauthenticate();
    assertThat(
            third
                .browser()
                .sendJson(post("/api/admin/invitations"), "{\"note\":\"Code C\"}")
                .getResponse()
                .getStatus())
        .isEqualTo(201);
    MvcResult refused =
        third.browser().sendJson(post("/api/admin/invitations"), "{\"note\":\"Code D\"}");
    assertThat(refused.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(refused).path("code").asString()).isEqualTo("TOO_MANY_OPEN_INVITATIONS");
  }

  /** The note follows an allowlist; anything else is refused without storing (data-model.md). */
  @Test
  @DisplayName("Vermerk nur mit erlaubten Zeichen und höchstens 60 Zeichen")
  void validatesNote() throws Exception {
    admin.reauthenticate();
    for (String note : List.of("", "x".repeat(61), "<script>", "Name\u0000", "a;b")) {
      assertThat(create(note).getResponse().getStatus()).as(note).isEqualTo(400);
    }
    assertThat(create("Müller (Bezirk 3/Nord), Ost-Teil.").getResponse().getStatus())
        .isEqualTo(201);
  }

  /** A trusted person has no access to the administration (US1-3). */
  @Test
  @DisplayName("Vertrauensperson ohne Zugriff auf die Verwaltung")
  void trustedPersonDenied() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, de.vera.next.support.IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);

    MvcResult denied = browser.send(get("/api/admin/invitations"));

    assertThat(denied.getResponse().getStatus()).isEqualTo(403);
    assertThat(events("ACCESS_DENIED")).isEqualTo(1);
  }

  /**
   * Sends {@code createInvitation}.
   *
   * @param note the note
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult create(String note) throws Exception {
    return admin
        .browser()
        .sendJson(
            post("/api/admin/invitations"),
            JSON.writeValueAsString(JSON.createObjectNode().put("note", note)));
  }

  /** A revocation that meets a concurrent change of the code waits for it (no 500). */
  @Test
  @DisplayName("gleichzeitige Änderung am Code: Widerruf wartet statt mit 500 zu scheitern")
  void revocationWaitsForConcurrentChange() throws Exception {
    admin.reauthenticate();
    String id = json(create("Bezirk Süd")).path("id").asString();

    MvcResult revoked =
        SlowConcurrentWriter.during(
            "invitations", new Document("status", "OPEN"), () -> revoke(id));

    assertThat(revoked.getResponse().getStatus()).isEqualTo(204);
    assertThat(events("INVITATION_REVOKED")).isEqualTo(1);
  }

  /**
   * Sends {@code revokeInvitation}.
   *
   * @param id the ID
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult revoke(String id) throws Exception {
    return admin.browser().send(post("/api/admin/invitations/" + id + "/revocation"));
  }

  /**
   * The stored code.
   *
   * @return the document
   */
  private Document stored() {
    Document document = mongo.getCollection("invitations").find().first();
    assertThat(document).isNotNull();
    return document;
  }

  /**
   * The first event of a type.
   *
   * @param type the type
   * @return the event
   */
  private Document event(String type) {
    Document document =
        mongo.getCollection("security_events").find(new Document("type", type)).first();
    assertThat(document).isNotNull();
    return document;
  }

  /**
   * Parses a JSON answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }
}
