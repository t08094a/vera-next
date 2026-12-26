package de.vera.next.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Module test of {@code audit} (tasks.md T026, constitution VII): the module alone, with {@link
 * DataProtector} of module {@code protection} replaced.
 */
@ApplicationModuleTest
@Import(ApplicationConfiguration.class)
class AuditModuleTest {

  private static final byte[] CIPHERTEXT = {7, 7, 7};

  @MockitoBean private DataProtector protector;

  @Autowired private ChangeLog changeLog;

  @Autowired private MongoTemplate mongo;

  @Autowired private TransactionTemplate transactions;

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

  /** Values leave the module only towards protection, and only the ciphertext is stored. */
  @Test
  @DisplayName("Werte gehen nur verschlüsselt in die Datenbank, Feldnamen unverschlüsselt")
  void passesValuesOnlyToProtection() {
    WrappedDataKey key = WrappedDataKey.of(new byte[] {1, 2, 3});
    when(protector.encrypt(any(), eq(key), any())).thenReturn(CIPHERTEXT);

    transactions.executeWithoutResult(status ->
        changeLog.record(
            new ChangeRecord(
                ChangeActor.user(UserId.random()),
                "MANDATE",
                "m-1",
                ChangeAction.CREATED,
                List.of(new FieldChange("policyholder.lastName", null, "MARKER-NAME")),
                key,
                Map.of(),
                Instant.parse("2026-11-29T09:30:00Z"))));

    Document stored = mongo.getCollection("change_log").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.get("changes", Binary.class).getData()).isEqualTo(CIPHERTEXT);
    assertThat(stored.getList("fields", String.class)).containsExactly("policyholder.lastName");
    assertThat(stored.toJson()).doesNotContain("MARKER-NAME");

    ArgumentCaptor<byte[]> plaintext = ArgumentCaptor.forClass(byte[].class);
    ArgumentCaptor<ProtectionContext> context = ArgumentCaptor.forClass(ProtectionContext.class);
    verify(protector).encrypt(plaintext.capture(), eq(key), context.capture());
    assertThat(new String(plaintext.getValue(), UTF_8)).contains("MARKER-NAME");
    assertThat(context.getValue())
        .isEqualTo(new ProtectionContext("change_log", stored.get("_id", UUID.class).toString()));
  }
}
