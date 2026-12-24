package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.MongoWriteException;
import de.vera.next.mandate.MandateRetention;
import de.vera.next.mandate.internal.RetentionTestMandates;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Complete deletion of a mandate with the role {@code veraRetention} (tasks.md T022, spec 004
 * FR-006, FR-007, SC-003, research R6, plan T-L7).
 */
class EraseIT extends RetentionProcessTest {

  private static final Instant NOW = Instant.parse("2041-01-01T01:30:00Z");

  @Autowired private MandateRetention mandates;
  @Autowired private PlatformTransactionManager transactionManager;

  /** Tombstone with number and mark only; the change log of this mandate is removed. */
  @Test
  @DisplayName("Grabstein nur mit Nummer und Kennzeichen; Protokoll des Mandats entfernt")
  void eraseLeavesTombstone() {
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2030-12-31");
    Document first = RetentionTestMandates.closedVersion(protector, find("mandates", "m-1"));
    Document second = RetentionTestMandates.closedVersion(protector, find("mandates", "m-2"));
    asAdministrator(db -> {
      db.getCollection("mandate_versions").insertMany(List.of(first, second));
      // 021 FR-015: the stored PDF goes with the mandate.
      db.getCollection("mandate_version_documents")
          .insertOne(new Document("_id", "d-1").append("mandateId", "m-1").append("number", 1));
      // 025 FR-011: drafts go with the mandate.
      db.getCollection("mandate_drafts")
          .insertMany(
              List.of(
                  new Document("_id", "e-1")
                      .append("accountId", "a-1")
                      .append("targetKey", "MANDATE_EDIT/m-1/-")
                      .append("mandateId", "m-1"),
                  new Document("_id", "e-2")
                      .append("accountId", "a-1")
                      .append("targetKey", "MANDATE_EDIT/m-2/-")
                      .append("mandateId", "m-2")));
    });

    assertThat(inTransaction(() -> mandates.erase("m-1", 5L, NOW))).isTrue();
    assertThat(count("mandate_drafts", new Document("mandateId", "m-1"))).isZero();
    assertThat(count("mandate_drafts", new Document("mandateId", "m-2"))).isEqualTo(1);
    // 020 FR-014: the versions go with the mandate.
    assertThat(count("mandate_versions", new Document("mandateId", "m-1"))).isZero();
    assertThat(count("mandate_version_documents", new Document("mandateId", "m-1"))).isZero();
    assertThat(count("mandate_versions", new Document("mandateId", "m-2"))).isEqualTo(1);

    assertThat(find("mandates", "m-1"))
        .containsOnlyKeys(
            "_id", "mandateNumber", "status", "erased", "version", "creationRequestId")
        .containsEntry("status", "DELETED")
        .containsEntry("erased", true)
        .containsEntry("version", 6L);
    assertThat(count("change_log", new Document("subjectId", "m-1"))).isZero();
    assertThat(count("change_log", new Document("subjectId", "m-2"))).isEqualTo(2);
  }

  /** A changed mandate is left alone. */
  @Test
  @DisplayName("veraltete Version: nichts geändert")
  void staleVersion() {
    archived("m-1", 10001, "2030-12-31");

    assertThat(inTransaction(() -> mandates.erase("m-1", 4L, NOW))).isFalse();

    assertThat(find("mandates", "m-1")).containsKey("content");
    assertThat(count("change_log", new Document("subjectId", "m-1"))).isEqualTo(2);
  }

  /** All or nothing: a failure after removing the change log leaves the mandate complete. */
  @Test
  @DisplayName(
      "Abbruch nach dem Entfernen des Protokolls: Mandat und Protokoll bleiben vollständig")
  void failureRollsBack() {
    archived("m-1", 10001, "2030-12-31");

    assertThatThrownBy(() ->
            inTransaction(() -> {
              mandates.erase("m-1", 5L, NOW);
              throw new IllegalStateException("injected");
            }))
        .hasMessage("injected");

    assertThat(find("mandates", "m-1")).containsKeys("content", "dataKey", "ownerId");
    assertThat(count("change_log", new Document("subjectId", "m-1"))).isEqualTo(2);
  }

  /** The number of a tombstone stays taken (FR-007). */
  @Test
  @DisplayName("die Nummer eines Grabsteins bleibt belegt")
  void numberStaysTaken() {
    archived("m-1", 10001, "2030-12-31");
    inTransaction(() -> mandates.erase("m-1", 5L, NOW));

    assertThatThrownBy(() ->
            asAdministrator(db ->
                db.getCollection("mandates")
                    .insertOne(
                        new Document("_id", "m-new")
                            .append("mandateNumber", 10001)
                            .append("ownerId", UUID.randomUUID())
                            .append("creationRequestId", UUID.randomUUID()))))
        .isInstanceOf(MongoWriteException.class)
        .hasMessageContaining("duplicate key");
  }

  /** The residue of an erroneous mandate becomes a tombstone without deletion time. */
  @Test
  @DisplayName("Rest einer Fehlanlage wird zum Grabstein ohne Löschzeitpunkt")
  void residue() {
    deleted("m-3", 10003, "2036-05-01T10:00:00Z");

    assertThat(inTransaction(() -> mandates.eraseResidue("m-3", 2L, NOW))).isTrue();

    assertThat(find("mandates", "m-3"))
        .containsOnlyKeys(
            "_id", "mandateNumber", "status", "erased", "version", "creationRequestId");
    assertThat(count("change_log", new Document("subjectId", "m-3"))).isZero();
    assertThat(inTransaction(() -> mandates.eraseResidue("m-3", 3L, NOW))).isFalse();
  }

  /**
   * Runs a step in a transaction.
   *
   * @param step the step
   * @return its result
   */
  private Boolean inTransaction(java.util.function.Supplier<Boolean> step) {
    return new TransactionTemplate(transactionManager).execute(status -> step.get());
  }
}
