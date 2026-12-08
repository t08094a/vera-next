package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The retention run lets a requested lifting take effect (tasks.md T041, T048; spec 004 FR-011, US2
 * scenario 3; research R10; plan T-L4): only after {@code liftEffectiveAt} and after it has itself
 * seen the request for 7 days, so a time written by the web application cannot shorten the period.
 */
class HoldLiftRunIT extends RetentionProcessTest {

  /** A mandate due for erasure in 2041, under a hold, after the first approval. */
  @BeforeEach
  void heldMandate() {
    firstApprovalDone();
    archived("m-1", 12345, "2030-06-30");
    hold("M-12345");
  }

  /**
   * Before 7 days of own observation nothing happens; afterwards the hold and its note are gone,
   * the event is recorded and the due erasure is caught up in the same run.
   */
  @Test
  @DisplayName("nach 7 Tagen eigener Beobachtung: Sperre entfernt, Löschung nachgeholt")
  void liftTakesEffectAfterSevenDays() {
    requestLift("M-12345", "2041-03-01T08:00:00Z", "2041-03-08T08:00:00Z");
    at(LocalDateTime.of(2041, 3, 1, 10, 0));

    RunResult first = run.execute();

    assertThat(first.holdsLifted()).isZero();
    assertThat(first.deferredByHold()).isEqualTo(1);
    assertThat(find("deletion_holds", "M-12345")).isNotNull();
    assertThat(find("mandates", "m-1")).containsKey("content");
    assertThat(observation("M-12345"))
        .containsEntry("firstSeenAt", Date.from(Instant.parse("2041-03-01T09:00:00Z")));

    at(LocalDateTime.of(2041, 3, 8, 9, 59));
    assertThat(run.execute().holdsLifted()).isZero();
    assertThat(find("deletion_holds", "M-12345")).isNotNull();

    at(LocalDateTime.of(2041, 3, 8, 10, 0));
    RunResult lifted = run.execute();

    assertThat(lifted.holdsLifted()).isEqualTo(1);
    assertThat(lifted.erased()).isEqualTo(1);
    assertThat(find("deletion_holds", "M-12345")).isNull();
    assertThat(find("mandates", "m-1")).containsEntry("erased", true);
    assertThat(observation("M-12345")).isNull();
    assertThat(
            count(
                "security_events",
                new Document("type", "DELETION_HOLD_LIFTED")
                    .append("details.actor", "SYSTEM")
                    .append("details.scope", "MANDATE")
                    .append("details.mandateNumber", "12345")))
        .isEqualTo(1);
    asAdministrator(db ->
        assertThat(db.getCollection("security_events").find().into(new java.util.ArrayList<>()))
            .allSatisfy(event -> assertThat(event.toJson()).doesNotContain("Pruefung")));
  }

  /**
   * Times written by the web application in the past do not shorten the period: the run counts from
   * its own first observation (plan T-L4).
   */
  @Test
  @DisplayName("vorverlegtes liftEffectiveAt der Webanwendung ändert nichts")
  void forgedEffectiveDateIgnored() {
    requestLift("M-12345", "2030-01-01T08:00:00Z", "2030-01-08T08:00:00Z");
    at(LocalDateTime.of(2041, 3, 1, 10, 0));

    assertThat(run.execute().holdsLifted()).isZero();
    at(LocalDateTime.of(2041, 3, 5, 10, 0));
    assertThat(run.execute().holdsLifted()).isZero();
    assertThat(find("deletion_holds", "M-12345")).isNotNull();
    assertThat(find("mandates", "m-1")).containsKey("content");

    at(LocalDateTime.of(2041, 3, 8, 10, 0));
    assertThat(run.execute().holdsLifted()).isEqualTo(1);
  }

  /**
   * A revoked lifting is forgotten; a new request starts a new period even if no run saw the
   * revocation.
   */
  @Test
  @DisplayName("zurückgenommene oder neu angesetzte Aufhebung beginnt von vorn")
  void revokedLiftStartsAgain() {
    requestLift("M-12345", "2041-03-01T08:00:00Z", "2041-03-08T08:00:00Z");
    at(LocalDateTime.of(2041, 3, 1, 10, 0));
    run.execute();

    revokeLift("M-12345");
    at(LocalDateTime.of(2041, 3, 2, 10, 0));
    run.execute();
    assertThat(observation("M-12345")).isNull();

    requestLift("M-12345", "2041-03-03T08:00:00Z", "2041-03-10T08:00:00Z");
    at(LocalDateTime.of(2041, 3, 3, 10, 0));
    run.execute();
    revokeLift("M-12345");
    requestLift("M-12345", "2041-03-06T08:00:00Z", "2041-03-13T08:00:00Z");

    at(LocalDateTime.of(2041, 3, 11, 10, 0));
    assertThat(run.execute().holdsLifted()).as("neue Aufhebung erst jetzt gesehen").isZero();
    at(LocalDateTime.of(2041, 3, 18, 10, 0));
    assertThat(run.execute().holdsLifted()).isEqualTo(1);
  }

  /**
   * Writes a requested lifting as the web application does.
   *
   * @param id the hold
   * @param requestedAt the request
   * @param effectiveAt the claimed effective time
   */
  private static void requestLift(String id, String requestedAt, String effectiveAt) {
    asAdministrator(db ->
        db.getCollection("deletion_holds")
            .updateOne(
                new Document("_id", id),
                new Document(
                    "$set",
                    new Document("liftRequestedBy", java.util.UUID.randomUUID())
                        .append("liftRequestedByName", "admin.b")
                        .append("liftRequestedAt", Date.from(Instant.parse(requestedAt)))
                        .append("liftEffectiveAt", Date.from(Instant.parse(effectiveAt))))));
  }

  /**
   * Removes a requested lifting as the web application does.
   *
   * @param id the hold
   */
  private static void revokeLift(String id) {
    asAdministrator(db ->
        db.getCollection("deletion_holds")
            .updateOne(
                new Document("_id", id),
                new Document(
                    "$unset",
                    new Document("liftRequestedBy", "")
                        .append("liftRequestedByName", "")
                        .append("liftRequestedAt", "")
                        .append("liftEffectiveAt", ""))));
  }

  /**
   * The observation of the run for one hold.
   *
   * @param id the hold
   * @return the observation, or null
   */
  private static Document observation(String id) {
    Document run = find("retention_observations", "run");
    if (run == null) {
      return null;
    }
    Document observations = run.get("liftObservations", Document.class);
    return observations == null ? null : observations.get(id, Document.class);
  }
}
