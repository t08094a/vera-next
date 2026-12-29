package de.vera.next.retention.internal.run;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Retention of signed documents with the role {@code veraRetention} (044 tasks.md T021; spec
 * FR-040, FR-041, SC-005).
 */
class SignedDocumentRetentionIT extends RetentionProcessTest {

  private static final List<String> KINDS =
      List.of("CERTIFICATE", "SEPA_MANDATE", "RECEIPT", "CONSULTATION_RECORD", "OTHER");

  /**
   * Stores an archived mandate with one document of each kind.
   *
   * @param id the ID
   * @param number the mandate number
   */
  private void archivedWithDocuments(String id, int number) {
    archived(id, number, "2030-12-31");
    asAdministrator(db -> {
      db.getCollection("mandates")
          .updateOne(
              new Document("_id", id),
              new Document("$set", new Document("signedDocumentsRevision", KINDS.size())));
      db.getCollection("signed_documents")
          .insertMany(
              KINDS.stream()
                  .map(kind ->
                      new Document("_id", id + "-" + kind)
                          .append("mandateId", id)
                          .append("kind", kind))
                  .toList());
    });
  }

  /**
   * Counts the documents of a mandate.
   *
   * @param id the mandate
   * @return the count
   */
  private long documents(String id) {
    return count("signed_documents", new Document("mandateId", id));
  }

  /** The reduction removes the kinds without retention duty. */
  @Test
  @DisplayName("Kürzung ab X+4: nur Versicherungsschein und SEPA-Mandat bleiben; Sperre hält auf")
  void reductionByKind() {
    firstApprovalDone();
    archivedWithDocuments("m-1", 10001);
    archivedWithDocuments("m-2", 10002);
    hold("M-10002");
    at(LocalDateTime.of(2034, 1, 1, 2, 30));

    assertThat(run.execute().reduced()).isEqualTo(1);

    assertThat(documents("m-1")).isEqualTo(2);
    for (String kept : List.of("CERTIFICATE", "SEPA_MANDATE")) {
      assertThat(find("signed_documents", "m-1-" + kept)).isNotNull();
    }
    assertThat(documents("m-2")).isEqualTo(5);
  }

  /** The complete deletion removes everything of this mandate; a hold stops it. */
  @Test
  @DisplayName("Löschung ab X+11 entfernt alle Dokumente; Löschsperre hält sie auf")
  void erasureRemoves() {
    firstApprovalDone();
    archivedWithDocuments("m-1", 10001);
    archivedWithDocuments("m-2", 10002);
    hold("M-10002");
    at(LocalDateTime.of(2041, 1, 1, 2, 30));

    run.execute();

    assertThat(documents("m-1")).isZero();
    assertThat(find("mandates", "m-1")).doesNotContainKey("signedDocumentsRevision");
    assertThat(documents("m-2")).isEqualTo(5);
  }
}
