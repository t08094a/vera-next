package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * The retention run at the boundary days, with holds, approvals and deletion records (tasks.md T023
 * to T026, T028; spec 004 US1, US2 scenarios 1 and 2, FR-005, FR-005a, FR-008, FR-009, FR-012,
 * SC-001, SC-002, SC-004).
 */
class RetentionRunIT extends RetentionProcessTest {

  @Autowired private RetentionOperations operations;

  /** US1 scenarios 1 and 2: not on 31.12.2040, from 1.1.2041 in Europe/Berlin. */
  @Test
  @DisplayName(
      "Vertragsende 31.12.2030: am 31.12.2040 nur reduziert, am 1.1.2041 gelöscht mit Nachweis")
  void boundaryDays() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");

    at(LocalDateTime.of(2040, 12, 31, 23, 30));
    assertThat(run.execute().erased()).isZero();
    assertThat(find("mandates", "m-1")).containsKey("content").doesNotContainKey("erased");

    at(LocalDateTime.of(2041, 1, 1, 0, 30));
    RunResult result = run.execute();

    assertThat(result.outcome()).isEqualTo(RunResult.Outcome.SUCCEEDED);
    assertThat(result.erased()).isEqualTo(1);
    assertThat(find("mandates", "m-1")).containsEntry("erased", true);
    Document record =
        records().stream()
            .filter(found -> "ERASED".equals(found.getString("kind")))
            .findFirst()
            .orElseThrow();
    assertThat(record)
        .containsEntry("mandateNumber", 10001)
        .containsEntry("kind", "ERASED")
        .containsEntry("rule", "X_PLUS_11")
        .containsEntry("deleteFrom", "2045-01-01")
        .doesNotContainKeys("ownerId", "userId", "content");
  }

  /** US1 scenario 3 and 4: exclusion during the year; active mandates never. */
  @Test
  @DisplayName("Ausschluss im Jahr wie Kündigung zum Jahresende; aktive Mandate nie")
  void exclusionAndActive() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-06-15");
    asAdministrator(db ->
        db.getCollection("mandates")
            .insertOne(
                new Document("_id", "m-active")
                    .append("mandateNumber", 10002)
                    .append("status", "ACTIVE")
                    .append("ownerId", java.util.UUID.randomUUID())
                    .append("creationRequestId", java.util.UUID.randomUUID())
                    .append("version", 1L)
                    .append("termination", new Document("endsOn", "2020-12-31"))));

    at(LocalDateTime.of(2041, 1, 1, 0, 30));
    run.execute();

    assertThat(find("mandates", "m-1")).containsEntry("erased", true);
    assertThat(find("mandates", "m-active")).containsEntry("status", "ACTIVE");
    // Incomplete active mandate: the archiving job of the next application start would fail on it.
    asAdministrator(db -> db.getCollection("mandates").deleteOne(new Document("_id", "m-active")));
  }

  /**
   * US2 scenarios 1 and 2, FR-012: holds of the number or the instance keep mandate and residue.
   */
  @Test
  @DisplayName("Löschsperre für Nummer oder Instanz hält Mandat und Reste zurück")
  void holdsKeepEverything() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    deleted("m-2", 10002, "2036-05-01T10:00:00Z");
    hold("M-10001");
    at(LocalDateTime.of(2041, 1, 1, 0, 30));

    RunResult result = run.execute();

    assertThat(find("mandates", "m-1")).containsKey("content");
    assertThat(find("mandates", "m-2")).containsEntry("erased", true);
    assertThat(result.deferredByHold()).isEqualTo(1);

    deleted("m-3", 10003, "2036-05-01T10:00:00Z");
    hold("INSTANCE");
    run.execute();
    assertThat(find("mandates", "m-3")).doesNotContainKey("erased");
    assertThat(records()).hasSize(1);
  }

  /** FR-005a, US1 scenario 7: the first run waits for an approval and shows counts only. */
  @Test
  @DisplayName("erster Lauf wartet auf Freigabe; nach Freigabe genau die freigegebenen")
  void firstRunNeedsApproval() {
    archived("m-1", 10001, "2030-12-31");
    deleted("m-2", 10002, "2036-05-01T10:00:00Z");
    at(LocalDateTime.of(2041, 1, 1, 2, 30));

    assertThat(run.execute().outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    assertThat(find("mandates", "m-1")).containsKey("content");
    Document approval = approvals().getFirst();
    assertThat(approval.get("counts", Document.class))
        .containsEntry("mandates", 2)
        .containsEntry("erase", 1)
        .containsEntry("eraseResidue", 1)
        .containsEntry("reduce", 0)
        .containsEntry("restrict", 0);
    assertThat(approval).containsEntry("status", "PENDING").containsEntry("firstRun", true);
    assertThat(count("security_events", new Document("type", "RETENTION_APPROVAL_REQUESTED")))
        .isEqualTo(1);

    run.execute();
    assertThat(approvals()).hasSize(1);
    assertThat(count("security_events", new Document("type", "RETENTION_APPROVAL_REQUESTED")))
        .isEqualTo(1);

    archived("m-3", 10003, "2029-12-31");
    approve(approval.getString("_id"));
    RunResult result = run.execute();

    assertThat(result.erased()).as("freigegeben m-1, danach unter der Schwelle m-3").isEqualTo(2);
    assertThat(result.residuesErased()).isEqualTo(1);
    assertThat(find("retention_approvals", approval.getString("_id")))
        .containsEntry("status", "EXECUTED");
    assertThat(find("mandates", "m-3"))
        .as("nicht freigegeben, aber nach der ersten Freigabe unter 100")
        .containsEntry("erased", true);
    assertThat(find("retention_observations", "run")).containsKey("firstApprovalAt");
  }

  /**
   * An approval covers a mandate only with the rule it showed: if the mandate is due for a further
   * rule when the run comes, the approval does not erase it (code review of feature 004).
   */
  @Test
  @DisplayName("Freigabe gilt nur für die angezeigte Regel; neue Fälligkeit braucht neue Freigabe")
  void approvalCoversShownRuleOnly() {
    archived("m-1", 10001, "2029-06-30");
    at(LocalDateTime.of(2039, 12, 31, 2, 30));
    assertThat(run.execute().outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    Document approval = approvals().getFirst();
    assertThat(approval.get("counts", Document.class))
        .containsEntry("reduce", 1)
        .containsEntry("erase", 0);
    approve(approval.getString("_id"));

    at(LocalDateTime.of(2040, 1, 2, 2, 30));
    RunResult result = run.execute();

    assertThat(result.outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    assertThat(result.erased()).isZero();
    assertThat(find("mandates", "m-1")).containsKey("content").doesNotContainKey("erased");
    assertThat(find("retention_approvals", approval.getString("_id")))
        .containsEntry("status", "SUPERSEDED");
    assertThat(approvals())
        .filteredOn(a -> "PENDING".equals(a.getString("status")))
        .singleElement()
        .satisfies(a ->
            assertThat(a.get("counts", Document.class))
                .containsEntry("erase", 1)
                .containsEntry("reduce", 0));
    assertThat(find("retention_observations", "run")).isNull();
  }

  /** FR-005a: more than 100 due mandates wait again for an approval. */
  @Test
  @DisplayName("mehr als 100 fällige Mandate warten auf Freigabe, 100 nicht")
  void moreThanHundredNeedApproval() {
    firstApprovalDone();
    for (int i = 0; i < 100; i++) {
      archived("a-" + i, 20000 + i, "2030-12-31");
    }
    at(LocalDateTime.of(2041, 1, 1, 2, 30));
    assertThat(run.execute().erased()).isEqualTo(100);

    for (int i = 0; i < 101; i++) {
      archived("b-" + i, 30000 + i, "2030-12-31");
    }
    assertThat(run.execute().outcome()).isEqualTo(RunResult.Outcome.WAITING_FOR_APPROVAL);
    assertThat(approvals().getFirst().get("counts", Document.class)).containsEntry("mandates", 101);
  }

  /** FR-008: records go from 1.1. of the fourth following year, not under a hold. */
  @Test
  @DisplayName("Löschnachweise ab 1.1. des vierten Folgejahres entfernt, nicht bei Sperre")
  void recordsExpire() {
    firstApprovalDone();
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2030-12-31");
    at(LocalDateTime.of(2041, 1, 1, 2, 30));
    run.execute();
    hold("M-10002");

    at(LocalDateTime.of(2044, 12, 31, 23, 0));
    assertThat(run.execute().recordsExpired()).isZero();
    at(LocalDateTime.of(2045, 1, 1, 2, 30));
    assertThat(run.execute().recordsExpired()).isEqualTo(1);
    assertThat(records()).extracting(r -> r.get("mandateNumber")).containsExactly(10002);
  }

  /** FR-009, SC-004: the run record and the overview have no mandate numbers or notes. */
  @Test
  @DisplayName("Laufprotokoll und Übersicht ohne Mandatsnummern und Vermerke")
  void overviewWithoutNumbersOrNotes() {
    firstApprovalDone();
    archived("m-1", 12345, "2030-12-31");
    hold("M-54321");
    at(LocalDateTime.of(2041, 1, 1, 2, 30));
    run.execute();

    Document last = runs().getFirst();
    assertThat(last)
        .containsKeys("startedAt", "finishedAt", "outcome", "counts", "deferredByHold")
        .containsEntry("outcome", "SUCCEEDED");
    String status =
        operations.run(de.vera.next.retention.internal.RetentionCommand.Kind.STATUS).summary();
    assertThat(status)
        .contains("Letzter Lauf", "Löschsperre für die Instanz: nein", "TAX_AUDIT=1")
        .doesNotContain("12345", "54321", "Pruefung");
  }

  /**
   * Approves like the web application.
   *
   * @param id the approval
   */
  private static void approve(String id) {
    asAdministrator(db ->
        db.getCollection("retention_approvals")
            .updateOne(
                new Document("_id", id), new Document("$set", new Document("status", "APPROVED"))));
  }

  /**
   * All deletion records.
   *
   * @return the records
   */
  private static List<Document> records() {
    return all("deletion_records");
  }

  /**
   * All approvals.
   *
   * @return the approvals
   */
  private static List<Document> approvals() {
    return all("retention_approvals");
  }

  /**
   * All run records.
   *
   * @return the runs
   */
  private static List<Document> runs() {
    return all("retention_runs");
  }

  /**
   * All documents of a collection.
   *
   * @param collection the collection
   * @return the documents
   */
  private static List<Document> all(String collection) {
    List<Document> found = new java.util.ArrayList<>();
    asAdministrator(db -> db.getCollection(collection).find().into(found));
    return found;
  }
}
