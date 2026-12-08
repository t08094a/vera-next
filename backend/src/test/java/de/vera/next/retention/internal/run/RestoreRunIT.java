package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.retention.internal.RetentionCommand;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

/**
 * The retention process after a restore (tasks.md T060; spec 004 FR-016, US5 scenarios 1 and 2,
 * SC-006; research R12; plan T-L8). The web side (blocked mandates, confirmation) is checked by
 * {@code RestoreIT}. The switch for restrictions is on, so the restriction can be seen running on.
 */
@TestPropertySource(properties = "vera.retention.restriction-enabled=true")
class RestoreRunIT extends RetentionProcessTest {

  @Autowired private RetentionOperations operations;

  /**
   * {@code restored} sets the start of the restore and records it as an event of the operator; a
   * second {@code restored} starts over and needs a new confirmation.
   */
  @Test
  @DisplayName("restored: Zustand gesetzt, Ereignis des Betreibers, erneuter Aufruf beginnt neu")
  void restoredCommand() {
    at(LocalDateTime.of(2042, 1, 2, 8, 0));

    RetentionOperations.Outcome outcome = operations.run(RetentionCommand.Kind.RESTORED);

    assertThat(outcome.successful()).isTrue();
    assertThat(outcome.summary()).contains("Wiederherstellung");
    assertThat(restore()).containsEntry("startedAt", Date.from(clock.instant()));
    assertThat(count("security_events", new Document("type", "RETENTION_RESTORE_STARTED")))
        .isEqualTo(1);
    assertThat(
            count(
                "security_events",
                new Document("type", "RETENTION_RESTORE_STARTED")
                    .append("details.actor", "OPERATOR")))
        .isEqualTo(1);
    assertThat(operations.run(RetentionCommand.Kind.STATUS).summary())
        .contains("Wiederherstellung: läuft seit")
        .contains("Löschsperren bestätigt: nein");

    confirm();
    at(LocalDateTime.of(2042, 1, 3, 8, 0));
    operations.run(RetentionCommand.Kind.RESTORED);

    assertThat(restore())
        .containsEntry("startedAt", Date.from(clock.instant()))
        .doesNotContainKeys("holdsConfirmedAt", "holdsConfirmedBy", "holdsConfirmedByName");
  }

  /**
   * Until the confirmation the run executes neither deletions nor liftings nor the expiry of
   * deletion records; the restriction runs on. After the confirmation it catches up on all due
   * deletions with new deletion records, leaves held mandates and ends the restore.
   */
  @Test
  @DisplayName("ohne Bestätigung nur Einschränkung, danach alles nachgeholt und Zustand entfernt")
  void suspendedUntilConfirmed() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2038-06-30");
    deleted("m-3", 10003, "2036-05-01T10:00:00Z");
    archived("m-5", 10005, "2030-12-31");
    hold("M-10005");
    hold("M-10004");
    liftObserved("M-10004", "2041-12-01T08:00:00Z", "2041-12-08T08:00:00Z");
    expiredRecord(10009);
    restored("2042-01-01T12:00:00Z");
    at(LocalDateTime.of(2042, 1, 2, 2, 30));

    RunResult waiting = run.execute();

    assertThat(waiting.outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_HOLD_CONFIRMATION);
    assertThat(waiting.restricted()).isPositive();
    assertThat(waiting.reduced()).isZero();
    assertThat(waiting.erased()).isZero();
    assertThat(waiting.residuesErased()).isZero();
    assertThat(waiting.recordsExpired()).isZero();
    assertThat(waiting.holdsLifted()).isZero();
    assertThat(find("mandates", "m-1")).containsKey("content");
    assertThat(find("deletion_holds", "M-10004")).isNotNull();
    assertThat(count("deletion_records", new Document("mandateNumber", 10009))).isEqualTo(1);
    assertThat(restore()).isNotNull();
    assertThat(lastRunOutcome()).isEqualTo("WAITING_FOR_HOLD_CONFIRMATION");

    confirm();
    at(LocalDateTime.of(2042, 1, 2, 3, 0));
    RunResult caughtUp = run.execute();

    assertThat(caughtUp.outcome()).isEqualTo(RunResult.Outcome.SUCCEEDED);
    assertThat(caughtUp.erased()).isEqualTo(1);
    assertThat(caughtUp.reduced()).isEqualTo(1);
    assertThat(caughtUp.residuesErased()).isEqualTo(1);
    assertThat(caughtUp.recordsExpired()).isEqualTo(1);
    assertThat(caughtUp.holdsLifted()).isEqualTo(1);
    assertThat(caughtUp.deferredByHold()).isEqualTo(1);
    assertThat(find("mandates", "m-1")).containsEntry("erased", true);
    assertThat(find("mandates", "m-5")).containsKey("content");
    assertThat(count("deletion_records", new Document("mandateNumber", 10001))).isEqualTo(1);
    assertThat(count("deletion_records", new Document("mandateNumber", 10003))).isEqualTo(1);
    assertThat(restore()).as("Zustand entfernt, obwohl m-5 gesperrt bleibt").isNull();
    assertThat(count("security_events", new Document("type", "RETENTION_RESTORE_COMPLETED")))
        .isEqualTo(1);

