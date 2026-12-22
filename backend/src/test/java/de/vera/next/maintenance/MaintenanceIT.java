package de.vera.next.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.vera.next.mandate.MandateIntegrationSupport;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import de.vera.next.support.MongoTestSupport;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Tests of the maintenance procedures (tasks.md T110; FR-046, FR-055, FR-062).
 *
 * <p>The context runs with the database role {@code veraMaintenance}; with the application role the
 * re-encryption of the change log would fail, so the tests also show that the role is needed and
 * sufficient.
 */
@ExtendWith(OutputCaptureExtension.class)
class MaintenanceIT extends MandateIntegrationSupport {

  @Autowired private MaintenanceOperations operations;
  @Autowired private DataProtector protector;

  /**
   * Connects the context with the maintenance role.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void maintenanceDatabase(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerMaintenanceConnection(registry);
  }

  /** FR-055, FR-062: the sessions of one account end; others stay; its devices are forgotten. */
  @Test
  @DisplayName("Sitzungen eines Kontos beenden, andere bleiben, Geräte vergessen")
  void endsSessionsOfOneAccount() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson again = logInAgain(a);
    TrustedPerson b = loggedIn();

    String summary =
        operations.run(
            new MaintenanceCommand(MaintenanceCommand.Kind.SESSIONS_OF_USER, a.username()));

    assertThat(summary).isEqualTo("Beendete Sitzungen: 2");
    assertThat(get(a, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    assertThat(get(again, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    assertThat(get(b, "/api/mandates").getResponse().getStatus()).isEqualTo(200);
    assertThat(count("known_devices", new Document("userId", a.id().value()))).isZero();
    assertThat(count("known_devices", new Document("userId", b.id().value()))).isEqualTo(1);
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "SESSIONS_TERMINATED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.containsKey("userId")).isFalse();
  }

  /** FR-055: all sessions of all accounts end. */
  @Test
  @DisplayName("alle Sitzungen aller Konten beenden")
  void endsAllSessions() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();

    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ALL_SESSIONS, null));

    assertThat(get(a, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    assertThat(get(b, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    assertThat(count("sessions", new Document())).isZero();
    assertThat(count("known_devices", new Document())).isZero();
  }

  /** FR-046: new data keys, unchanged content and change log values, recorded. */
  @Test
  @DisplayName("Neuverschlüsselung: neue Datenschlüssel, Inhalte und Protokollwerte gleich")
  void reencrypts() throws Exception {
    TrustedPerson a = loggedIn();
    String first = createMandate(a);
    String second = createMandate(a, MandateTestData.withHandover("2026-11-20"));
    String deleted = createMandate(a);
    postJson(a, "/api/mandates/" + deleted + "/deletion", "{\"version\":0,\"confirmed\":true}");
    // 020/021: a closed version and its PDF are encrypted with the same data key.
    String closed = createMandate(a);
    closeVersion(a, closed);
    String versionsBefore = body(get(a, "/api/mandates/" + closed + "/versions"));
    byte[] pdfBefore =
        get(a, "/api/mandates/" + closed + "/versions/1/document")
            .getResponse()
            .getContentAsByteArray();
    Map<String, String> contentBefore = new HashMap<>();
    Map<String, WrappedDataKey> keysBefore = new HashMap<>();
    Map<String, byte[]> valuesBefore = new HashMap<>();
    for (String id : List.of(first, second)) {
      contentBefore.put(id, body(get(a, "/api/mandates/" + id)));
      Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
      assertThat(mandate).isNotNull();
      WrappedDataKey key = WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
      keysBefore.put(id, key);
      for (Document entry : entries(id)) {
        valuesBefore.put(entry.get("_id").toString(), decrypt(entry, key));
      }
    }

    String summary =
        operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.REENCRYPT, null));

    assertThat(summary).startsWith("Neu verschlüsselt: 3 Mandate, 4 Protokolleinträge");
    a = logInAgain(a);
    assertThat(body(get(a, "/api/mandates/" + closed + "/versions"))).isEqualTo(versionsBefore);
    assertThat(
            get(a, "/api/mandates/" + closed + "/versions/1/document")
                .getResponse()
                .getContentAsByteArray())
        .isEqualTo(pdfBefore);
    for (String id : List.of(first, second)) {
      Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
      assertThat(mandate).isNotNull();
      WrappedDataKey key = WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData());
      assertThat(key).isNotEqualTo(keysBefore.get(id));
      assertThat(mandate.get("version", Number.class).longValue()).isZero();
      assertThat(body(get(a, "/api/mandates/" + id))).isEqualTo(contentBefore.get(id));
      for (Document entry : entries(id)) {
        assertThat(decrypt(entry, key)).isEqualTo(valuesBefore.get(entry.get("_id").toString()));
      }
    }
    Document gone = mongo.getCollection("mandates").find(new Document("_id", deleted)).first();
    assertThat(gone).isNotNull();
    assertThat(gone.containsKey("dataKey")).isFalse();
    assertThat(count("security_events", new Document("type", "KEY_MAINTENANCE_PERFORMED")))
        .isEqualTo(1);
  }

  /**
   * The setup code is only given while no administrator exists; its value is only in the summary of
   * the tool, never in the log or the events (002 FR-026, research R3).
   *
   * @param output captured console output
   */
  @Test
  @DisplayName("Einrichtungscode nur ohne Administrator, Wert nur in der Ausgabe des Werkzeugs")
  void createsSetupCode(CapturedOutput output) throws Exception {
    String summary =
        operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.SETUP_CODE, null));

