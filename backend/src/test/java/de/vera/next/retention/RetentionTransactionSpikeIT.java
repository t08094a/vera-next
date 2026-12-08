package de.vera.next.retention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.MongoException;
import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Risk test of feature 004 (tasks.md T004, research R5a, plan T-L2): the retention role can turn a
 * mandate into a tombstone, remove its change log and write a deletion record in one transaction,
 * and the guard document makes a deletion hold set concurrently by the application collide with
 * that transaction instead of slipping past it (write skew under snapshot isolation).
 */
class RetentionTransactionSpikeIT {

  private static final String MANDATE_ID = "m-spike";
  private static final int MANDATE_NUMBER = 12345;
  private static final String HOLD_ID = "M-" + MANDATE_NUMBER;
  private static final String GUARD = "guard";

  private static MongoClient retentionClient;
  private static MongoClient applicationClient;
  private static MongoDatabase asRetention;
  private static MongoDatabase asApplication;

  /** Connects once as the retention user and once as the application user. */
  @BeforeAll
  static void connect() {
    retentionClient = MongoClients.create(MongoTestSupport.retentionConnectionString());
    applicationClient = MongoClients.create(MongoTestSupport.applicationConnectionString());
    asRetention = retentionClient.getDatabase(MongoTestSupport.DATABASE);
    asApplication = applicationClient.getDatabase(MongoTestSupport.DATABASE);
  }

  /** Closes both connections. */
  @AfterAll
  static void disconnect() {
    retentionClient.close();
    applicationClient.close();
  }

