package de.vera.next.trustedperson;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.mongodb.client.MongoClient;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.MongoTestSupport;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The own details of a trusted person (023 US1, FR-001, FR-002, FR-004, FR-006, FR-009 to FR-011;
 * tasks.md T013; data-model.md: trusted_person_details.version, .complete, .content;
 * Änderungsprotokoll .changes, .Werte).
 */
@ExtendWith(OutputCaptureExtension.class)
@RecordApplicationEvents
class TrustedPersonDetailsIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String DETAILS = "/api/trusted-person/details";

  private static final String IBAN = "DE02120300000000202051";

  @Autowired private TrustedPersonContact contact;

  @Autowired private ApplicationEvents applicationEvents;

  /** Client with the rights of the database administrator, for damage behind the API. */
  private static MongoClient adminClient;

  /** Opens the client of the database administrator. */
  @BeforeAll
  static void openClient() {
    adminClient = MongoTestSupport.openAdministratorClient();
  }

  /** Closes the client. */
  @AfterAll
  static void closeClient() {
    adminClient.close();
  }

  /**
   * Without stored details all fields are empty, version 0, incomplete (FR-002).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne Angaben: alles leer, Version 0, unvollständig, no-store")
  void emptyDetails() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();

    MvcResult result = person.browser().send(MockMvcRequestBuilders.get(DETAILS));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode body = json(result);
    assertThat(body.path("name").isNull()).isTrue();
    assertThat(body.path("bankAccount").isNull()).isTrue();
    assertThat(body.path("complete").asBoolean()).isFalse();
    assertThat(body.path("version").asLong()).isZero();
    assertThat(contact.complete(person.id())).isFalse();
  }

  /**
   * The first storage creates, a later one updates; each with a change log entry whose values are
   * encrypted; the history shows both, newest first (FR-001, FR-009).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Speichern und Ändern mit Protokoll; Verlauf neueste zuerst")
  void storeAndChange() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();

    MvcResult created = save(person, details("Max Mustermann", "09123 1", 0));
    assertThat(created.getResponse().getStatus()).as(body(created)).isEqualTo(200);
    assertThat(json(created).path("version").asLong()).isEqualTo(1);
    assertThat(json(created).path("complete").asBoolean()).isTrue();
    clock.advance(Duration.ofMinutes(1));
    MvcResult changed = save(person, details("Max Mustermann", "09123 4567", 1));
    assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);

    List<Document> entries = changeLog(person);
    assertThat(entries)
        .extracting(entry -> entry.getString("action"))
        .containsExactly("CREATED", "UPDATED");
    assertThat(entries.get(1).getList("fields", String.class)).containsExactly("phone");
    assertThat(entries.get(1).get("changes")).isInstanceOf(Binary.class);
    assertThat(raw(entries.get(1))).doesNotContain("09123");
    JsonNode history =
        json(person.browser().send(MockMvcRequestBuilders.get(DETAILS + "/history")));
    assertThat(history.path("more").asBoolean()).isFalse();
    assertThat(history.path("entries").get(0).path("action").asString()).isEqualTo("UPDATED");
    JsonNode change = history.path("entries").get(0).path("changes").get(0);
    assertThat(change.path("field").asString()).isEqualTo("phone");
    assertThat(change.path("old").asString()).isEqualTo("09123 1");
    assertThat(change.path("new").asString()).isEqualTo("09123 4567");
    assertThat(contact.complete(person.id())).isTrue();
    assertThat(contact.contact(person.id()))
        .hasValueSatisfying(line -> assertThat(line.phone()).isEqualTo("09123 4567"));
  }

  /**
   * The details are stored encrypted: neither name nor phone appear in the stored document
   * (FR-011).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Angaben liegen verschlüsselt in der Datenbank")
  void storedEncrypted() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();

    save(person, details("Erika Geheimname", "09999 777", 0));

    Document stored = storedDetails(person);
    assertThat(stored.getBoolean("complete")).isTrue();
    assertThat(stored.toJson()).doesNotContain("Geheimname").doesNotContain("09999");
  }

  /**
   * A second change from the same version is refused (FR-010).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("veralteter Stand: STALE_VERSION, nichts überschrieben")
  void staleVersion() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    save(person, details("Max", "09123 1", 0));

    MvcResult stale = save(person, details("Moritz", "09123 2", 0));

    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(stale)).contains("STALE_VERSION");
    assertThat(
            json(person.browser().send(MockMvcRequestBuilders.get(DETAILS)))
                .path("name")
                .asString())
        .isEqualTo("Max");
  }

  /**
   * Adding, changing and removing the bank account need a renewed login and are recorded without
   * IBAN; the other details need none (FR-006).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Bankverbindung nur mit erneuter Anmeldung; Ereignis ohne IBAN; Rest ohne")
  void bankAccountNeedsReauthentication() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    clock.advance(Duration.ofMinutes(6));

    MvcResult refused = save(person, withBank("Max", "Max Mustermann", IBAN, 0));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(body(refused)).contains("REAUTHENTICATION_REQUIRED");
    assertThat(adminCount("trusted_person_details")).isZero();

    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
    MvcResult added =
        save(person, withBank("Max", "Max Mustermann", "DE02 1203 0000 0000 2020 51", 0));
    assertThat(added.getResponse().getStatus()).as(body(added)).isEqualTo(200);
    assertThat(json(added).path("bankAccount").path("iban").asString()).isEqualTo(IBAN);
    assertThat(bankEvents("ADDED")).isEqualTo(1);

    clock.advance(Duration.ofMinutes(6));
    MvcResult mobileOnly = save(person, withBankAndMobile("Max", "Max Mustermann", IBAN, 1));
    assertThat(mobileOnly.getResponse().getStatus()).as(body(mobileOnly)).isEqualTo(200);
    MvcResult holderOnly = save(person, withBankAndMobile("Max", "Erika Mustermann", IBAN, 2));
    assertThat(holderOnly.getResponse().getStatus()).isEqualTo(403);

    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
    assertThat(
            save(person, withBankAndMobile("Max", "Erika Mustermann", IBAN, 2))
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(save(person, details("Max", "09123 1", 3)).getResponse().getStatus()).isEqualTo(200);
    assertThat(bankEvents("CHANGED")).isEqualTo(1);
    assertThat(bankEvents("REMOVED")).isEqualTo(1);
    assertThat(adminDocuments("security_events").toString())
        .doesNotContain(IBAN)
        .doesNotContain("Mustermann");
    JsonNode history =
        json(person.browser().send(MockMvcRequestBuilders.get(DETAILS + "/history")));
    assertThat(history.toString()).contains("DE…2051").doesNotContain(IBAN);
  }

  /**
   * Optional details can be emptied, name and phone cannot (US1 scenario 4).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("freiwillige Angaben lassen sich leeren, Name und Telefon nicht")
  void emptyOptionalDetails() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    save(person, withMobile("Max", "0171 1", 0));

    MvcResult emptied = save(person, details("Max", "09123 1", 1));
    MvcResult withoutName = save(person, details(" ", "09123 1", 2));

    assertThat(json(emptied).path("mobile").isNull()).isTrue();
    assertThat(changeLog(person).get(1).getList("fields", String.class)).containsExactly("mobile");
    assertThat(withoutName.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(withoutName)).contains("name").contains("REQUIRED");
  }

  /**
   * At most 60 storages per hour (FR-010).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("höchstens 60 Speichervorgänge je Stunde")
  void usageLimit() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    for (int version = 0; version < 60; version++) {
      MvcResult saved = save(person, details("Max", "09123 " + version, version));
      assertThat(saved.getResponse().getStatus()).as(body(saved)).isEqualTo(200);
    }

    MvcResult limited = save(person, details("Max", "09123 x0", 60));

    assertThat(limited.getResponse().getStatus()).isEqualTo(429);
    clock.advance(Duration.ofHours(1));
    assertThat(save(person, details("Max", "09123 60", 60)).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * The history is complete and read page by page, 100 entries each (FR-011, contracts/api.md).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Verlauf vollständig, seitenweise zu 100 Einträgen")
  void historyPages() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    for (int version = 0; version < 101; version++) {
      if (version == 60) {
        clock.advance(Duration.ofHours(1));
      }
      clock.advance(Duration.ofSeconds(1));
      save(person, details("Max", "09123 " + version, version));
    }

    JsonNode first = json(person.browser().send(MockMvcRequestBuilders.get(DETAILS + "/history")));
    String before =
        first.path("entries").get(first.path("entries").size() - 1).path("occurredAt").asString();
    JsonNode second =
        json(
            person
                .browser()
                .send(MockMvcRequestBuilders.get(DETAILS + "/history").param("before", before)));

    assertThat(first.path("entries").size()).isEqualTo(100);
    assertThat(first.path("more").asBoolean()).isTrue();
    assertThat(second.path("entries").size()).isEqualTo(1);
    assertThat(second.path("more").asBoolean()).isFalse();
    assertThat(second.path("entries").get(0).path("action").asString()).isEqualTo("CREATED");
  }

  /**
   * Details that cannot be decrypted are not shown, recorded, and count as incomplete (FR-011).
   *
   * @param output the log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("nicht lesbare Angaben: DETAILS_UNREADABLE, Ereignis, gesperrt")
  void unreadableDetails(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    save(person, details("Max", "09123 1", 0));
    adminClient
        .getDatabase(MongoTestSupport.DATABASE)
        .getCollection("trusted_person_details")
        .updateOne(
            new Document("_id", person.id().value().toString()),
            new Document("$set", new Document("content", new Binary(new byte[] {1, 2, 3}))));

    MvcResult unreadable = person.browser().send(MockMvcRequestBuilders.get(DETAILS));

    assertThat(unreadable.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(unreadable)).contains("DETAILS_UNREADABLE").doesNotContain("Max");
    assertThat(contact.complete(person.id())).isFalse();
    assertThat(contact.contact(person.id())).isEmpty();
    assertThat(events("TRUSTED_PERSON_DETAILS_UNREADABLE")).isGreaterThanOrEqualTo(1);
    // 035 FR-017: the account stands in the security event, never in the log.
    assertThat(output.getAll())
        .contains("trusted_person_details_unreadable")
        .doesNotContain(person.id().value().toString());
  }

  /**
   * The event for the mandates is published once, when the details become complete (FR-008).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("TrustedPersonDetailsCompleted nur beim ersten vollständigen Speichern")
  void completedEvent() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();

    save(person, details("Max", "09123 1", 0));
    save(person, details("Max", "09123 2", 1));

    assertThat(applicationEvents.stream(TrustedPersonDetailsCompleted.class))
        .extracting(TrustedPersonDetailsCompleted::accountId)
        .containsExactly(person.id());
  }

  /**
   * Neither entered values nor stored values appear in the log (FR-009).
   *
   * @param output the captured log
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("keine Angaben im Log")
  void nothingInLog(CapturedOutput output) throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());

    save(person, withBank("Lotte Logtest", "Lotte Logtest", IBAN, 0));
    save(person, details("Lotte\nLogtest", "geheim-123", 1));

    assertThat(output.getAll())
        .doesNotContain("Logtest")
        .doesNotContain(IBAN)
        .doesNotContain("geheim-123");
  }

  // ------------------------------------------------------------------ helpers

  /**
   * Stores details over HTTP.
   *
   * @param person the logged in person
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult save(TrustedPerson person, String json) throws Exception {
    return person
        .browser()
        .send(put(DETAILS).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  /**
   * Body with name and phone only.
   *
   * @param name the name
   * @param phone the phone
   * @param version the version read before
   * @return the JSON
   */
  private static String details(String name, String phone, long version) {
    return JSON.createObjectNode()
        .put("name", name)
        .put("phone", phone)
        .put("version", version)
        .toString();
  }

  /**
   * Body with a mobile number.
   *
   * @param name the name
   * @param mobile the mobile number
   * @param version the version read before
   * @return the JSON
   */
  private static String withMobile(String name, String mobile, long version) {
    return JSON.createObjectNode()
        .put("name", name)
        .put("phone", "09123 1")
        .put("mobile", mobile)
        .put("version", version)
        .toString();
  }

  /**
   * Body with a bank account.
   *
   * @param name the name
   * @param holder the account holder
   * @param iban the IBAN
   * @param version the version read before
   * @return the JSON
   */
  private static String withBank(String name, String holder, String iban, long version) {
    var body = JSON.createObjectNode().put("name", name).put("phone", "09123 1");
    body.putObject("bankAccount").put("accountHolder", holder).put("iban", iban);
    return body.put("version", version).toString();
  }

  /**
   * Body with a bank account and a mobile number.
   *
   * @param name the name
   * @param holder the account holder
   * @param iban the IBAN
   * @param version the version read before
   * @return the JSON
   */
  private static String withBankAndMobile(String name, String holder, String iban, long version) {
    var body =
        JSON.createObjectNode().put("name", name).put("phone", "09123 1").put("mobile", "0171 1");
    body.putObject("bankAccount").put("accountHolder", holder).put("iban", iban);
    return body.put("version", version).toString();
  }

  /**
   * Parses the body.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if it cannot be read
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  /**
   * The change log entries of a person, oldest first.
   *
   * @param person the person
   * @return the entries
   */
  private List<Document> changeLog(TrustedPerson person) {
    return adminDocuments("change_log").stream()
        .filter(entry -> "TRUSTED_PERSON".equals(entry.getString("subjectType")))
        .filter(entry -> person.id().value().toString().equals(entry.getString("subjectId")))
        .sorted(java.util.Comparator.comparing(entry -> entry.getDate("occurredAt").toInstant()))
        .toList();
  }

  /**
   * The stored document of a person.
   *
   * @param person the person
   * @return the document
   */
  private Document storedDetails(TrustedPerson person) {
    Document found =
        adminClient
            .getDatabase(MongoTestSupport.DATABASE)
            .getCollection("trusted_person_details")
            .find(new Document("_id", person.id().value().toString()))
            .first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * The encrypted values of a change log entry as text.
   *
   * @param entry the entry
   * @return the bytes as Latin-1 text
   */
  private static String raw(Document entry) {
    return new String(entry.get("changes", Binary.class).getData(), StandardCharsets.ISO_8859_1);
  }

  /**
   * Counts bank account events of an action.
   *
   * @param action the action
   * @return the number
   */
  private long bankEvents(String action) {
    return adminDocuments("security_events").stream()
        .filter(event -> "TRUSTED_PERSON_BANK_ACCOUNT_CHANGED".equals(event.getString("type")))
        .filter(event -> action.equals(event.get("details", Document.class).getString("action")))
        .count();
  }

  /**
   * Counts security events of a type.
   *
   * @param type the type
   * @return the number
   */
  private long events(String type) {
    return adminDocuments("security_events").stream()
        .filter(event -> type.equals(event.getString("type")))
        .count();
  }

  /**
   * Counts the documents of a collection.
   *
   * @param collection the collection
   * @return the number
   */
  private long adminCount(String collection) {
    return adminClient
        .getDatabase(MongoTestSupport.DATABASE)
        .getCollection(collection)
        .countDocuments();
  }

  /**
   * Reads all documents of a collection with administrator rights.
   *
   * @param collection the collection
   * @return the documents
   */
  private static List<Document> adminDocuments(String collection) {
    return adminClient
        .getDatabase(MongoTestSupport.DATABASE)
        .getCollection(collection)
        .find()
        .into(new ArrayList<>());
  }
}
