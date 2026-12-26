package de.vera.next.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.shared.UserId;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Integration test of the change log (tasks.md T021, FR-033, FR-034, FR-036, SC-006, R20).
 *
 * <p>Runs against MongoDB as replica set with the restricted application role and the real {@link
 * DataProtector}.
 */
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import(ApplicationConfiguration.class)
class ChangeLogIT {

  private static final Instant NOW = Instant.parse("2026-11-29T09:30:00Z");

  @Autowired private ChangeLog changeLog;

  @Autowired private DataProtector protector;

  @Autowired private MongoTemplate mongo;

  @Autowired private TransactionTemplate transactions;

  private final UserId user = UserId.random();

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Starts each test from an empty database. */
  @BeforeEach
  void emptyDatabase() {
    MongoTestSupport.resetDatabase();
  }

  /** Writing outside a transaction is a programming error (FR-034). */
  @Test
  @DisplayName("Eintrag nur innerhalb einer laufenden Transaktion")
  void requiresTransaction() {
    ChangeRecord record = created(protector.newDataKey());

    assertThatThrownBy(() -> changeLog.record(record))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThat(mongo.getCollection("change_log").countDocuments()).isZero();
  }

  /** Change and entry are stored together or not at all (FR-034). */
  @Test
  @DisplayName("Rollback verwirft Änderung und Eintrag gemeinsam")
  void rollbackDiscardsChangeAndEntry() {
    ChangeRecord record = created(protector.newDataKey());

    assertThatThrownBy(() ->
            transactions.executeWithoutResult(status -> {
              mongo.getCollection("mandates").insertOne(new Document("_id", "m-1"));
              changeLog.record(record);
              throw new IllegalStateException("simulated failure after the entry");
            }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(mongo.getCollection("mandates").countDocuments()).isZero();
    assertThat(mongo.getCollection("change_log").countDocuments()).isZero();
  }

  /** Values are stored encrypted with the mandate's data key, field names in clear text. */
  @Test
  @DisplayName("Werte mit dem Datenschlüssel verschlüsselt, Feldnamen unverschlüsselt")
  void storesValuesEncryptedAndFieldsInClear() {
    WrappedDataKey key = protector.newDataKey();
    ChangeRecord record =
        new ChangeRecord(
            ChangeActor.user(user),
            "MANDATE",
            "m-1",
            ChangeAction.UPDATED,
            List.of(
                new FieldChange(
                    "bankAccount.iban", "DE02120300000000202051", "DE89370400440532013000"),
                new FieldChange("totalSumNew", "10000.00", "12000.00")),
            key,
            Map.of(),
            NOW);

    transactions.executeWithoutResult(status -> changeLog.record(record));

    Document stored = mongo.getCollection("change_log").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getString("subjectType")).isEqualTo("MANDATE");
    assertThat(stored.getString("subjectId")).isEqualTo("m-1");
    assertThat(stored.getString("action")).isEqualTo("UPDATED");
    assertThat(stored.get("actorId")).isEqualTo(user.value());
    assertThat(stored.getList("fields", String.class))
        .containsExactly("bankAccount.iban", "totalSumNew");
    assertThat(stored.toJson()).doesNotContain("DE02120300000000202051").doesNotContain("12000.00");
    byte[] ciphertext = stored.get("changes", Binary.class).getData();
    String values =
        new String(
            protector.decrypt(
                ciphertext,
                key,
                new ProtectionContext("change_log", stored.get("_id", UUID.class).toString())),
            UTF_8);
    assertThat(values).contains("DE02120300000000202051").contains("12000.00");
    assertThat(stored.containsKey("details")).isFalse();
  }

  /** Without the data key the values are unreadable (FR-067, R20). */
  @Test
  @DisplayName("ohne Datenschlüssel sind die Werte unlesbar")
  void valuesUnreadableWithoutDataKey() {
    transactions.executeWithoutResult(status -> changeLog.record(created(protector.newDataKey())));

    Document stored = mongo.getCollection("change_log").find().first();
    assertThat(stored).isNotNull();
    byte[] ciphertext = stored.get("changes", Binary.class).getData();
    ProtectionContext context =
        new ProtectionContext("change_log", stored.get("_id", UUID.class).toString());

    assertThatThrownBy(() -> protector.decrypt(ciphertext, protector.newDataKey(), context))
        .isInstanceOf(de.vera.next.protection.DataProtectionException.class);
  }

  /** The automatic archiving is recorded with the actor "system", i.e. without user. */
  @Test
  @DisplayName("Archivierung durch das System ohne Benutzer")
  void systemArchivingHasNoActor() {
    ChangeRecord record =
        new ChangeRecord(
            ChangeActor.system(),
            "MANDATE",
            "m-1",
            ChangeAction.ARCHIVED,
            List.of(new FieldChange("status", "ACTIVE", "ARCHIVED")),
            protector.newDataKey(),
            Map.of(),
            NOW);

    transactions.executeWithoutResult(status -> changeLog.record(record));

    Document stored = mongo.getCollection("change_log").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.get("actorId")).isNull();
  }

