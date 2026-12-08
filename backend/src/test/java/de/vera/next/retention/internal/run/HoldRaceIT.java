package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.retention.internal.HoldGuard;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiConsumer;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;

/**
 * A hold set while the run works on the same mandates (tasks.md T042; spec 004 edge case
 * "Löschsperre während eines Laufs", SC-002; plan T-L2; research R5a).
 *
 * <p>The hold is set as the web application does, in its own transaction with the guard, at a fixed
 * point of the run: after the transaction of the first mandate and before the second touches the
 * guard. The case of a hold set while a mandate transaction is open is checked by {@code
 * RetentionTransactionSpikeIT}.
 */
class HoldRaceIT extends RetentionProcessTest {

  @MockitoSpyBean private HoldGuard guard;

  /** Two mandates due for erasure, after the first approval. */
  @BeforeEach
  void twoDueMandates() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-06-30");
    archived("m-2", 10002, "2030-06-30");
    at(LocalDateTime.of(2041, 3, 1, 10, 0));
  }

  /** A hold confirmed before the transaction of a mandate keeps that mandate (SC-002). */
  @Test
  @DisplayName("bestätigt gesetzte Sperre während des Laufs: Mandat wird nicht gelöscht")
  void confirmedHoldKeepsMandate() {
    String[] heldId = new String[1];
    afterFirstErasure(() -> {
      heldId[0] = erased("m-1") ? "m-2" : "m-1";
      setHold(heldId[0].equals("m-1") ? 10001 : 10002);
    });

    RunResult result = run.execute();

    assertThat(result.erased()).isEqualTo(1);
    assertThat(result.deferredByHold()).isEqualTo(1);
    assertThat(erased(heldId[0])).isFalse();
    assertThat(find("mandates", heldId[0])).containsKey("content");
    assertThat(count("change_log", new Document("subjectId", heldId[0]))).isEqualTo(2);
    assertThat(count("deletion_records", new Document())).isEqualTo(1);
  }

  /** An erasure finished before the hold stays; the hold applies from then on. */
  @Test
  @DisplayName("vor der Sperre abgeschlossene Löschung bleibt")
  void earlierErasureStays() {
    String[] erasedFirst = new String[1];
    afterFirstErasure(() -> {
      erasedFirst[0] = erased("m-1") ? "m-1" : "m-2";
      setHold(erasedFirst[0].equals("m-1") ? 10001 : 10002);
    });

    RunResult result = run.execute();

    assertThat(result.erased()).isEqualTo(2);
    assertThat(erased(erasedFirst[0])).isTrue();
    assertThat(find("deletion_holds", erasedFirst[0].equals("m-1") ? "M-10001" : "M-10002"))
        .isNotNull();
  }

  /**
   * A restore marked while the run works stops the following deletions at once; the run then waits
   * for the confirmation of the holds (FR-016; code review of feature 004).
   */
  @Test
  @DisplayName("Wiederherstellung während des Laufs: weitere Löschungen unterbleiben")
  void restoreDuringRunStopsDeletions() {
    String[] notErased = new String[1];
    afterFirstErasure(() -> {
      notErased[0] = erased("m-1") ? "m-2" : "m-1";
      inTransaction((db, session) -> {
        db.getCollection("retention_state")
            .updateOne(
                session,
                new Document("_id", "state"),
                new Document(
                    "$set",
                    new Document(
                        "restore",
                        new Document(
                            "startedAt", Date.from(Instant.parse("2041-03-01T09:30:00Z"))))),
                new com.mongodb.client.model.UpdateOptions().upsert(true));
        db.getCollection("retention_state")
            .updateOne(
                session,
                new Document("_id", "guard"),
                new Document("$inc", new Document("seq", 1L)));
      });
    });

    RunResult result = run.execute();

    assertThat(result.erased()).isEqualTo(1);
    assertThat(result.outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_HOLD_CONFIRMATION);
    assertThat(erased(notErased[0])).isFalse();
    assertThat(find("mandates", notErased[0])).containsKey("content");
    assertThat(find("retention_state", "state")).containsKey("restore");
  }

  /**
   * Runs an action once, at the first call of {@link HoldGuard#touch()} after exactly one mandate
   * is erased, that is before the transaction of the second mandate writes; then the real call.
   *
   * @param action the action
   */
  private void afterFirstErasure(Runnable action) {
    AtomicBoolean done = new AtomicBoolean();
    doAnswer(
            invocation -> {
              if (!done.get() && erased("m-1") != erased("m-2")) {
                done.set(true);
                action.run();
              }
              return invocation.callRealMethod();
            })
        .when(AopTestUtils.<HoldGuard>getUltimateTargetObject(guard))
        .touch();
  }

  /**
   * Tells whether a mandate is erased.
   *
   * @param id the mandate
   * @return whether only the tombstone is left
   */
  private static boolean erased(String id) {
    return Boolean.TRUE.equals(find("mandates", id).getBoolean("erased"));
  }

  /**
   * Sets a hold like the web application: the hold and the guard in one committed transaction.
   *
   * @param number the mandate number
   */
  private static void setHold(int number) {
    inTransaction((db, session) -> {
      db.getCollection("deletion_holds")
          .insertOne(
              session,
              new Document("_id", "M-" + number)
                  .append("scope", "MANDATE")
                  .append("mandateNumber", number)
                  .append("reasonKind", "CLAIM")
                  .append("note", "Anspruch")
                  .append("setBy", UUID.randomUUID())
                  .append("setByName", "admin.a")
                  .append("setAt", Date.from(Instant.parse("2041-03-01T09:00:00Z"))));
      db.getCollection("retention_state")
          .updateOne(
              session, new Document("_id", "guard"), new Document("$inc", new Document("seq", 1L)));
    });
  }

  /**
   * Runs work in a committed transaction of a separate connection.
   *
   * @param work the work
   */
  private static void inTransaction(BiConsumer<MongoDatabase, ClientSession> work) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids();
        ClientSession session = client.startSession()) {
      MongoDatabase db = client.getDatabase(MongoTestSupport.DATABASE);
      session.withTransaction(() -> {
        work.accept(db, session);
        return null;
      });
    }
  }
}
