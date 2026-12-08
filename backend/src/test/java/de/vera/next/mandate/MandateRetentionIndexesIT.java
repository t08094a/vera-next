package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** New indexes of the mandates for feature 004 (tasks.md T011, data-model.md: mandates). */
class MandateRetentionIndexesIT extends MandateIntegrationTest {

  /** Indizes für Reste nach Löschzeitpunkt und für reduzierte Mandate bestehen. */
  @Test
  @DisplayName("Indizes für Reste nach Löschzeitpunkt und für reduzierte Mandate bestehen")
  void retentionIndexesExist() {
    List<Document> keys =
        mongo.getCollection("mandates").listIndexes().into(new java.util.ArrayList<>()).stream()
            .map(index -> index.get("key", Document.class))
            .toList();

    assertThat(keys)
        .contains(
            new Document("status", 1).append("deletedAt", 1),
            new Document("retention.reducedAt", 1),
            new Document("status", 1).append("termination.endsOn", 1));
  }
}
