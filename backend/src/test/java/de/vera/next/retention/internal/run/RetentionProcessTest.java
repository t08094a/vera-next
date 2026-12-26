package de.vera.next.retention.internal.run;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoDatabase;
import de.vera.next.VeraApplication;
import de.vera.next.mandate.internal.RetentionTestMandates;
import de.vera.next.protection.DataProtector;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.TestClock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base of the tests of the retention run: the context of the retention process with the database
 * role {@code veraRetention}, a test clock and test data written as administrator (feature 004).
 */
@SpringBootTest(
    classes = VeraApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = {
      "vera.retention.process=true",
      "vera.retention.command=STATUS",
      "vera.archiving.enabled=false",
      "vera.registration-expiry.enabled=false",
      "vera.identity.migrations.enabled=false",
      "vera.retention.pause=PT0S"
    })
@Import(IdentityTestSupport.class)
abstract class RetentionProcessTest {

  @Autowired protected TestClock clock;
  @Autowired protected RetentionRun run;
  @Autowired protected DataProtector protector;

  /**
   * Connects as the retention user.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerRetentionConnection(registry);
  }

  /** Starts from an empty database with the guard document. */
  @BeforeEach
  void emptyDatabase() {
    MongoTestSupport.resetDatabase();
    asAdministrator(db ->
        db.getCollection("retention_state")
            .insertOne(new Document("_id", "guard").append("seq", 0L)));
  }

  /**
   * Sets the clock to a time in Europe/Berlin.
   *
   * @param time the local time
   */
  protected void at(LocalDateTime time) {
    clock.setBerlinTime(time);
  }

  /**
   * Works on the database as administrator.
   *
   * @param work the work
   */
  protected static void asAdministrator(Consumer<MongoDatabase> work) {
    try (MongoClient admin = MongoTestSupport.openAdministratorClientWithUuids()) {
      work.accept(admin.getDatabase(MongoTestSupport.DATABASE));
    }
  }

  /**
   * Stores an archived mandate with two change log entries.
   *
   * @param id the ID
   * @param number the mandate number
   * @param endsOn end of the contract
   */
  protected void archived(String id, int number, String endsOn) {
    Document mandate =
        mandate(id, number, "ARCHIVED")
            .append("termination", new Document("kind", "ORDINARY").append("endsOn", endsOn));
    mandate.putAll(RetentionTestMandates.encryptedContent(protector, id));
    asAdministrator(db -> {
      db.getCollection("mandates").insertOne(mandate);
      db.getCollection("change_log")
          .insertMany(
              java.util.List.of(
                  new Document("_id", UUID.randomUUID()).append("subjectId", id),
                  RetentionTestMandates.changeLogEntry(
                      protector,
                      mandate,
                      java.util.Map.of(
                          "policyholder.contact.phone",
                          java.util.List.of("089 1", RetentionTestMandates.PHONE),
                          "policyholder.lastName",
                          java.util.List.of("Alt", RetentionTestMandates.NAME)))));
    });
  }

  /**
   * Stores an erroneous or objected mandate, deleted at the given time, with its change log.
   *
   * @param id the ID
   * @param number the mandate number
   * @param deletedAt the deletion
   */
  protected static void deleted(String id, int number, String deletedAt) {
    asAdministrator(db -> {
      db.getCollection("mandates")
          .insertOne(
              new Document("_id", id)
                  .append("mandateNumber", number)
                  .append("ownerId", UUID.randomUUID())
                  .append("status", "DELETED")
                  .append("version", 2L)
                  .append("creationRequestId", UUID.randomUUID())
                  .append("deletedAt", Date.from(Instant.parse(deletedAt))));
      changeLog(db, id);
    });
  }

  /**
   * Stores a deletion hold directly.
   *
   * @param id {@code INSTANCE} or {@code M-<number>}
   */
  protected static void hold(String id) {
    Document hold =
        new Document("_id", id)
            .append("scope", id.equals("INSTANCE") ? "INSTANCE" : "MANDATE")
            .append("reasonKind", "TAX_AUDIT")
            .append("note", "Pruefung")
            .append("setBy", UUID.randomUUID())
            .append("setByName", "admin.a")
            .append("setAt", Date.from(Instant.parse("2040-01-01T10:00:00Z")));
    if (id.startsWith("M-")) {
      hold.append("mandateNumber", Integer.valueOf(id.substring(2)));
    }
    asAdministrator(db -> db.getCollection("deletion_holds").insertOne(hold));
  }

  /**
   * Reads one document as administrator.
   *
   * @param collection the collection
   * @param id the ID
   * @return the document, or null
   */
  protected static Document find(String collection, String id) {
    Document[] found = new Document[1];
    asAdministrator(
        db -> found[0] = db.getCollection(collection).find(new Document("_id", id)).first());
    return found[0];
  }

  /**
   * Counts documents as administrator.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the count
   */
  protected static long count(String collection, Document filter) {
    long[] found = new long[1];
    asAdministrator(db -> found[0] = db.getCollection(collection).countDocuments(filter));
    return found[0];
  }

  /**
   * Marks the first approval as executed, so later runs need an approval only above 100 mandates.
   */
  protected static void firstApprovalDone() {
    asAdministrator(db ->
        db.getCollection("retention_observations")
            .insertOne(
                new Document("_id", "run")
                    .append("firstApprovalAt", Date.from(Instant.parse("2030-01-02T02:30:00Z")))));
  }

  /**
   * A mandate document with content and key.
   *
   * @param id the ID
   * @param number the number
   * @param status the status
   * @return the document
   */
  private static Document mandate(String id, int number, String status) {
    return new Document("_id", id)
        .append("mandateNumber", number)
        .append("ownerId", UUID.randomUUID())
        .append("status", status)
        .append("dataKey", new org.bson.types.Binary(new byte[] {1, 2, 3}))
        .append("version", 5L)
        .append("creationRequestId", UUID.randomUUID())
        .append("createdAt", Date.from(Instant.parse("2020-01-01T10:00:00Z")))
        .append("updatedAt", Date.from(Instant.parse("2030-01-01T10:00:00Z")))
        .append("content", new org.bson.types.Binary(new byte[] {4, 5, 6}))
        .append("documentsHandedOverOn", "2020-02-01");
  }

  /**
   * Two change log entries of a mandate.
   *
   * @param db the database
   * @param id the mandate
   */
  private static void changeLog(MongoDatabase db, String id) {
    db.getCollection("change_log")
        .insertMany(
            java.util.List.of(
                new Document("_id", UUID.randomUUID()).append("subjectId", id),
                new Document("_id", UUID.randomUUID()).append("subjectId", id)));
  }
}
