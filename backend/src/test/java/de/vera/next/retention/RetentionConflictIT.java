package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.UpdateOptions;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Approval and confirmation succeed while a run touches the guard at the same time (code review of
 * feature 004; research R5a): the write conflict is repeated instead of answered with an error.
 */
class RetentionConflictIT extends RetentionWebTest {

  @MockitoSpyBean private HoldGuard guard;

  /**
   * The guard exists, as after the first transaction of a run, and the administrator has renewed
   * the login.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void guardAndRenewal() throws Exception {
    createGuard();
    admin.reauthenticate();
  }

  /**
   * A run commits a guard increment right before the approval touches the guard.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Freigabe während eines Laufs: Konflikt am Wächter wird wiederholt")
  void approvalRepeatsConflict() throws Exception {
    String id = UUID.randomUUID().toString();
    storeDocument(
        "retention_approvals",
        new Document("_id", id)
            .append("status", "PENDING")
            .append("createdAt", Date.from(Instant.parse("2026-11-29T01:30:00Z")))
            .append(
                "counts",
                new Document("mandates", 1)
                    .append("reduce", 0)
                    .append("restrict", 0)
                    .append("erase", 1)
                    .append("eraseResidue", 0))
            .append("items", List.of())
            .append("firstRun", true));
    runCommitsBeforeFirstTouch();

    MvcResult result = admin.browser().send(post("/api/admin/retention/approvals/" + id));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(count("security_events", new Document("type", "RETENTION_APPROVED"))).isEqualTo(1);
  }

  /**
   * A run commits a guard increment right before the confirmation touches the guard.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Bestätigung während eines Laufs: Konflikt am Wächter wird wiederholt")
  void confirmationRepeatsConflict() throws Exception {
    storeDocument(
        "retention_state",
        new Document("_id", "state")
            .append(
                "restore",
                new Document("startedAt", Date.from(Instant.parse("2026-11-29T08:00:00Z")))));
    runCommitsBeforeFirstTouch();

    MvcResult result = admin.browser().send(post("/api/admin/retention/restore/confirmation"));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(count("security_events", new Document("type", "RETENTION_HOLDS_CONFIRMED")))
        .isEqualTo(1);
  }

  /**
   * At the first touch of the guard, a run commits its own increment before the real call, so the
   * transaction of the request loses the write conflict once.
   */
  private void runCommitsBeforeFirstTouch() {
    AtomicBoolean done = new AtomicBoolean();
    doAnswer(
            invocation -> {
              if (done.compareAndSet(false, true)) {
                try (MongoClient client = MongoTestSupport.openAdministratorClient();
                    ClientSession session = client.startSession()) {
                  session.withTransaction(() -> {
                    incrementGuard(session, client.getDatabase(MongoTestSupport.DATABASE));
                    return null;
                  });
                }
              }
              return invocation.callRealMethod();
            })
        .when(AopTestUtils.<HoldGuard>getUltimateTargetObject(guard))
        .touch();
  }

  /** Creates the guard document outside a transaction. */
  private static void createGuard() {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("retention_state")
          .updateOne(
              new Document("_id", "guard"),
              new Document("$inc", new Document("seq", 1L)),
              new UpdateOptions().upsert(true));
    }
  }

  /**
   * Increments the guard in the transaction of a session, as a run does.
   *
   * @param session the session
   * @param db the database
   */
  private static void incrementGuard(ClientSession session, MongoDatabase db) {
    db.getCollection("retention_state")
        .updateOne(
            session, new Document("_id", "guard"), new Document("$inc", new Document("seq", 1L)));
  }

  /**
   * Stores a document as database administrator.
   *
   * @param collection the collection
   * @param document the document
   */
  private static void storeDocument(String collection, Document document) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      client.getDatabase(MongoTestSupport.DATABASE).getCollection(collection).insertOne(document);
    }
  }
}
