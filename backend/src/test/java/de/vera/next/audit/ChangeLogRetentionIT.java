package de.vera.next.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import de.vera.next.ApplicationConfiguration;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * Removing the values of fields without retention duty from the change log (tasks.md T050; spec 004
 * FR-003; data-model.md: change_log; research R5). Runs with the database role {@code
 * veraRetention}; the entries are written as database administrator, because that role may not
 * insert into the change log.
 */
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import(ApplicationConfiguration.class)
class ChangeLogRetentionIT {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final Set<String> NOT_MANDATORY =
      Set.of("policyholder.contact.phone", "internalNote", "documentsHandedOverOn");

  @Autowired private ChangeLogRetention retention;

  @Autowired private DataProtector protector;

  @Autowired private TransactionTemplate transactions;

  private WrappedDataKey key;

  /**
   * Connects the context as the retention user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerRetentionConnection(registry);
  }

  /** Starts each test from an empty database and a fresh data key. */
  @BeforeEach
  void emptyDatabase() {
    MongoTestSupport.resetDatabase();
    key = protector.newDataKey();
  }

  /**
   * Only changes of the given fields go; the rest is encrypted again with the same key; actor,
   * time, action and field names stay; an entry without remaining change loses its values.
   */
  @Test
  @DisplayName("nur Änderungen der übergebenen Felder entfernt, Rest neu verschlüsselt")
  void stripsOnlyGivenFields() {
    UUID mixed =
        insert(
            "m-1",
            List.of(
                change("policyholder.contact.phone", "089 1", "089 2"),
                change("bankAccount.iban", "DE02120300000000202051", "DE89370400440532013000")));
    UUID onlyNote = insert("m-1", List.of(change("internalNote", "alt", "neu")));
    UUID onlyMandatory = insert("m-1", List.of(change("validFrom", "2020-01-01", "2021-01-01")));
    UUID other = insert("m-2", List.of(change("internalNote", "fremd", "fremd neu")));
    byte[] untouched = ciphertext(onlyMandatory);
    byte[] otherBefore = ciphertext(other);

    Integer changed =
        transactions.execute(status -> retention.stripValues("m-1", NOT_MANDATORY::contains, key));

    assertThat(changed).isEqualTo(2);
    assertThat(values(mixed))
        .containsExactly(
            Map.of(
                "field",
                "bankAccount.iban",
                "oldValue",
                "DE02120300000000202051",
                "newValue",
                "DE89370400440532013000"));
    Document noteEntry = entry(onlyNote);
    assertThat(noteEntry).doesNotContainKey("changes");
    assertThat(noteEntry.getList("fields", String.class)).containsExactly("internalNote");
    assertThat(noteEntry)
        .containsEntry("action", "UPDATED")
        .containsKeys("occurredAt", "actorId", "subjectId");
    assertThat(entry(mixed).getList("fields", String.class))
        .containsExactly("policyholder.contact.phone", "bankAccount.iban");
    assertThat(ciphertext(onlyMandatory)).isEqualTo(untouched);
    assertThat(ciphertext(other)).isEqualTo(otherBefore);
    assertThat(new String(plaintext(mixed), UTF_8)).doesNotContain("089");
  }

  /** A second call changes nothing more. */
  @Test
  @DisplayName("wiederholter Aufruf ändert nichts mehr")
  void idempotent() {
    insert("m-1", List.of(change("internalNote", "alt", "neu")));
    transactions.execute(status -> retention.stripValues("m-1", NOT_MANDATORY::contains, key));

    Integer again =
        transactions.execute(status -> retention.stripValues("m-1", NOT_MANDATORY::contains, key));

    assertThat(again).isZero();
  }

  /** Only inside a running transaction (MANDATORY). */
  @Test
  @DisplayName("nur innerhalb einer laufenden Transaktion")
  void requiresTransaction() {
    UUID id = insert("m-1", List.of(change("internalNote", "alt", "neu")));

    assertThatThrownBy(() -> retention.stripValues("m-1", NOT_MANDATORY::contains, key))
        .isInstanceOf(IllegalTransactionStateException.class);
    assertThat(entry(id)).containsKey("changes");
  }

  /**
   * One change as stored.
   *
   * @param field the field path
   * @param oldValue the old value
   * @param newValue the new value
   * @return the change
   */
  private static Map<String, Object> change(String field, String oldValue, String newValue) {
    return Map.of("field", field, "oldValue", oldValue, "newValue", newValue);
  }

  /**
   * Inserts an entry with encrypted values as the change log does.
   *
   * @param subjectId the mandate
   * @param changes the changes
   * @return the entry ID
   */
  private UUID insert(String subjectId, List<Map<String, Object>> changes) {
    UUID id = UUID.randomUUID();
    byte[] ciphertext =
        protector.encrypt(
            JSON.writeValueAsBytes(changes),
            key,
            new ProtectionContext("change_log", id.toString()));
    Document entry =
        new Document("_id", id)
            .append("occurredAt", Date.from(Instant.parse("2030-05-01T10:00:00Z")))
            .append("subjectType", "MANDATE")
            .append("subjectId", subjectId)
            .append("action", "UPDATED")
            .append("fields", changes.stream().map(c -> (String) c.get("field")).toList())
            .append("actorId", UUID.randomUUID())
            .append("changes", new Binary(ciphertext));
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      collection(client).insertOne(entry);
    }
    return id;
  }

  /**
   * Reads an entry as database administrator.
   *
   * @param id the entry
   * @return the entry
   */
  private static Document entry(UUID id) {
    try (MongoClient client = MongoTestSupport.openAdministratorClientWithUuids()) {
      Document found = collection(client).find(new Document("_id", id)).first();
      assertThat(found).isNotNull();
      return found;
    }
  }

  /**
   * The stored ciphertext of an entry.
   *
   * @param id the entry
   * @return the ciphertext
   */
  private static byte[] ciphertext(UUID id) {
    return entry(id).get("changes", Binary.class).getData();
  }

  /**
   * The decrypted values of an entry.
   *
   * @param id the entry
   * @return the plaintext
   */
  private byte[] plaintext(UUID id) {
    return protector.decrypt(
        ciphertext(id), key, new ProtectionContext("change_log", id.toString()));
  }

  /**
   * The decrypted changes of an entry.
   *
   * @param id the entry
   * @return the changes
   */
  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> values(UUID id) {
    return JSON.readValue(plaintext(id), List.class);
  }

  /**
   * The change log collection.
   *
   * @param client the client
   * @return the collection
   */
  private static MongoCollection<Document> collection(MongoClient client) {
    return client.getDatabase(MongoTestSupport.DATABASE).getCollection("change_log");
  }
}
