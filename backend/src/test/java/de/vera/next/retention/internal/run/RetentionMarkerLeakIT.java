package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.RetentionTestMandates;
import de.vera.next.retention.internal.RetentionCommand;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Contents of mandates and the note of a hold never appear in what the retention process leaves
 * behind: security events, technical logs, the answers of {@code run} and {@code status}, the
 * records of the runs, the deletion records, observations and approvals (tasks.md T067; spec 004
 * SC-004, FR-009, FR-017; plan T-L10).
 */
@ExtendWith(OutputCaptureExtension.class)
class RetentionMarkerLeakIT extends RetentionProcessTest {

  /** Marker in the note of the hold. */
  private static final String NOTE_MARKER = "VermerkMarker7q";

  /** Contents of the test mandates (RetentionTestMandates). */
  private static final List<String> CONTENTS =
      List.of(
          RetentionTestMandates.NAME,
          RetentionTestMandates.IBAN,
          RetentionTestMandates.INTERNAL_NOTE,
          RetentionTestMandates.PHONE,
          "erika@example.org");

  @Autowired private RetentionOperations operations;

  /**
   * One run reduces, erases and defers a held mandate, then the operator reads the overview; no
   * content and no note is found anywhere.
   *
   * @param output the captured technical log of the test
   */
  @Test
  @DisplayName("Inhalte und Vermerk in keinem Ereignis, Log, Status, Lauf oder Löschnachweis")
  void contentsNowhere(CapturedOutput output) {
    archived("m-1", 10001, "2030-12-31");
    archived("m-2", 10002, "2038-06-30");
    archived("m-3", 10003, "2030-12-31");
    markedHold(10003);
    at(LocalDateTime.of(2042, 1, 2, 2, 30));
    List<String> outside = new ArrayList<>();

    outside.add(operations.run(RetentionCommand.Kind.RUN).summary());
    asAdministrator(db ->
        db.getCollection("retention_approvals")
            .updateMany(
                new Document("status", "PENDING"),
                new Document("$set", new Document("status", "APPROVED"))));
    at(LocalDateTime.of(2042, 1, 3, 2, 30));
    RetentionOperations.Outcome executed = operations.run(RetentionCommand.Kind.RUN);
    outside.add(executed.summary());
    outside.add(operations.run(RetentionCommand.Kind.STATUS).summary());

    assertThat(executed.summary()).contains("vollständig gelöscht 1");
    assertThat(count("deletion_records", new Document())).isEqualTo(2);
    for (String collection :
        List.of(
            "security_events",
            "retention_runs",
            "deletion_records",
            "retention_observations",
            "retention_approvals",
            "retention_state")) {
      asAdministrator(
          db -> db.getCollection(collection).find().forEach(doc -> outside.add(doc.toJson())));
    }
    outside.add(output.getAll());

    String everything = String.join("\n", outside);
    assertThat(everything).doesNotContain(NOTE_MARKER);
    for (String content : CONTENTS) {
      assertThat(everything).as(content).doesNotContain(content);
    }
  }

  /**
   * Stores a hold for a mandate number with the marker in its note.
   *
   * @param mandateNumber the number
   */
  private static void markedHold(int mandateNumber) {
    asAdministrator(db ->
        db.getCollection("deletion_holds")
            .insertOne(
                new Document("_id", "M-" + mandateNumber)
                    .append("scope", "MANDATE")
                    .append("mandateNumber", mandateNumber)
                    .append("reasonKind", "CLAIM")
                    .append("note", NOTE_MARKER)
                    .append("setBy", UUID.randomUUID())
                    .append("setByName", "admin.a")
                    .append("setAt", Date.from(Instant.parse("2041-06-01T10:00:00Z")))));
  }
}
