package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Retention of terminations and their letters with the role {@code veraRetention} (030 tasks.md
 * T022; spec FR-030, FR-031, SC-006).
 */
class LetterRetentionIT extends RetentionProcessTest {

  /**
   * Stores an archived mandate with an earlier termination and two letters.
   *
   * @param id the ID
   * @param number the mandate number
   */
  private void archivedWithLetters(String id, int number) {
    archived(id, number, "2030-12-31");
    Document earlier =
        new Document("kind", "ORDINARY")
            .append("endsOn", "2029-12-31")
            .append("receivedOn", "2029-03-01")
            .append("end", "REVOKED")
            .append("revokedOn", "2029-04-01")
            .append("revocationLetter", reference("r"));
    asAdministrator(db -> {
      db.getCollection("mandates")
          .updateOne(
              new Document("_id", id),
              new Document(
                  "$set",
                  new Document("pastTerminations", List.of(earlier))
                      .append("termination.receivedOn", "2030-03-01")
                      .append("termination.letter", reference("t"))));
      db.getCollection("mandate_letters")
          .insertMany(
              List.of(
                  new Document("_id", id + "-r").append("mandateId", id),
                  new Document("_id", id + "-t").append("mandateId", id)));
    });
  }

  /**
   * A stored reference to a letter.
   *
   * @param letter the letter repeated as ID
   * @return the reference
   */
  private static Document reference(String letter) {
    return new Document("id", letter.repeat(22))
        .append("mediaType", "application/pdf")
        .append("bytes", 10)
        .append("storedAt", Date.from(Instant.parse("2030-03-02T10:00:00Z")));
  }

  /** The reduction keeps terminations and letters: they prove the end of the contract. */
  @Test
  @DisplayName("Kürzung ab X+4: Verlauf und Schreiben bleiben")
  void reductionKeeps() {
    firstApprovalDone();
    archivedWithLetters("m-1", 10001);
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    Document mandate = find("mandates", "m-1");
    assertThat(mandate.getList("pastTerminations", Document.class)).hasSize(1);
    assertThat(mandate.get("termination", Document.class)).containsKey("letter");
    assertThat(count("mandate_letters", new Document("mandateId", "m-1"))).isEqualTo(2);
  }

  /** The complete deletion removes everything of this mandate; a hold stops it. */
  @Test
  @DisplayName("Löschung ab X+11 entfernt Verlauf und alle Schreiben; Löschsperre hält sie auf")
  void erasureRemoves() {
    firstApprovalDone();
    archivedWithLetters("m-1", 10001);
    archivedWithLetters("m-2", 10002);
    hold("M-10002");
    at(LocalDateTime.of(2041, 1, 1, 2, 30));

    run.execute();

    assertThat(find("mandates", "m-1")).doesNotContainKeys("termination", "pastTerminations");
    assertThat(count("mandate_letters", new Document("mandateId", "m-1"))).isZero();
    assertThat(find("mandates", "m-2")).containsKeys("termination", "pastTerminations");
    assertThat(count("mandate_letters", new Document("mandateId", "m-2"))).isEqualTo(2);
  }
}