  /** Only the automatic archiving may be recorded without user. */
  @Test
  @DisplayName("nur die Archivierung darf ohne Benutzer protokolliert werden")
  void systemActorOnlyForArchiving() {
    assertThatThrownBy(() ->
            new ChangeRecord(
                ChangeActor.system(),
                "MANDATE",
                "m-1",
                ChangeAction.UPDATED,
                List.of(new FieldChange("status", "ACTIVE", "ARCHIVED")),
                protector.newDataKey(),
                Map.of(),
                NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** An objection keeps handover and receipt date as unencrypted details, but no values. */
  @Test
  @DisplayName("Widerspruch mit Details, ohne Werte")
  void objectionHasDetailsAndNoValues() {
    ChangeRecord record =
        new ChangeRecord(
            ChangeActor.user(user),
            "MANDATE",
            "m-1",
            ChangeAction.OBJECTED,
            List.of(new FieldChange("policyholder.lastName", null, null)),
            null,
            Map.of("documentsHandedOverOn", "2026-11-20", "receivedOn", "2026-11-28"),
            NOW);

    transactions.executeWithoutResult(status -> changeLog.record(record));

    Document stored = mongo.getCollection("change_log").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.get("details", Document.class))
        .containsEntry("documentsHandedOverOn", "2026-11-20")
        .containsEntry("receivedOn", "2026-11-28");
    assertThat(stored.getList("fields", String.class)).containsExactly("policyholder.lastName");
    assertThat(stored.containsKey("changes")).isFalse();
  }

  /** Details are reserved for objections. */
  @Test
  @DisplayName("Details nur beim Widerspruch")
  void detailsOnlyForObjection() {
    assertThatThrownBy(() ->
            new ChangeRecord(
                ChangeActor.user(user),
                "MANDATE",
                "m-1",
                ChangeAction.UPDATED,
                List.of(new FieldChange("validFrom", "2026-01-01", "2026-02-01")),
                protector.newDataKey(),
                Map.of("receivedOn", "2026-11-28"),
                NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** Deletion and objection record field names only (FR-067). */
  @Test
  @DisplayName("Löschung und Widerspruch ohne Werte")
  void deletionAndObjectionCarryNoValues() {
    for (ChangeAction action : List.of(ChangeAction.DELETED, ChangeAction.OBJECTED)) {
      assertThatThrownBy(() ->
              new ChangeRecord(
                  ChangeActor.user(user),
                  "MANDATE",
                  "m-1",
                  action,
                  List.of(new FieldChange("policyholder.lastName", "Muster", null)),
                  protector.newDataKey(),
                  Map.of(),
                  NOW))
          .as(action.name())
          .isInstanceOf(IllegalArgumentException.class);
    }
  }

  /** Values need the data key of the mandate. */
  @Test
  @DisplayName("Werte nur mit Datenschlüssel")
  void valuesNeedDataKey() {
    assertThatThrownBy(() ->
            new ChangeRecord(
                ChangeActor.user(user),
                "MANDATE",
                "m-1",
                ChangeAction.CREATED,
                List.of(new FieldChange("validFrom", null, "2026-01-01")),
                null,
                Map.of(),
                NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /** A field change never shows its values in logs (research R11). */
  @Test
  @DisplayName("FieldChange.toString() ohne Werte")
  void fieldChangeHidesValues() {
    FieldChange change =
        new FieldChange("bankAccount.iban", "DE02120300000000202051", "DE89370400440532013000");

    assertThat(change.toString())
        .contains("bankAccount.iban")
        .doesNotContain("DE02120300000000202051")
        .doesNotContain("DE89370400440532013000");
  }

  /**
   * Builds the entry of a creation with all values.
   *
   * @param key data key of the mandate
   * @return the record
   */
  private ChangeRecord created(WrappedDataKey key) {
    return new ChangeRecord(
        ChangeActor.user(user),
        "MANDATE",
        "m-1",
        ChangeAction.CREATED,
        List.of(
            new FieldChange("policyholder.lastName", null, "Muster"),
            new FieldChange("validFrom", null, "2026-01-01")),
        key,
        Map.of(),
        NOW);
  }
}
