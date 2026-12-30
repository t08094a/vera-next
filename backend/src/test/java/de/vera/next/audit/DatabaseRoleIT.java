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
 * Checks the database roles of the application and of the retention run (tasks.md T023, FR-035,
 * research R9, threat T11; feature 004: tasks.md T005, research R2, plan T-L1).
 *
 * <p>Even a programming error cannot change or delete change log entries and security events, or
 * delete mandates and accounts, because the database refuses it. Only the separate retention run
 * may remove mandates' change log entries, and it may not touch accounts or sessions.
 */
class DatabaseRoleIT {

  /** MongoDB error code for missing privileges. */
  private static final int UNAUTHORIZED = 13;

  private static MongoClient client;

  private static MongoDatabase database;

  private static MongoClient retentionClient;

  private static MongoDatabase asRetention;

  /** Connects as the application user. */
  @BeforeAll
  static void connect() {
    client = MongoClients.create(MongoTestSupport.applicationConnectionString());
    database = client.getDatabase(MongoTestSupport.DATABASE);
    retentionClient = MongoClients.create(MongoTestSupport.retentionConnectionString());
    asRetention = retentionClient.getDatabase(MongoTestSupport.DATABASE);
  }

  /** Closes the connection. */
  @AfterAll
  static void disconnect() {
    client.close();
    retentionClient.close();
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

  /** 004: Anwendung setzt Sperren, entfernt aber keine und schreibt keine Nachweise. */
  @Test
  @DisplayName("004: Anwendung setzt Sperren, entfernt aber keine und schreibt keine Nachweise")
  void applicationOnRetentionCollections() {
    MongoCollection<Document> holds = database.getCollection("deletion_holds");
    holds.insertOne(new Document("_id", "M-12345").append("note", "a"));
    holds.updateOne(
        new Document("_id", "M-12345"), new Document("$set", new Document("note", "b")));
    assertUnauthorized(() -> holds.deleteOne(new Document("_id", "M-12345")));

    MongoCollection<Document> state = database.getCollection("retention_state");
    state.insertOne(new Document("_id", "guard").append("seq", 0L));
    state.updateOne(new Document("_id", "guard"), new Document("$inc", new Document("seq", 1L)));
    assertUnauthorized(() -> state.deleteOne(new Document("_id", "guard")));

    seedAsAdministrator(
        "retention_approvals", new Document("_id", "a-1").append("status", "PENDING"));
    MongoCollection<Document> approvals = database.getCollection("retention_approvals");
    approvals.updateOne(
        new Document("_id", "a-1"), new Document("$set", new Document("status", "APPROVED")));
    assertUnauthorized(() -> approvals.insertOne(new Document("_id", "a-2")));
    assertUnauthorized(() -> approvals.deleteOne(new Document("_id", "a-1")));

    MongoCollection<Document> runs = database.getCollection("retention_runs");
    assertThat(runs.find().first()).isNull();
    assertUnauthorized(() -> runs.insertOne(new Document("_id", "r-1")));

    assertUnauthorized(() -> database.getCollection("deletion_records").find().first());
    assertUnauthorized(() -> database.getCollection("deletion_records").insertOne(new Document()));
    assertUnauthorized(() -> database.getCollection("retention_observations").find().first());
    assertUnauthorized(() ->
        database.getCollection("retention_observations").insertOne(new Document("_id", "run")));
  }

  /** 005: Anwendung legt Exporte an und ändert sie, entfernt aber keine (TTL entfernt sie). */
  @Test
  @DisplayName("005: Anwendung legt Exporte an und ändert sie, entfernt aber keine")
  void applicationOnExports() {
    MongoCollection<Document> exports = database.getCollection("exports");
    exports.insertOne(new Document("_id", "x-1").append("status", "RUNNING"));
    exports.updateOne(
        new Document("_id", "x-1"), new Document("$set", new Document("status", "READY")));
    assertThat(exports.find(new Document("_id", "x-1")).first()).containsEntry("status", "READY");
    assertUnauthorized(() -> exports.deleteOne(new Document("_id", "x-1")));
  }

  /** 006: the organisation is never removed; its history is append-only (research R11). */
  @Test
  @DisplayName("006: Organisation anlegen und ändern ja, entfernen nein; Verlauf nur anhängen")
  void applicationOnOrganisation() {
    MongoCollection<Document> organisation = database.getCollection("organisation");
    seedAsAdministrator("organisation_history", new Document("_id", "h-0"));
    MongoCollection<Document> history = database.getCollection("organisation_history");
    history.insertOne(new Document("_id", "h-1").append("action", "CREATED"));
    assertThat(history.find(new Document("_id", "h-1")).first()).isNotNull();
    assertUnauthorized(() ->
        history.updateOne(
            new Document("_id", "h-1"), new Document("$set", new Document("action", "X"))));
    assertUnauthorized(() -> history.deleteOne(new Document("_id", "h-1")));

    organisation.updateOne(
        new Document("_id", "organisation"), new Document("$inc", new Document("version", 1L)));
    assertUnauthorized(() -> organisation.deleteOne(new Document("_id", "organisation")));
    assertUnauthorized(organisation::drop);
    // Organisation and letterhead (021) of the test database.
    assertThat(organisation.countDocuments(new Document("_id", "organisation"))).isEqualTo(1);

    MongoCollection<Document> reviews = database.getCollection("organisation_reviews");
    reviews.updateOne(
        new Document("_id", "admin-1"),
        new Document("$max", new Document("version", 1L)),
        new com.mongodb.client.model.UpdateOptions().upsert(true));
    assertThat(reviews.countDocuments()).isEqualTo(1);
    assertUnauthorized(() -> reviews.deleteOne(new Document("_id", "admin-1")));
  }

  /** 007 R-20: notices are inserted and counted up, never removed; confirmations kept. */
  @Test
  @DisplayName("007 R-20: Hinweise anlegen und hochzählen ja, entfernen nein")
  void applicationOnBankDirectoryNotices() {
    MongoCollection<Document> notices = database.getCollection("bank_directory_notices");
    notices.insertOne(new Document("_id", "n-1").append("occurrences", 1));
    notices.updateOne(
        new Document("_id", "n-1"), new Document("$inc", new Document("occurrences", 1)));
    assertThat(notices.find(new Document("_id", "n-1")).first().getInteger("occurrences"))
        .isEqualTo(2);
    assertUnauthorized(() -> notices.deleteOne(new Document("_id", "n-1")));

    MongoCollection<Document> reviews = database.getCollection("bank_directory_reviews");
    reviews.updateOne(
        new Document("_id", "admin-1"),
        new Document(
            "$max", new Document("confirmedUpTo", java.util.Date.from(java.time.Instant.EPOCH))),
        new com.mongodb.client.model.UpdateOptions().upsert(true));
    assertThat(reviews.countDocuments()).isEqualTo(1);
    assertUnauthorized(() -> reviews.deleteOne(new Document("_id", "admin-1")));
  }

  /**
   * 020: closed versions of a mandate are inserted, read and removed with their mandate by the
   * application, but never changed; only the retention run changes (reduction) and removes them
   * (research R2, FR-006).
   */
  @Test
  @DisplayName("020: Versionen anlegen, lesen, mit dem Mandat löschen ja, ändern nein")
  void applicationOnMandateVersions() {
    MongoCollection<Document> versions = database.getCollection("mandate_versions");
    versions.insertOne(new Document("_id", "v-1").append("mandateId", "m-1").append("number", 1));
    assertThat(versions.find(new Document("_id", "v-1")).first()).isNotNull();
    assertUnauthorized(() ->
        versions.updateOne(
            new Document("_id", "v-1"), new Document("$set", new Document("number", 2))));
    assertUnauthorized(
        () -> versions.replaceOne(new Document("_id", "v-1"), new Document("_id", "v-1")));
    assertUnauthorized(versions::drop);

    MongoCollection<Document> asRun = asRetention.getCollection("mandate_versions");
    asRun.updateOne(
        new Document("_id", "v-1"), new Document("$set", new Document("reduced", true)));
    assertThat(versions.find(new Document("_id", "v-1")).first().getBoolean("reduced")).isTrue();

    versions.deleteOne(new Document("_id", "v-1"));
    assertThat(versions.countDocuments()).isZero();
  }

  /**
   * 021: the PDF of a closed version is inserted, read and removed with its mandate by the
   * application, never changed; the retention run may only remove it (research R3, FR-015).
   */
  @Test
  @DisplayName("021: Dokumente anlegen, lesen, mit dem Mandat löschen ja, ändern nein")
  void applicationOnVersionDocuments() {
    MongoCollection<Document> documents = database.getCollection("mandate_version_documents");
    documents.insertOne(new Document("_id", "d-1").append("mandateId", "m-1").append("number", 1));
    assertThat(documents.find(new Document("_id", "d-1")).first()).isNotNull();
    assertUnauthorized(() ->
        documents.updateOne(
            new Document("_id", "d-1"), new Document("$set", new Document("number", 2))));
    assertUnauthorized(
        () -> documents.replaceOne(new Document("_id", "d-1"), new Document("_id", "d-1")));
    MongoCollection<Document> asRun = asRetention.getCollection("mandate_version_documents");
    assertUnauthorized(() ->
        asRun.updateOne(
            new Document("_id", "d-1"), new Document("$set", new Document("number", 3))));
    asRun.deleteOne(new Document("_id", "d-1"));
    assertThat(documents.countDocuments()).isZero();
  }

  /**
   * 025: drafts are saved, changed and removed by the application; the retention run may only read
   * and remove them (research R1, R10).
   */
  @Test
  @DisplayName("025: Entwürfe ändern und löschen ja, Aufbewahrung nur lesen und löschen")
  void applicationOnDrafts() {
    MongoCollection<Document> drafts = database.getCollection("mandate_drafts");
    drafts.insertOne(new Document("_id", "d-1").append("mandateId", "m-1").append("state", "OPEN"));
    drafts.updateOne(
        new Document("_id", "d-1"), new Document("$set", new Document("state", "SAVED")));
    assertThat(drafts.find(new Document("_id", "d-1")).first()).containsEntry("state", "SAVED");
    MongoCollection<Document> asRun = asRetention.getCollection("mandate_drafts");
    assertUnauthorized(() ->
        asRun.updateOne(
            new Document("_id", "d-1"), new Document("$set", new Document("state", "OPEN"))));
    assertUnauthorized(() -> asRun.insertOne(new Document("_id", "d-2")));
    asRun.deleteOne(new Document("_id", "d-1"));
    assertThat(drafts.countDocuments()).isZero();
    drafts.insertOne(new Document("_id", "d-3"));
    drafts.deleteOne(new Document("_id", "d-3"));
    assertThat(drafts.countDocuments()).isZero();
  }

  /** 010: photos are inserted, replaced and removed by the application (research R2). */
  @Test
  @DisplayName("010: Fotos anlegen, ändern und entfernen ja")
  void applicationOnMandatePhotos() {
    MongoCollection<Document> photos = database.getCollection("mandate_photos");
    photos.insertOne(new Document("_id", "photo-1").append("mandateId", "m-1"));
    photos.updateOne(
        new Document("_id", "photo-1"), new Document("$set", new Document("bytes", 1)));
    assertThat(photos.find(new Document("_id", "photo-1")).first()).isNotNull();
    photos.deleteOne(new Document("_id", "photo-1"));
    assertThat(photos.countDocuments(new Document("_id", "photo-1"))).isZero();
  }

  /** 030: letters are stored, replaced with their reference, re-encrypted and removed. */
  @Test
  @DisplayName("030: Schreiben anlegen, ändern und entfernen ja")
  void applicationOnMandateLetters() {
    MongoCollection<Document> letters = database.getCollection("mandate_letters");
    letters.insertOne(new Document("_id", "letter-1").append("mandateId", "m-1"));
    letters.updateOne(
        new Document("_id", "letter-1"), new Document("$set", new Document("content", "x")));
    assertThat(letters.find(new Document("_id", "letter-1")).first()).isNotNull();
    letters.deleteOne(new Document("_id", "letter-1"));
    assertThat(letters.countDocuments(new Document("_id", "letter-1"))).isZero();
  }

  /** 044: signed documents are stored, re-encrypted and removed. */
  @Test
  @DisplayName("044: unterschriebene Dokumente anlegen, ändern und entfernen ja")
  void applicationOnSignedDocuments() {
    MongoCollection<Document> documents = database.getCollection("signed_documents");
    documents.insertOne(new Document("_id", "document-1").append("mandateId", "m-1"));
    documents.updateOne(
        new Document("_id", "document-1"), new Document("$set", new Document("content", "x")));
    assertThat(documents.find(new Document("_id", "document-1")).first()).isNotNull();
    documents.deleteOne(new Document("_id", "document-1"));
    assertThat(documents.countDocuments(new Document("_id", "document-1"))).isZero();
  }

  /**
   * 046: notices of the office and queries to a mandate are stored, changed and removed by the
   * application; the retention run only removes queries and knows no notices (046 data-model.md).
   */
  @Test
  @DisplayName("046: Meldungen und Rückfragen anlegen, ändern, entfernen; Löschlauf nur Rückfragen")
  void applicationOnOfficeNotices() {
    for (String name : java.util.List.of("office_notices", "mandate_queries")) {
      MongoCollection<Document> collection = database.getCollection(name);
      collection.insertOne(new Document("_id", "n-1").append("mandateId", "m-1"));
      collection.updateOne(
          new Document("_id", "n-1"), new Document("$set", new Document("status", "X")));
      assertThat(collection.find(new Document("_id", "n-1")).first()).containsEntry("status", "X");
      collection.deleteOne(new Document("_id", "n-1"));
      assertThat(collection.countDocuments()).isZero();
    }
    seedAsAdministrator("mandate_queries", new Document("_id", "q-1"));
    MongoCollection<Document> asRun = asRetention.getCollection("mandate_queries");
    assertThat(asRun.find().first()).isNotNull();
    assertUnauthorized(() -> asRun.insertOne(new Document("_id", "q-2")));
    assertUnauthorized(() ->
        asRun.updateOne(new Document("_id", "q-1"), new Document("$set", new Document("v", 1))));
    asRun.deleteOne(new Document("_id", "q-1"));
    assertUnauthorized(() -> asRetention.getCollection("office_notices").find().first());
  }

  /**
   * 049: transfers are stored and decided by the application, never removed (a TTL index does); the
   * retention run knows none (049 data-model.md).
   */
  @Test
  @DisplayName("049: Übergaben anlegen und ändern ja, entfernen nein; Löschlauf ohne Zugriff")
  void applicationOnMandateTransfers() {
    MongoCollection<Document> transfers = database.getCollection("mandate_transfers");
    transfers.insertOne(new Document("_id", "t-1").append("status", "OPEN"));
    transfers.updateOne(
        new Document("_id", "t-1"), new Document("$set", new Document("status", "REFUSED")));
    assertThat(transfers.find(new Document("_id", "t-1")).first())
        .containsEntry("status", "REFUSED");
    assertUnauthorized(() -> transfers.deleteOne(new Document("_id", "t-1")));
    assertUnauthorized(transfers::drop);
    assertUnauthorized(() -> asRetention.getCollection("mandate_transfers").find().first());
  }

  /**
   * 050: questions are asked, answered and removed with their mandate by the application; the
   * retention run knows none (050 data-model.md).
   */
  @Test
  @DisplayName("050: Fragen anlegen, ändern und entfernen ja; Löschlauf ohne Zugriff")
  void applicationOnOfficeQuestions() {
    MongoCollection<Document> questions = database.getCollection("office_questions");
    questions.insertOne(new Document("_id", "f-1").append("status", "WAITING"));
    questions.updateOne(
        new Document("_id", "f-1"), new Document("$set", new Document("status", "CLOSED")));
    assertThat(questions.find(new Document("_id", "f-1")).first())
        .containsEntry("status", "CLOSED");
    assertThat(questions.deleteOne(new Document("_id", "f-1")).getDeletedCount()).isEqualTo(1);
    assertUnauthorized(questions::drop);
    assertUnauthorized(() -> asRetention.getCollection("office_questions").find().first());
  }

  /** 037: templates are never removed, their history is append-only (data-model.md 037). */
  @Test
  @DisplayName("037: Vorlagen anlegen und ändern ja, entfernen nein; Verlauf nur anhängen")
  void applicationOnPositionTemplates() {
    MongoCollection<Document> templates = database.getCollection("position_templates");
    templates.insertOne(new Document("_id", "t-1").append("active", true));
    templates.updateOne(
        new Document("_id", "t-1"), new Document("$set", new Document("active", false)));
    assertThat(templates.find(new Document("_id", "t-1")).first()).containsEntry("active", false);
    assertUnauthorized(() -> templates.deleteOne(new Document("_id", "t-1")));
    assertUnauthorized(templates::drop);

    MongoCollection<Document> history = database.getCollection("position_template_history");
    history.insertOne(new Document("_id", "h-1").append("action", "CREATED"));
    assertThat(history.find(new Document("_id", "h-1")).first()).isNotNull();
    assertUnauthorized(() ->
        history.updateOne(
            new Document("_id", "h-1"), new Document("$set", new Document("action", "X"))));
    assertUnauthorized(() -> history.deleteOne(new Document("_id", "h-1")));
  }

  /** 048: proposals and assignments are changed and removed; the retention run knows neither. */
  @Test
  @DisplayName("048: Vorschläge und Zuordnungen anlegen, ändern, entfernen; Löschlauf nichts")
  void applicationOnProposalsAndAssignments() {
    for (String name : java.util.List.of("position_template_proposals", "position_assignments")) {
      MongoCollection<Document> collection = database.getCollection(name);
      collection.insertOne(new Document("_id", "p-1").append("templateId", "t-1"));
      collection.updateOne(
          new Document("_id", "p-1"), new Document("$set", new Document("templateId", "t-2")));
      assertThat(collection.find().first()).containsEntry("templateId", "t-2");
      collection.deleteOne(new Document("_id", "p-1"));
      assertThat(collection.countDocuments()).isZero();
      assertUnauthorized(() -> asRetention.getCollection(name).find().first());
    }
  }

  /** 041: published texts of the annexes can neither be changed nor removed (T-A4). */
  @Test
  @DisplayName("041: Fassungen der Anlagen nur anhängen")
  void applicationOnAnnexTexts() {
    MongoCollection<Document> texts = database.getCollection("annex_texts");
    texts.insertOne(new Document("_id", "RECEIPT:1").append("number", 1));
    assertThat(texts.find(new Document("_id", "RECEIPT:1")).first()).isNotNull();
    assertUnauthorized(() ->
        texts.updateOne(
            new Document("_id", "RECEIPT:1"), new Document("$set", new Document("number", 2))));
    assertUnauthorized(() -> texts.deleteOne(new Document("_id", "RECEIPT:1")));
    assertUnauthorized(texts::drop);
  }

  /** 014: reference values are inserted and replaced, never removed (research R10). */
  @Test
  @DisplayName("014: Referenzwerte anlegen und ersetzen ja, entfernen nein")
  void applicationOnReferenceValues() {
    for (String name :
        java.util.List.of("reference_yields", "reference_price_issues", "reference_status")) {
      MongoCollection<Document> collection = database.getCollection(name);
      collection.replaceOne(
          new Document("_id", "GRAIN"),
          new Document("_id", "GRAIN").append("value", 1),
          new com.mongodb.client.model.ReplaceOptions().upsert(true));
      collection.updateOne(
          new Document("_id", "GRAIN"), new Document("$set", new Document("value", 2)));
      assertThat(collection.find(new Document("_id", "GRAIN")).first().getInteger("value"))
          .isEqualTo(2);
      assertUnauthorized(() -> collection.deleteOne(new Document("_id", "GRAIN")));
    }
  }

  /** 009: settings are changed, never removed; history and runs are append-only (R6, R7). */
  @Test
  @DisplayName(
      "009: Beitragseinstellungen ändern ja, entfernen nein; Verlauf und Läufe nur anhängen")
  void applicationOnContribution() {
    MongoCollection<Document> settings = database.getCollection("contribution_settings");
    settings.insertOne(new Document("_id", "settings").append("version", 1L));
    settings.updateOne(
        new Document("_id", "settings"), new Document("$inc", new Document("version", 1L)));
    assertUnauthorized(() -> settings.deleteOne(new Document("_id", "settings")));

    for (String name : java.util.List.of("contribution_history", "contribution_runs")) {
      MongoCollection<Document> appendOnly = database.getCollection(name);
      appendOnly.insertOne(new Document("_id", name + "-1").append("count", 1));
      assertThat(appendOnly.find(new Document("_id", name + "-1")).first()).isNotNull();
      assertUnauthorized(() ->
          appendOnly.updateOne(
              new Document("_id", name + "-1"), new Document("$set", new Document("count", 2))));
      assertUnauthorized(() -> appendOnly.deleteOne(new Document("_id", name + "-1")));
    }

    MongoCollection<Document> reviews = database.getCollection("contribution_reviews");
    reviews.updateOne(
        new Document("_id", "person-1"),
        new Document("$max", new Document("version", 1L)),
        new com.mongodb.client.model.UpdateOptions().upsert(true));
    assertThat(reviews.countDocuments()).isEqualTo(1);
    assertUnauthorized(() -> reviews.deleteOne(new Document("_id", "person-1")));
  }

  /** 007: versions of the bank directory are inserted and removed, never changed (research R4). */
  @Test
  @DisplayName("007: Bankverzeichnis-Fassungen anlegen und entfernen ja, ändern nein")
  void applicationOnBankDirectoryVersions() {
    MongoCollection<Document> versions = database.getCollection("bank_directory_versions");
    versions.insertOne(new Document("_id", "a".repeat(64)).append("validFrom", "2026-12-07"));
    assertThat(versions.find(new Document("_id", "a".repeat(64))).first()).isNotNull();
    assertUnauthorized(() ->
        versions.updateOne(
            new Document("_id", "a".repeat(64)),
            new Document("$set", new Document("validFrom", "2027-03-08"))));
    assertUnauthorized(
        () -> versions.replaceOne(new Document("_id", "a".repeat(64)), new Document("x", 1)));
    versions.deleteOne(new Document("_id", "a".repeat(64)));
    assertThat(versions.countDocuments()).isZero();
  }

  /** 004: Löschlauf entfernt Protokoll, aber keine Mandate, Ereignisse oder Konten. */
  @Test
  @DisplayName("004: Löschlauf entfernt Protokoll, aber keine Mandate, Ereignisse oder Konten")
  void retentionRoleIsLimited() {
    seedAsAdministrator("mandates", new Document("_id", "m-1").append("content", "x"));
    seedAsAdministrator("change_log", new Document("_id", "c-1").append("subjectId", "m-1"));
    seedAsAdministrator("security_events", new Document("_id", "e-1"));
    seedAsAdministrator("sequences", new Document("_id", "mandateNumber").append("value", 10000));

    MongoCollection<Document> mandates = asRetention.getCollection("mandates");
    mandates.updateOne(
        new Document("_id", "m-1"), new Document("$unset", new Document("content", "")));
    assertUnauthorized(() -> mandates.deleteOne(new Document("_id", "m-1")));
    assertUnauthorized(() -> mandates.insertOne(new Document("_id", "m-2")));

    MongoCollection<Document> changeLog = asRetention.getCollection("change_log");
    changeLog.updateOne(new Document("_id", "c-1"), new Document("$set", new Document("v", 1)));
    changeLog.deleteOne(new Document("_id", "c-1"));

    MongoCollection<Document> events = asRetention.getCollection("security_events");
    events.insertOne(new Document("_id", "e-2"));
    assertUnauthorized(() -> events.deleteOne(new Document("_id", "e-1")));
    assertUnauthorized(() ->
        events.updateOne(new Document("_id", "e-1"), new Document("$set", new Document("v", 1))));

    MongoCollection<Document> sequences = asRetention.getCollection("sequences");
    assertThat(sequences.find().first()).isNotNull();
    assertUnauthorized(() ->
        sequences.updateOne(
            new Document("_id", "mandateNumber"), new Document("$inc", new Document("value", 1))));

    asRetention.getCollection("deletion_records").insertOne(new Document("_id", "d-1"));
    asRetention.getCollection("deletion_records").deleteOne(new Document("_id", "d-1"));
    asRetention.getCollection("retention_observations").insertOne(new Document("_id", "run"));
    asRetention.getCollection("retention_runs").insertOne(new Document("_id", "r-1"));
    asRetention.getCollection("retention_approvals").insertOne(new Document("_id", "a-1"));
    assertUnauthorized(() -> asRetention.getCollection("deletion_holds").insertOne(new Document()));

    for (String closed : new String[] {"accounts", "sessions", "passkeys", "invitations"}) {
      assertUnauthorized(() -> asRetention.getCollection(closed).find().first());
    }
  }

  /**
   * 023: the details of a trusted person are created and changed, never removed by the application
   * (research R2; data-model.md: trusted_person_details._id, .version).
   */
  @Test
  @DisplayName("023: Angaben der Vertrauensperson anlegen und ändern ja, entfernen nein")
  void applicationOnTrustedPersonDetails() {
    MongoCollection<Document> details = database.getCollection("trusted_person_details");
    details.insertOne(new Document("_id", "tp-1").append("version", 1L));
    details.updateOne(
        new Document("_id", "tp-1"), new Document("$inc", new Document("version", 1L)));
    assertThat(details.find(new Document("_id", "tp-1")).first())
        .extracting(found -> found.get("version"))
        .isEqualTo(2L);
    assertUnauthorized(() -> details.deleteOne(new Document("_id", "tp-1")));
    assertUnauthorized(details::drop);
  }

  /**
   * 036: the profiles for printing and PDF are created and changed, never removed by the
   * application (data-model.md).
   */
  @Test
  @DisplayName("036: Druck- und PDF-Profile anlegen und ändern ja, entfernen nein")
  void applicationOnOutputProfiles() {
    MongoCollection<Document> profiles = database.getCollection("trusted_person_output_profiles");
    profiles.insertOne(new Document("_id", "op-1").append("version", 1L));
    profiles.updateOne(
        new Document("_id", "op-1"), new Document("$inc", new Document("version", 1L)));
    assertThat(profiles.find(new Document("_id", "op-1")).first())
        .extracting(found -> found.get("version"))
        .isEqualTo(2L);
    assertUnauthorized(() -> profiles.deleteOne(new Document("_id", "op-1")));
    assertUnauthorized(profiles::drop);
  }

  /**
   * Inserts a document with administrator rights, as test setup.
   *
   * @param collection the collection
   * @param document the document
   */
  private static void seedAsAdministrator(String collection, Document document) {
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin.getDatabase(MongoTestSupport.DATABASE).getCollection(collection).insertOne(document);
    }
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
