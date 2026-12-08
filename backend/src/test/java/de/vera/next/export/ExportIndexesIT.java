package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import de.vera.next.identity.IdentityIntegrationTest;
import de.vera.next.support.MongoTestSupport;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Indexes of {@code exports} (tasks.md T016; 005 data-model.md: exports.status, exports.removeAt):
 * at most one running export in the instance, removal of the documents by TTL.
 */
class ExportIndexesIT extends IdentityIntegrationTest {

  /** Starts without exports. */
  @BeforeEach
  void emptyDatabase() {
    MongoTestSupport.resetDatabase();
  }

  /** A second running export is refused by the database. */
  @Test
  @DisplayName("höchstens ein laufender Export, beliebig viele fertige")
  void oneRunningExport() {
    MongoCollection<Document> exports = mongo.getCollection("exports");
    exports.insertOne(new Document("_id", "x-1").append("status", "RUNNING"));
    exports.insertOne(new Document("_id", "x-2").append("status", "READY"));
    exports.insertOne(new Document("_id", "x-3").append("status", "READY"));

    assertThatThrownBy(
            () -> exports.insertOne(new Document("_id", "x-4").append("status", "RUNNING")))
        .isInstanceOf(MongoWriteException.class);
  }

  /** The documents are removed by TTL at {@code removeAt}. */
  @Test
  @DisplayName("TTL-Index auf removeAt")
  void ttlOnRemoveAt() {
    List<Document> indexes = mongo.getCollection("exports").listIndexes().into(new ArrayList<>());

    assertThat(indexes)
        .anySatisfy(index -> {
          assertThat(index.get("key", Document.class)).containsEntry("removeAt", 1);
          assertThat(index.get("expireAfterSeconds", Number.class).longValue()).isZero();
        });
  }
}
