package de.vera.next.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.shared.UserId;
import de.vera.next.support.MongoTestSupport;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/** Integration test of the security events (tasks.md T022, FR-037, FR-045, research R17). */
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import(ApplicationConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class SecurityEventLogIT {

  private static final Instant NOW = Instant.parse("2026-11-29T09:30:00Z");

  /** Fields allowed by data-model.md: security_events. */
  private static final Set<String> ALLOWED_FIELDS =
      Set.of(
          "_id",
          "occurredAt",
          "type",
          "userId",
          "sourceAddress",
          "correlationId",
          "subjectIds",
          "factor");

  @Autowired private SecurityEventLog events;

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

  /** An event recorded inside a failing business transaction is kept (FR-037). */
  @Test
  @DisplayName("Ereignis übersteht das Zurückrollen der fachlichen Transaktion")
  void survivesRollback() {
    SecurityEvent event = event(SecurityEventType.ACCESS_DENIED, List.of());

    assertThatThrownBy(() ->
            transactions.executeWithoutResult(status -> {
              events.record(event);
              throw new IllegalStateException("simulated failure");
            }))
        .isInstanceOf(IllegalStateException.class);

    assertThat(mongo.getCollection("security_events").countDocuments()).isEqualTo(1);
  }

  /** Only the fields of the data model are stored. */
  @Test
  @DisplayName("gespeichert werden nur die Felder des Datenmodells")
  void storesOnlyDataModelFields() {
    UserId user = UserId.random();
    events.record(
        new SecurityEvent(
            NOW,
            SecurityEventType.LOGIN_SUCCEEDED,
            user,
            "203.0.113.7",
            "corr-1",
            List.of(),
            SecurityFactor.PASSKEY));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(ALLOWED_FIELDS).containsAll(stored.keySet());
    assertThat(stored.getString("type")).isEqualTo("LOGIN_SUCCEEDED");
    assertThat(stored.get("userId")).isEqualTo(user.value());
    assertThat(stored.getString("factor")).isEqualTo("PASSKEY");
    assertThat(stored.getString("sourceAddress")).isEqualTo("203.0.113.7");
    assertThat(stored.get("occurredAt", Date.class).toInstant()).isEqualTo(NOW);
  }

  /** Read accesses name the shown mandates (FR-045). */
  @Test
  @DisplayName("Lesezugriff mit den IDs der ausgegebenen Mandate")
  void recordsReadAccessWithMandateIds() {
    events.record(event(SecurityEventType.MANDATE_LIST_READ, List.of("m-1", "m-2")));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getList("subjectIds", String.class)).containsExactly("m-1", "m-2");
  }

  /** Unknown user and empty lists are left out instead of being stored as empty values. */
  @Test
  @DisplayName("unbekannter Benutzer und leere Listen werden weggelassen")
  void omitsUnknownValues() {
    events.record(
        new SecurityEvent(
            NOW, SecurityEventType.LOGIN_FAILED, null, null, "corr-2", List.of(), null));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.keySet()).doesNotContain("userId", "sourceAddress", "subjectIds", "factor");
  }

  /**
   * Each event is also written as a structured log line for the separate log system (R17).
   *
   * @param output captured console output
   */
  @Test
  @DisplayName("zusätzlich strukturierte Logzeile")
  void writesStructuredLogLine(CapturedOutput output) {
    events.record(event(SecurityEventType.LOGIN_THROTTLED, List.of()));

    assertThat(output.getAll()).contains("security_event").contains("LOGIN_THROTTLED");
  }

  /** The event type list is complete (data-model.md: security_events.type). */
  @Test
  @DisplayName("alle Ereignistypen des Datenmodells")
  void hasAllTypesOfTheDataModel() {
    assertThat(SecurityEventType.values())
        .extracting(Enum::name)
        .containsExactlyInAnyOrder(
            "LOGIN_PASSWORD_ACCEPTED",
            "LOGIN_SUCCEEDED",
            "LOGIN_FAILED",
            "LOGIN_THROTTLED",
            "LOGIN_CONCURRENT_ATTEMPT",
            "INITIAL_SETUP_COMPLETED",
            "REAUTHENTICATED",
            "RECOVERY_CODE_USED",
            "RECOVERY_CODES_REGENERATED",
            "PASSWORD_CHANGED",
            "PASSKEY_ADDED",
            "PASSKEY_REMOVED",
            "SESSIONS_TERMINATED",
            "SESSION_REVOKED",
            "LOGOUT",
            "ACCESS_DENIED",
            "MANDATE_NOT_ACCESSIBLE",
            "ARCHIVED_CHANGE_REJECTED",
            "DELETION_REJECTED",
            "INPUT_REJECTED",
            "USAGE_LIMIT_EXCEEDED",
            "MANDATE_LIST_READ",
            "MANDATE_READ",
            "KEY_MAINTENANCE_PERFORMED");
    assertThat(SecurityFactor.values())
        .extracting(Enum::name)
        .containsExactly("PASSWORD", "PASSKEY", "RECOVERY_CODE");
  }

  /**
   * Builds an event of a known user.
   *
   * @param type the type
   * @param subjects affected mandate IDs
   * @return the event
   */
  private static SecurityEvent event(SecurityEventType type, List<String> subjects) {
    return new SecurityEvent(NOW, type, UserId.random(), "203.0.113.7", "corr", subjects, null);
  }
}