    String code =
        summary.replaceAll(".*([A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}).*", "$1");
    assertThat(code).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
    assertThat(output.getAll()).doesNotContain(code);
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "SETUP_CODE_CREATED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.toJson()).doesNotContain(code.replace("-", ""));
    assertThat(event.get("details", Document.class)).containsEntry("actor", "OPERATOR");

    TrustedPerson admin = loggedIn();
    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, admin.username()));
    assertThatThrownBy(
            () -> operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.SETUP_CODE, null)))
        .isInstanceOf(IllegalStateException.class);
  }

  /** The emergency path of the operator for the role of an administrator (002 FR-023, T063). */
  @Test
  @DisplayName("Notweg: Rolle Administrator vergeben und entziehen, letzter Administrator bleibt")
  void grantsAndRevokesAdministrator() throws Exception {
    TrustedPerson first = loggedIn();
    TrustedPerson second = loggedIn();

    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, first.username()));
    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, second.username()));
    String summary =
        operations.run(
            new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_REVOKE, second.username()));

    assertThat(summary).contains("entzogen");
    assertThat(count("security_events", new Document("type", "ROLE_GRANTED"))).isEqualTo(2);
    assertThat(count("security_events", new Document("type", "ROLE_REVOKED"))).isEqualTo(1);
    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_REVOKE, first.username())))
        .isInstanceOf(IllegalStateException.class);
  }

  /**
   * The operator locks with a note and without daily limit; the sessions end and the devices are
   * forgotten; the last capable administrator only with confirmation (003 FR-014, research R12).
   */
  @Test
  @DisplayName("Sperre durch den Betreiber, letzter Administrator nur mit Bestätigung")
  void locksAccounts() throws Exception {
    TrustedPerson person = loggedIn();
    TrustedPerson admin = loggedIn();
    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, admin.username()));
    long limitsBefore = count("usage_limits", new Document());

    String summary =
        operations.run(
            new MaintenanceCommand(
                MaintenanceCommand.Kind.LOCK, person.username(), "Verdacht", false));

    assertThat(summary).contains("gesperrt");
    assertThat(get(person, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    assertThat(count("known_devices", new Document("userId", person.id().value()))).isZero();
    Document account =
        mongo.getCollection("accounts").find(new Document("_id", person.id().value())).first();
    assertThat(account).isNotNull();
    assertThat(account.get("lock", Document.class))
        .containsEntry("lockedBy", "OPERATOR")
        .containsEntry("note", "Verdacht");
    Document event =
        mongo.getCollection("security_events").find(new Document("type", "ACCOUNT_LOCKED")).first();
    assertThat(event).isNotNull();
    assertThat(event.containsKey("userId")).isFalse();
    assertThat(event.get("details", Document.class)).containsEntry("actor", "OPERATOR");
    assertThat(event.toJson()).doesNotContain("Verdacht");
    assertThat(count("usage_limits", new Document())).isEqualTo(limitsBefore);

    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(
                    MaintenanceCommand.Kind.LOCK, person.username(), "Verdacht", false)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("bereits gesperrt");
    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(
                    MaintenanceCommand.Kind.LOCK, admin.username(), "letzter", false)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("--confirm-last-administrator");
    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(
                    MaintenanceCommand.Kind.LOCK, "unbekannt", "Verdacht", false)))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(
                    MaintenanceCommand.Kind.LOCK, admin.username(), "<script>", true)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(count("accounts", new Document("lock", new Document("$exists", true)))).isEqualTo(1);

    operations.run(
        new MaintenanceCommand(MaintenanceCommand.Kind.LOCK, admin.username(), "letzter", true));
    assertThat(count("accounts", new Document("lock", new Document("$exists", true)))).isEqualTo(2);
  }

  /**
   * The operator unlocks an account; it returns to its state before the lock, the event names the
   * operator (003 FR-009, FR-014).
   */
  @Test
  @DisplayName("unlock entsperrt als Betreiber")
  void unlocksAccounts() throws Exception {
    TrustedPerson person = loggedIn();
    operations.run(
        new MaintenanceCommand(MaintenanceCommand.Kind.LOCK, person.username(), "Verdacht", false));

    String summary =
        operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.UNLOCK, person.username()));

    assertThat(summary).contains("entsperrt");
    Document account =
        mongo.getCollection("accounts").find(new Document("_id", person.id().value())).first();
    assertThat(account).isNotNull();
    assertThat(account.containsKey("lock")).isFalse();
    assertThat(account.getString("status")).isEqualTo("ACTIVE");
    assertThat(account.getBoolean("unlockNoticePending")).isTrue();
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "ACCOUNT_UNLOCKED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.containsKey("userId")).isFalse();
    assertThat(event.get("details", Document.class)).containsEntry("actor", "OPERATOR");

    assertThatThrownBy(() ->
            operations.run(
                new MaintenanceCommand(MaintenanceCommand.Kind.UNLOCK, person.username())))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("nicht gesperrt");
    assertThatThrownBy(() ->
            operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.UNLOCK, "unbekannt")))
        .isInstanceOf(IllegalStateException.class);
  }

  /**
   * The operator creates reset codes, also for the only administrator and without a daily limit;
   * the value is only in the summary of the tool, never in the log or the events (003 FR-014,
   * research R12).
   *
   * @param output captured console output
   */
  @Test
  @DisplayName(
      "Rücksetzcode durch den Betreiber, auch für den einzigen Administrator, Wert nur in der Ausgabe")
  void createsResetCodes(CapturedOutput output) throws Exception {
    TrustedPerson admin = loggedIn();
    operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.ADMIN_GRANT, admin.username()));
    long limitsBefore = count("usage_limits", new Document());

    String summary =
        operations.run(
            new MaintenanceCommand(MaintenanceCommand.Kind.RESET_CODE, admin.username()));

    String code =
        summary.replaceAll(".*([A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}).*", "$1");
    assertThat(code).matches("[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}");
    assertThat(summary).contains("gültig bis");
    assertThat(output.getAll()).doesNotContain(code).doesNotContain(code.replace("-", ""));
    assertThat(get(admin, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
    Document account =
        mongo.getCollection("accounts").find(new Document("_id", admin.id().value())).first();
    assertThat(account).isNotNull();
    assertThat(account.getString("status")).isEqualTo("RESET_PENDING");
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "RESET_CODE_CREATED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.containsKey("userId")).isFalse();
    assertThat(event.get("details", Document.class)).containsEntry("actor", "OPERATOR");
    assertThat(event.toJson()).doesNotContain(code.replace("-", ""));

    for (int i = 0; i < 11; i++) {
      operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.RESET_CODE, admin.username()));
    }
    assertThat(count("usage_limits", new Document())).isEqualTo(limitsBefore);
    assertThat(count("invitations", new Document("kind", "RESET").append("status", "OPEN")))
        .isEqualTo(1);
    assertThatThrownBy(() ->
            operations.run(new MaintenanceCommand(MaintenanceCommand.Kind.RESET_CODE, "unbekannt")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Kein freigeschaltetes Konto");
  }

  /** The tool starts without web server, runs its command and exits with 0. */
  @Test
  @DisplayName("Werkzeug startet ohne Web-Server und endet mit 0")
  void startsWithoutWebServer() throws Exception {
    TrustedPerson a = loggedIn();
    Map<String, Object> properties =
        new HashMap<>(
            new MaintenanceCommand(MaintenanceCommand.Kind.ALL_SESSIONS, null).properties());
    properties.put("spring.mongodb.uri", maintenanceUri());

    ConfigurableApplicationContext tool = MaintenanceApplication.start(properties);
    int exitCode = SpringApplication.exit(tool);

    assertThat(exitCode).isZero();
    assertThat(get(a, "/api/mandates").getResponse().getStatus()).isEqualTo(401);
  }

  /**
   * The connection string of the maintenance role.
   *
   * @return the URI
   */
  private static String maintenanceUri() {
    List<String> uri = new ArrayList<>();
    MongoTestSupport.registerMaintenanceConnection(
        new DynamicPropertyRegistry() {
          @Override
          public void add(String name, java.util.function.Supplier<Object> valueSupplier) {
            uri.add(String.valueOf(valueSupplier.get()));
          }
        });
    return uri.get(0);
  }

  /**
   * The change log entries of a mandate with values.
   *
   * @param id the mandate
   * @return the entries
   */
  private List<Document> entries(String id) {
    return mongo
        .getCollection("change_log")
        .find(new Document("subjectId", id).append("changes", new Document("$exists", true)))
        .into(new ArrayList<>());
  }

  /**
   * Decrypts the values of a change log entry.
   *
   * @param entry the entry
   * @param key the data key
   * @return the plaintext
   */
  private byte[] decrypt(Document entry, WrappedDataKey key) {
    return protector.decrypt(
        entry.get("changes", Binary.class).getData(),
        key,
        new ProtectionContext("change_log", entry.get("_id").toString()));
  }
}
