package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.retention.internal.monitor.RunMonitor;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The retention administration of the web application and the monitoring of the runs (tasks.md
 * T026, T027, T037; spec 004 FR-005a, FR-009, US1 scenario 7).
 */
class RetentionAdministrationIT extends IdentityIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private RunMonitor monitor;

  private Administrator admin;

  /**
   * An empty database and one logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    MongoTestSupport.resetDatabase();
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * The overview shows counts of the open approval but never the IDs of its mandates; approval
   * needs a renewed login and works once.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Freigabe: nur Zahlen, erneute Anmeldung nötig, nur einmal möglich")
  void approval() throws Exception {
    String id = UUID.randomUUID().toString();
    pendingApproval(id);

    JsonNode overview = json(admin.browser().send(get("/api/admin/retention")));
    JsonNode approval = overview.path("approval");
    assertThat(approval.path("id").asString()).isEqualTo(id);
    assertThat(approval.path("firstRun").asBoolean()).isTrue();
    assertThat(approval.path("counts").path("mandates").asInt()).isEqualTo(2);
    assertThat(approval.has("items")).isFalse();
    assertThat(overview.toString()).doesNotContain("m-secret");

    MvcResult withoutRenewal = approve(id);
    assertThat(withoutRenewal.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(withoutRenewal).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(events("RETENTION_ACTION_REJECTED")).isEqualTo(1);

    admin.reauthenticate();
    MvcResult approved = approve(id);
    assertThat(approved.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(approved).path("status").asString()).isEqualTo("APPROVED");
    assertThat(json(approved).path("approvedBy").asString()).isEqualTo(admin.username());
    assertThat(events("RETENTION_APPROVED")).isEqualTo(1);

    MvcResult again = approve(id);
    assertThat(again.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(again).path("code").asString()).isEqualTo("APPROVAL_NOT_PENDING");
    assertThat(approve(UUID.randomUUID().toString()).getResponse().getStatus()).isEqualTo(404);
    assertThat(approve("kein-uuid").getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Trusted persons have no access; the refusal is recorded (FR-011a).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vertrauensperson: 403 und ACCESS_DENIED")
  void trustedPersonDenied() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser person = new LoginBrowser(mvc);
    assertThat(person.login(username, de.vera.next.support.IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(200);
    assertThat(person.loginWithPasskey(passkey, true, false)).isEqualTo(200);
    long before = events("ACCESS_DENIED");

    assertThat(person.send(get("/api/admin/retention")).getResponse().getStatus()).isEqualTo(403);
    assertThat(
            person
                .send(post("/api/admin/retention/approvals/" + UUID.randomUUID()))
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(events("ACCESS_DENIED")).isEqualTo(before + 2);
  }

  /** FR-009: after 36 hours without run one event per day, not before. */
  @Test
  @DisplayName("ausgebliebener Lauf: nach 36 Stunden einmal je Tag gemeldet")
  void missedRun() {
    Instant now = clock.instant();
    assertThat(monitor.check()).isFalse();
    try (var client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_runs")
          .insertOne(run(now.minus(Duration.ofHours(35))));
    }
    clock.advance(Duration.ofHours(1));
    assertThat(monitor.check()).isFalse();

    clock.advance(Duration.ofHours(2));
    assertThat(monitor.check()).isTrue();
    assertThat(monitor.check()).isFalse();
    assertThat(events("RETENTION_RUN_MISSED")).isEqualTo(1);
  }

  /**
   * Several instances of the web application check at the same minute; the missed run is still
   * reported once (code review of feature 004).
   *
   * @throws Exception if a check fails
   */
  @Test
  @DisplayName("ausgebliebener Lauf: gleichzeitige Prüfungen melden nur einmal")
  void missedRunReportedOnceByConcurrentChecks() throws Exception {
    try (var client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_runs")
          .insertOne(run(clock.instant().minus(Duration.ofHours(40))));
    }
    monitor.check();
    try (var client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_state")
          .updateOne(
              new Document("_id", "state"),
              new Document("$unset", new Document("lastMissedReportOn", "")));
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("security_events")
          .deleteMany(new Document("type", "RETENTION_RUN_MISSED"));
    }
    int instances = 8;
    java.util.concurrent.CyclicBarrier start = new java.util.concurrent.CyclicBarrier(instances);
    java.util.concurrent.ExecutorService pool =
        java.util.concurrent.Executors.newFixedThreadPool(instances);
    try {
      List<java.util.concurrent.Future<Boolean>> results = new java.util.ArrayList<>();
      for (int i = 0; i < instances; i++) {
        results.add(
            pool.submit(() -> {
              start.await();
              return monitor.check();
            }));
      }
      long reported = 0;
      for (java.util.concurrent.Future<Boolean> result : results) {
        reported += result.get() ? 1 : 0;
      }
      assertThat(reported).isEqualTo(1);
    } finally {
      pool.shutdownNow();
    }
    assertThat(events("RETENTION_RUN_MISSED")).isEqualTo(1);
  }

  /**
   * After {@code restored} on a database without monitoring state, the check still works and starts
   * its watch then.
   */
  @Test
  @DisplayName("Überwachung startet auch nach restored ohne bisherigen Zustand")
  void monitorAfterRestoredWithoutState() {
    try (var client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_state")
          .insertOne(
              new Document("_id", "state")
                  .append("restore", new Document("startedAt", Date.from(clock.instant()))));
    }

    assertThat(monitor.check()).isFalse();
    clock.advance(Duration.ofHours(37));
    assertThat(monitor.check()).isTrue();
  }

  /**
   * Stores an open approval as the run does.
   *
   * @param id the approval
   */
  private static void pendingApproval(String id) {
    try (var client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_approvals")
          .insertOne(
              new Document("_id", id)
                  .append("status", "PENDING")
                  .append("createdAt", Date.from(Instant.parse("2041-01-01T01:30:00Z")))
                  .append(
                      "counts",
                      new Document("mandates", 2)
                          .append("reduce", 0)
                          .append("restrict", 0)
                          .append("erase", 1)
                          .append("eraseResidue", 1))
                  .append("items", List.of("ERASE:m-secret-1", "ERASE_RESIDUE:m-secret-2"))
                  .append("firstRun", true));
    }
  }

  /**
   * A successful run record.
   *
   * @param startedAt the start
   * @return the document
   */
  private static Document run(Instant startedAt) {
    return new Document("_id", UUID.randomUUID().toString())
        .append("startedAt", Date.from(startedAt))
        .append("outcome", "SUCCEEDED");
  }

  /**
   * Approves as the administrator.
   *
   * @param id the approval
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult approve(String id) throws Exception {
    return admin.browser().send(post("/api/admin/retention/approvals/" + id));
  }

  /**
   * Reads the JSON answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString());
  }
}