  /** An archived mandate with two change log entries and the guard document. */
  @BeforeEach
  void archivedMandate() {
    MongoTestSupport.resetDatabase();
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      MongoDatabase database = admin.getDatabase(MongoTestSupport.DATABASE);
      database
          .getCollection("mandates")
          .insertOne(
              new Document("_id", MANDATE_ID)
                  .append("mandateNumber", MANDATE_NUMBER)
                  .append("status", "ARCHIVED")
                  .append("ownerId", "owner-1")
                  .append("content", "ciphertext")
                  .append("dataKey", "wrapped-key")
                  .append("version", 3L));
      database
          .getCollection("change_log")
          .insertMany(
              List.of(
                  new Document("_id", "c-1").append("subjectId", MANDATE_ID),
                  new Document("_id", "c-2").append("subjectId", MANDATE_ID)));
      database
          .getCollection("retention_state")
          .insertOne(new Document("_id", GUARD).append("seq", 0L));
    }
  }

  /** Grabstein, Protokoll entfernt und Löschnachweis in einer Transaktion. */
  @Test
  @DisplayName("Grabstein, Protokoll entfernt und Löschnachweis in einer Transaktion")
  void eraseInOneTransaction() {
    try (ClientSession session = retentionClient.startSession()) {
      session.withTransaction(() -> erase(session));
    }

    Document tombstone = asRetention.getCollection("mandates").find().first();
    assertThat(tombstone)
        .containsOnlyKeys("_id", "mandateNumber", "status", "erased", "version")
        .containsEntry("status", "DELETED")
        .containsEntry("erased", true);
    assertThat(asRetention.getCollection("change_log").countDocuments()).isZero();
    assertThat(asRetention.getCollection("deletion_records").countDocuments()).isEqualTo(1);
    assertThat(guardSequence()).isEqualTo(1L);
  }

  /** Sperre während einer offenen Löschung: Schreibkonflikt, danach sichtbar. */
  @Test
  @DisplayName("Sperre während einer offenen Löschung: Schreibkonflikt, danach sichtbar")
  void holdDuringErasureConflicts() {
    try (ClientSession deletion = retentionClient.startSession();
        ClientSession holding = applicationClient.startSession()) {
      deletion.startTransaction();
      assertThat(holdExists(deletion)).isFalse();
      incrementGuard(asRetention, deletion);

      holding.startTransaction();
      assertThatThrownBy(() -> setHold(holding))
          .isInstanceOfSatisfying(
              MongoException.class,
              e ->
                  assertThat(e.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL))
                      .isTrue());
      holding.abortTransaction();

      eraseWithoutGuard(deletion);
      deletion.commitTransaction();

      holding.startTransaction();
      setHold(holding);
      holding.commitTransaction();
    }
    assertThat(asApplication.getCollection("deletion_holds").countDocuments()).isEqualTo(1);
    assertThat(guardSequence()).isEqualTo(2L);
  }

  /** Sperre vor dem Abschluss der Löschung: Löschung scheitert und sieht die Sperre. */
  @Test
  @DisplayName("Sperre vor dem Abschluss der Löschung: Löschung scheitert und sieht die Sperre")
  void erasureAfterConcurrentHoldSeesIt() {
    try (ClientSession deletion = retentionClient.startSession();
        ClientSession holding = applicationClient.startSession()) {
      deletion.startTransaction();
      assertThat(holdExists(deletion)).isFalse();

      holding.startTransaction();
      setHold(holding);
      holding.commitTransaction();

      assertThatThrownBy(() -> incrementGuard(asRetention, deletion))
          .isInstanceOfSatisfying(
              MongoException.class,
              e ->
                  assertThat(e.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL))
                      .isTrue());
      deletion.abortTransaction();

      deletion.startTransaction();
      assertThat(holdExists(deletion)).isTrue();
      deletion.abortTransaction();
    }
    assertThat(asRetention.getCollection("mandates").find().first()).containsKey("content");
    assertThat(asRetention.getCollection("change_log").countDocuments()).isEqualTo(2);
  }

  /**
   * The complete erasure as the retention run performs it.
   *
   * @param session the session with an open transaction
   * @return nothing
   */
  private static Object erase(ClientSession session) {
    if (holdExists(session)) {
      return null;
    }
    incrementGuard(asRetention, session);
    eraseWithoutGuard(session);
    return null;
  }

  /**
   * Turns the mandate into a tombstone, removes its change log and writes the record.
   *
   * @param session the session with an open transaction
   */
  private static void eraseWithoutGuard(ClientSession session) {
    asRetention
        .getCollection("mandates")
        .updateOne(
            session,
            Filters.and(Filters.eq("_id", MANDATE_ID), Filters.eq("version", 3L)),
            Updates.combine(
                Updates.unset("ownerId"),
                Updates.unset("content"),
                Updates.unset("dataKey"),
                Updates.set("status", "DELETED"),
                Updates.set("erased", true),
                Updates.inc("version", 1L)));
    asRetention
        .getCollection("change_log")
        .deleteMany(session, Filters.eq("subjectId", MANDATE_ID));
    asRetention
        .getCollection("deletion_records")
        .insertOne(
            session,
            new Document("mandateNumber", MANDATE_NUMBER)
                .append("kind", "ERASED")
                .append("rule", "X_PLUS_11")
                .append("occurredAt", Instant.now()));
  }

  /**
   * Sets a deletion hold as the application does, including the guard.
   *
   * @param session the application session with an open transaction
   */
  private static void setHold(ClientSession session) {
    asApplication
        .getCollection("deletion_holds")
        .insertOne(session, new Document("_id", HOLD_ID).append("scope", "MANDATE"));
    incrementGuard(asApplication, session);
  }

  /**
   * Increments the guard sequence.
   *
   * @param database the database as the acting user
   * @param session the session with an open transaction
   */
  private static void incrementGuard(MongoDatabase database, ClientSession session) {
    database
        .getCollection("retention_state")
        .updateOne(session, Filters.eq("_id", GUARD), Updates.inc("seq", 1L));
  }

  /**
   * Reads whether a hold for the mandate or the instance exists.
   *
   * @param session the retention session with an open transaction
   * @return whether a hold exists
   */
  private static boolean holdExists(ClientSession session) {
    return asRetention
            .getCollection("deletion_holds")
            .countDocuments(session, Filters.in("_id", HOLD_ID, "INSTANCE"))
        > 0;
  }

  /**
   * Reads the guard sequence.
   *
   * @return the current sequence
   */
  private static long guardSequence() {
    return asRetention
        .getCollection("retention_state")
        .find(Filters.eq("_id", GUARD))
        .first()
        .getLong("seq");
  }
}
