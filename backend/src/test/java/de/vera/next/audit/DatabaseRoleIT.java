package de.vera.next.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.MongoCommandException;
import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import de.vera.next.support.MongoTestSupport;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Checks the database role of the application (tasks.md T023, FR-035, research R9, threat T11).
 *
 * <p>Even a programming error cannot change or delete change log entries and security events, or
 * delete mandates and accounts, because the database refuses it.
 */
class DatabaseRoleIT {

  /** MongoDB error code for missing privileges. */
  private static final int UNAUTHORIZED = 13;

  private static MongoClient client;

  private static MongoDatabase database;

  /** Connects as the application user. */
  @BeforeAll
  static void connect() {
    client = MongoClients.create(MongoTestSupport.applicationConnectionString());
    database = client.getDatabase(MongoTestSupport.DATABASE);
  }

  /** Closes the connection. */
  @AfterAll
  static void disconnect() {
    client.close();
  }

  /** Starts each test from an empty database. */
  @BeforeEach
  void emptyDatabase() {
    MongoTestSupport.resetDatabase();
  }

  /**
   * Change log and security events accept new entries and reads, nothing else.
   *
   * @param name the append-only collection
   */
  @ParameterizedTest
  @ValueSource(strings = {"change_log", "security_events"})
  @DisplayName("Protokolle: Einfügen und Lesen ja, Ändern und Löschen nein")
  void protocolsAreAppendOnly(String name) {
    MongoCollection<Document> collection = database.getCollection(name);
    collection.insertOne(new Document("_id", "e-1").append("value", "original"));

    assertThat(collection.find(new Document("_id", "e-1")).first()).isNotNull();
    assertUnauthorized(() ->
        collection.updateOne(
            new Document("_id", "e-1"), new Document("$set", new Document("value", "x"))));
    assertUnauthorized(() ->
        collection.replaceOne(
            new Document("_id", "e-1"), new Document("_id", "e-1").append("value", "x")));
    assertUnauthorized(() -> collection.deleteOne(new Document("_id", "e-1")));
    assertUnauthorized(collection::drop);
    assertThat(collection.find(new Document("_id", "e-1")).first().getString("value"))
        .isEqualTo("original");
  }

  /**
   * Mandates and accounts can be changed but never deleted.
   *
   * @param name the collection without delete right
   */
  @ParameterizedTest
  @ValueSource(strings = {"mandates", "accounts"})
  @DisplayName("Mandate und Konten: Ändern ja, Löschen nein")
  void mandatesAndAccountsCannotBeDeleted(String name) {
    MongoCollection<Document> collection = database.getCollection(name);
    collection.insertOne(new Document("_id", "d-1").append("value", "original"));
    collection.updateOne(
        new Document("_id", "d-1"), new Document("$set", new Document("value", "changed")));

    assertUnauthorized(() -> collection.deleteOne(new Document("_id", "d-1")));
    assertUnauthorized(() -> collection.deleteMany(new Document()));
    assertUnauthorized(collection::drop);
    assertThat(collection.countDocuments()).isEqualTo(1);
  }

  /** Collections outside the role cannot be used at all. */
  @Test
  @DisplayName("andere Sammlungen sind nicht zugänglich")
  void otherCollectionsAreClosed() {
    assertUnauthorized(() -> database.getCollection("unknown").insertOne(new Document("a", 1)));
  }

  /**
   * Asserts that the database refuses the operation for missing privileges.
   *
   * @param operation the operation
   */
  private static void assertUnauthorized(Runnable operation) {
    assertThatThrownBy(operation::run)
        .satisfiesAnyOf(
            error ->
                assertThat(error)
                    .isInstanceOfSatisfying(
                        MongoCommandException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(UNAUTHORIZED)),
            error ->
                assertThat(error)
                    .isInstanceOfSatisfying(
                        MongoWriteException.class,
                        e -> assertThat(e.getError().getCode()).isEqualTo(UNAUTHORIZED)));
  }
}
