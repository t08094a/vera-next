package de.vera.next.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.shared.UserId;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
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
          "factor",
          "details",
          "expiresAt");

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

  /** Events of the office name notice, mandate and action, never contents (046 FR-016, FR-018). */
  @Test
  @DisplayName("046: Ereignisse der Geschäftsstelle nur mit Kennungen und Aktion")
  void recordsOfficeEvents() {
    for (SecurityEventType type :
        List.of(
            SecurityEventType.OFFICE_NOTICES_READ,
            SecurityEventType.OFFICE_NOTICE_READ,
            SecurityEventType.OFFICE_CERTIFICATE_READ,
            SecurityEventType.OFFICE_NOTICE_CHANGED,
            SecurityEventType.OFFICE_QUERIES_READ,
            SecurityEventType.OFFICE_QUERY_ANSWERED)) {
      events.record(
          new SecurityEvent(
              NOW,
              type,
              UserId.random(),
              "203.0.113.7",
              "corr-1",
              List.of("n-1", "m-1"),
              null,
              Map.of(SecurityEvent.DETAIL_ACTION, "QUERY_ASKED"),
              null));
      Document stored =
          mongo.getCollection("security_events").find(new Document("type", type.name())).first();
      assertThat(stored).isNotNull();
      assertThat(ALLOWED_FIELDS).containsAll(stored.keySet());
      assertThat(stored.getList("subjectIds", String.class)).containsExactly("n-1", "m-1");
    }
  }

  /** A check names method and result, never number, sum or code (047 FR-016, FR-019). */
  @Test
  @DisplayName("047: Prüfung mit Verfahren und Ergebnis")
  void recordsCertificateCheck() {
    events.record(
        new SecurityEvent(
            NOW,
            SecurityEventType.OFFICE_CERTIFICATE_CHECKED,
            UserId.random(),
            "203.0.113.7",
            "corr-1",
            List.of(),
            null,
            Map.of(SecurityEvent.DETAIL_KIND, "LEGACY", SecurityEvent.DETAIL_RESULT, "NOT_GENUINE"),
            null));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(ALLOWED_FIELDS).containsAll(stored.keySet());
    assertThat(stored.get("details", Document.class))
        .containsOnly(Map.entry("kind", "LEGACY"), Map.entry("result", "NOT_GENUINE"));
  }

  /** A list with a term is marked as such, without the term (028 FR-016). */
  @Test
  @DisplayName("028: gefilterte Liste nur mit scope=FILTERED und den IDs der Seite")
  void recordsFilteredListWithoutTerm() {
    events.record(
        new SecurityEvent(
            NOW,
            SecurityEventType.MANDATE_LIST_READ,
            UserId.random(),
            "203.0.113.7",
            "corr-1",
            List.of("m-1"),
            null,
            Map.of(SecurityEvent.DETAIL_SCOPE, "FILTERED"),
            null));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(ALLOWED_FIELDS).containsAll(stored.keySet());
    assertThat(stored.getList("subjectIds", String.class)).containsExactly("m-1");
    assertThat(stored.get("details", Document.class))
        .containsExactly(Map.entry(SecurityEvent.DETAIL_SCOPE, "FILTERED"));
  }

  /** A search names the mandates of its hits and nothing else (026 FR-015). */
  @Test
  @DisplayName("026: Suche mit den IDs der Mandate, ohne weiteren Inhalt")
  void recordsSearchWithMandateIdsOnly() {
    events.record(event(SecurityEventType.POSITION_SEARCHED, List.of("m-1")));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.getString("type")).isEqualTo("POSITION_SEARCHED");
    assertThat(stored.getList("subjectIds", String.class)).containsExactly("m-1");
    assertThat(stored.keySet()).doesNotContain("details");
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
   * Details and expiry are stored for events of feature 002 (data-model.md:
   * security_events.expiresAt, research R15).
   */
  @Test
  @DisplayName("Details und Ablauf werden gespeichert")
  void storesDetailsAndExpiry() {
    Instant expiry = NOW.plus(Duration.ofDays(31));
    events.record(
        new SecurityEvent(
            NOW,
            SecurityEventType.INVITATION_CODE_REJECTED,
            null,
            "203.0.113.9",
            "corr-3",
            List.of(),
            null,
            Map.of(SecurityEvent.DETAIL_COUNT, "17"),
            expiry));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.get("details", Document.class)).containsEntry("count", "17");
    assertThat(stored.get("expiresAt", Date.class).toInstant()).isEqualTo(expiry);
  }

  /** Events without expiry keep no field, so they stay for the 2 years of 001. */
  @Test
  @DisplayName("ohne Ablauf kein Feld expiresAt")
  void omitsExpiryByDefault() {
    events.record(event(SecurityEventType.ACCOUNT_APPROVED, List.of()));

    Document stored = mongo.getCollection("security_events").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.keySet()).doesNotContain("expiresAt", "details");
  }

  /** The database removes expired events through a TTL index on expiresAt (FR-024). */
  @Test
  @DisplayName("TTL-Index auf expiresAt")
  void hasTtlIndexOnExpiry() {
    List<Document> ttl = new ArrayList<>();
    mongo
        .getCollection("security_events")
        .listIndexes()
        .forEach(index -> {
          if (index.containsKey("expireAfterSeconds")
              && index.get("key", Document.class).containsKey("expiresAt")) {
            ttl.add(index);
          }
        });

    assertThat(ttl).hasSize(1);
    assertThat(ttl.get(0).get("expireAfterSeconds", Number.class).longValue()).isZero();
  }

  /** Details only take known keys and plain values, so no content can be stored (FR-021). */
  @Test
  @DisplayName("Details nur mit bekannten Schlüsseln und einfachen Werten")
  void refusesContentInDetails() {
    assertThatThrownBy(() -> detailEvent(Map.of("note", "Max Mustermann")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> detailEvent(Map.of(SecurityEvent.DETAIL_ROLE, "Max Mustermann")))
        .isInstanceOf(
            IllegalArgumentException
                .class); // Feature 004: a note of a deletion hold has no key, the new keys take
    // constants and numbers.
    assertThatThrownBy(() -> detailEvent(Map.of("note", "Außenprüfung")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> detailEvent(Map.of(SecurityEvent.DETAIL_REASON, "freier Text")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(
            detailEvent(
                    Map.of(
                        SecurityEvent.DETAIL_SCOPE, "MANDATE",
                        SecurityEvent.DETAIL_MANDATE_NUMBER, "12345",
                        SecurityEvent.DETAIL_ACTION, "HOLD_SET",
                        SecurityEvent.DETAIL_REASON, "HOLD_EXISTS"))
                .details())
        .hasSize(4);
  }

  /**
   * The days and counts of a contribution collection are plain numbers of fixed form (027 FR-012).
   */
  @Test
  @DisplayName("027: Bezugstag und Stichtag nur als yyyyMMdd, Anzahlen nur als Zahl")
  void takesDaysAndCountsOfTheCollection() {
    assertThat(
            detailEvent(
                    Map.of(
                        SecurityEvent.DETAIL_REFERENCE_DATE, "20261231",
                        SecurityEvent.DETAIL_CUTOFF_DATE, "20260228",
                        SecurityEvent.DETAIL_RAISED_COUNT, "0",
                        SecurityEvent.DETAIL_ARCHIVED_COUNT, "12"))
                .details())
        .hasSize(4);
    for (String key :
        List.of(SecurityEvent.DETAIL_REFERENCE_DATE, SecurityEvent.DETAIL_CUTOFF_DATE)) {
      for (String value : List.of("2026-12-31", "261231", "202612310", "HEUTE", "")) {
        assertThatThrownBy(() -> detailEvent(Map.of(key, value)))
            .isInstanceOf(IllegalArgumentException.class);
      }
    }
    for (String key :
        List.of(SecurityEvent.DETAIL_RAISED_COUNT, SecurityEvent.DETAIL_ARCHIVED_COUNT)) {
      for (String value : List.of("-1", "1.5", "VIELE", "")) {
        assertThatThrownBy(() -> detailEvent(Map.of(key, value)))
            .isInstanceOf(IllegalArgumentException.class);
      }
    }
  }

  /**
   * Builds an event with the given details.
   *
   * @param details the details
   * @return the event
   */
  private static SecurityEvent detailEvent(Map<String, String> details) {
    return new SecurityEvent(
        NOW, SecurityEventType.ROLE_GRANTED, null, null, null, List.of(), null, details, null);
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

  /** The event type list is complete (data-model.md: security_events.type; 003 data-model.md). */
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
            "POSITION_SEARCHED",
            "KEY_MAINTENANCE_PERFORMED",
            "INVITATION_CREATED",
            "INVITATION_REVOKED",
            "INVITATION_EXPIRED",
            "INVITATION_CODE_REJECTED",
            "INVITATION_THROTTLED",
            "INVITATION_INSTANCE_LIMIT_REACHED",
            "INVITATION_INSTANCE_LIMIT_ENDED",
            "INVITATION_ATTACK_REPORTABLE",
            "SETUP_CODE_CREATED",
            "ACCOUNT_REGISTERED",
            "ACCOUNT_APPROVED",
            "ACCOUNT_REJECTED",
            "ROLE_GRANTED",
            "ROLE_REVOKED",
            "ROLE_CHANGE_REJECTED",
            "ACCOUNT_LOCKED",
            "ACCOUNT_UNLOCKED",
            "RESET_CODE_CREATED",
            "RESET_CODE_REVOKED",
            "RESET_CODE_EXPIRED",
            "RESET_CODE_REJECTED",
            "RESET_CODE_THROTTLED",
            "RESET_COMPLETED",
            "LOGIN_REFUSED_LOCKED",
            "LOGIN_REFUSED_RESET_PENDING",
            "DELETION_HOLD_SET",
            "DELETION_HOLD_LIFT_REQUESTED",
            "DELETION_HOLD_LIFT_REVOKED",
            "DELETION_HOLD_LIFTED",
            "RETENTION_ACTION_REJECTED",
            "RETENTION_APPROVAL_REQUESTED",
            "RETENTION_APPROVED",
            "RETENTION_RUN_FAILED",
            "RETENTION_RUN_MISSED",
            "RETENTION_RESTRICTION_ENABLED",
            "RETENTION_RESTORE_STARTED",
            "RETENTION_HOLDS_CONFIRMED",
            "RETENTION_RESTORE_COMPLETED",
            "EXPORT_CREATED",
            "EXPORT_DOWNLOADED",
            "EXPORT_FAILED",
            "EXPORT_REJECTED",
            "ORGANISATION_CREATED",
            "ORGANISATION_CHANGED",
            "BANK_DIRECTORY_UPDATED",
            "BANK_DIRECTORY_REJECTED",
            "CONTRIBUTION_SETTINGS_CHANGED",
            "CREDITOR_CHANGE_CONFIRMED",
            "CONTRIBUTION_PREVIEWED",
            "CONTRIBUTION_FILE_CREATED",
            "CONTRIBUTION_REJECTED",
            "REFERENCE_VALUES_ADOPTED",
            "REFERENCE_VALUES_REJECTED",
            "DOCUMENT_INTEGRITY_FAILED",
            "TRUSTED_PERSON_BANK_ACCOUNT_CHANGED",
            "TRUSTED_PERSON_DETAILS_UNREADABLE",
            "LEGACY_IMPORT_PERFORMED",
            "LEGACY_IMPORT_REJECTED",
            "DRAFT_NOT_ACCESSIBLE",
            "POSITION_TEMPLATES_CHANGED",
            "ANNEX_TEXT_PUBLISHED",
            "OFFICE_NOTICES_READ",
            "OFFICE_NOTICE_READ",
            "OFFICE_CERTIFICATE_READ",
            "OFFICE_NOTICE_CHANGED",
            "OFFICE_QUERIES_READ",
            "OFFICE_QUERY_ANSWERED",
            "OFFICE_CERTIFICATE_CHECKED",
            "OTHER_POSITIONS_READ",
            "MANDATE_TRANSFERS_READ",
            "MANDATE_TRANSFER_CHANGED",
            "QUESTIONS_READ",
            "QUESTION_CHANGED");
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