    at(LocalDateTime.of(2042, 1, 3, 2, 30));
    run.execute();
    assertThat(count("security_events", new Document("type", "RETENTION_RESTORE_COMPLETED")))
        .as("nur einmal")
        .isEqualTo(1);
  }

  /**
   * Approvals given after the time of the backup are lost; the first run after the confirmation
   * asks for a new one, and the restore ends only after the approved deletions.
   */
  @Test
  @DisplayName("nach Bestätigung: Freigabe nötig, Zustand bleibt bis zur Ausführung")
  void restoreEndsAfterApproval() {
    archived("m-1", 10001, "2030-12-31");
    restored("2042-01-01T12:00:00Z");
    confirm();
    at(LocalDateTime.of(2042, 1, 2, 2, 30));

    RunResult waiting = run.execute();

    assertThat(waiting.outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    assertThat(restore()).isNotNull();

    asAdministrator(db ->
        db.getCollection("retention_approvals")
            .updateOne(
                new Document("status", "PENDING"),
                new Document("$set", new Document("status", "APPROVED"))));
    at(LocalDateTime.of(2042, 1, 3, 2, 30));
    RunResult approved = run.execute();

    assertThat(approved.outcome()).isEqualTo(RunResult.Outcome.SUCCEEDED);
    assertThat(approved.erased()).isEqualTo(1);
    assertThat(restore()).isNull();
  }

  /**
   * An approval given before the confirmation is not used up by a suspended run: the first approval
   * stays open, and the approved deletions run only after the confirmation (FR-005a; code review of
   * feature 004).
   */
  @Test
  @DisplayName("ausgesetzter Lauf verbraucht keine Freigabe")
  void suspendedRunKeepsApproval() {
    archived("m-1", 10001, "2030-12-31");
    at(LocalDateTime.of(2042, 1, 2, 2, 30));
    assertThat(run.execute().outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    restored("2042-01-02T12:00:00Z");
    asAdministrator(db ->
        db.getCollection("retention_approvals")
            .updateOne(
                new Document("status", "PENDING"),
                new Document("$set", new Document("status", "APPROVED"))));

    at(LocalDateTime.of(2042, 1, 3, 2, 30));
    RunResult suspended = run.execute();

    assertThat(suspended.outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_HOLD_CONFIRMATION);
    assertThat(count("retention_approvals", new Document("status", "APPROVED"))).isEqualTo(1);
    assertThat(find("retention_observations", "run")).doesNotContainKey("firstApprovalAt");

    confirm();
    at(LocalDateTime.of(2042, 1, 4, 2, 30));
    RunResult confirmed = run.execute();

    assertThat(confirmed.erased()).isEqualTo(1);
    assertThat(count("retention_approvals", new Document("status", "EXECUTED"))).isEqualTo(1);
    assertThat(restore()).isNull();
  }

  /**
   * Stores the state after {@code restored} as the command does.
   *
   * @param startedAt the start of the restore
   */
  private static void restored(String startedAt) {
    asAdministrator(db ->
        db.getCollection("retention_state")
            .insertOne(
                new Document("_id", "state")
                    .append(
                        "restore",
                        new Document("startedAt", Date.from(Instant.parse(startedAt))))));
  }

  /** Confirms the holds as the web application does. */
  private static void confirm() {
    asAdministrator(db ->
        db.getCollection("retention_state")
            .updateOne(
                new Document("_id", "state"),
                new Document(
                    "$set",
                    new Document(
                            "restore.holdsConfirmedAt",
                            Date.from(Instant.parse("2042-01-02T00:00:00Z")))
                        .append("restore.holdsConfirmedBy", UUID.randomUUID())
                        .append("restore.holdsConfirmedByName", "admin.a"))));
  }

  /**
   * Requests the lifting of a hold and lets the run have seen it for more than 7 days.
   *
   * @param id the hold
   * @param requestedAt the request
   * @param effectiveAt the earliest effect
   */
  private static void liftObserved(String id, String requestedAt, String effectiveAt) {
    Date requested = Date.from(Instant.parse(requestedAt));
    asAdministrator(db -> {
      db.getCollection("deletion_holds")
          .updateOne(
              new Document("_id", id),
              new Document(
                  "$set",
                  new Document("liftRequestedBy", UUID.randomUUID())
                      .append("liftRequestedByName", "admin.b")
                      .append("liftRequestedAt", requested)
                      .append("liftEffectiveAt", Date.from(Instant.parse(effectiveAt)))));
      db.getCollection("retention_observations")
          .updateOne(
              new Document("_id", "run"),
              new Document(
                  "$set",
                  new Document(
                      "liftObservations." + id,
                      new Document("requestedAt", requested).append("firstSeenAt", requested))));
    });
  }

  /**
   * Stores a deletion record whose time has come.
   *
   * @param mandateNumber the mandate number
   */
  private static void expiredRecord(int mandateNumber) {
    asAdministrator(db ->
        db.getCollection("deletion_records")
            .insertOne(
                new Document("_id", UUID.randomUUID().toString())
                    .append("mandateNumber", mandateNumber)
                    .append("kind", "ERASED")
                    .append("rule", "X_PLUS_11")
                    .append("occurredAt", Date.from(Instant.parse("2037-01-02T02:30:00Z")))
                    .append("deleteFrom", "2041-01-01")));
  }

  /**
   * The state of the restore.
   *
   * @return the subdocument, or null without restore
   */
  private static Document restore() {
    Document state = find("retention_state", "state");
    return state == null ? null : state.get("restore", Document.class);
  }

  /**
   * The outcome of the last recorded run.
   *
   * @return the outcome
   */
  private static String lastRunOutcome() {
    String[] found = new String[1];
    asAdministrator(db ->
        found[0] =
            db.getCollection("retention_runs")
                .find()
                .sort(new Document("startedAt", -1))
                .first()
                .getString("outcome"));
    return found[0];
  }
}
