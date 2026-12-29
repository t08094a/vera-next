package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import de.vera.next.VeraApplication;
import de.vera.next.identity.AccountProvisioning;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.shared.UserId;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestClock;
import de.vera.next.trustedperson.internal.TrustedPersonDetails;
import de.vera.next.trustedperson.internal.TrustedPersonDetailsStore;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;
import java.util.function.Consumer;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.node.ObjectNode;

/**
 * Helpers of the integration tests of the mandates: whole application, real MongoDB, real login
 * with password and passkey, adjustable clock. The database connection is added by the subclass:
 * {@link MandateIntegrationTest} with the role of the application, the maintenance tests with the
 * maintenance role.
 */
@SpringBootTest(classes = VeraApplication.class)
@AutoConfigureMockMvc
@Import(IdentityTestSupport.class)
public abstract class MandateIntegrationSupport {

  /** Body of {@code listMandates} for the archived mandates. */
  protected static final String ARCHIVED = "{\"status\":\"ARCHIVED\"}";

  @Autowired protected MockMvc mvc;
  @Autowired protected AccountProvisioning provisioning;
  @Autowired protected TestClock clock;
  @Autowired protected MongoTemplate mongo;
  @Autowired protected TrustedPersonDetailsStore trustedPersonDetails;

  /** Empties the database and sets the clock to 2026-11-29, 10:00 in Berlin. */
  @BeforeEach
  void resetState() {
    MongoTestSupport.resetDatabase();
    clock.setBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
  }

  /**
   * A trusted person with completed initial setup, logged in with both factors.
   *
   * @return the person and its browser
   * @throws Exception if a request fails
   */
  protected TrustedPerson loggedIn() throws Exception {
    TrustedPerson person = loggedInWithoutDetails();
    storeDetails(person.id(), person.username());
    return person;
  }

  /**
   * Stores invented name and phone of a trusted person, as she would in her settings (023 FR-001);
   * without them she can neither create mandates nor close versions (FR-007).
   *
   * @param id the account
   * @param username the user name, part of the invented name
   */
  protected void storeDetails(UserId id, String username) {
    trustedPersonDetails.seedIfAbsent(
        id,
        new TrustedPersonDetails("Test " + username, "+49 911 000000", null, null, null, null),
        clock.instant());
  }

  /**
   * A trusted person with completed initial setup, logged in with both factors, who has not stored
   * her details yet (023 FR-007).
   *
   * @return the person and its browser
   * @throws Exception if a request fails
   */
  protected TrustedPerson loggedInWithoutDetails() throws Exception {
    String username = IdentityTestSupport.newUsername();
    UserId id =
        provisioning.provision(
            username,
            IdentityTestSupport.START_PASSWORD.toCharArray(),
            clock.instant().plus(Duration.ofDays(7)));
    LoginBrowser browser = new LoginBrowser(mvc);
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    browser.completeInitialSetup(
        username, IdentityTestSupport.START_PASSWORD, IdentityTestSupport.OWN_PASSWORD, passkey);
    return new TrustedPerson(id, username, browser, passkey);
  }

  /**
   * Creates a valid mandate over HTTP.
   *
   * @param person the logged in person
   * @return the public ID
   * @throws Exception if the request fails
   */
  protected String createMandate(TrustedPerson person) throws Exception {
    MvcResult result =
        person
            .browser()
            .send(
                post("/api/mandates")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        MandateTestData.json(
                            MandateTestData.createBody(
                                UUID.randomUUID(), MandateTestData.valid()))));
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    return JsonPath.read(body(result), "$.id");
  }

  /**
   * Creates a mandate with the given content over HTTP.
   *
   * @param person the logged in person
   * @param input the content
   * @return the public ID
   * @throws Exception if the request fails
   */
  protected String createMandate(TrustedPerson person, MandateInput input) throws Exception {
    MvcResult result =
        person
            .browser()
            .send(
                post("/api/mandates")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        MandateTestData.json(
                            MandateTestData.createBody(UUID.randomUUID(), input))));
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    return JsonPath.read(body(result), "$.id");
  }

  /**
   * Changes a mandate over HTTP.
   *
   * @param person the logged in person
   * @param id the public ID
   * @param version the current version
   * @param input the new content
   * @throws Exception if the request fails or is refused
   */
  protected void updateMandate(TrustedPerson person, String id, long version, MandateInput input)
      throws Exception {
    tools.jackson.databind.json.JsonMapper json =
        tools.jackson.databind.json.JsonMapper.builder().build();
    tools.jackson.databind.node.ObjectNode body = json.createObjectNode();
    body.put("version", version);
    body.set("content", json.valueToTree(input));
    MvcResult result =
        person
            .browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(MandateTestData.json(body)));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Adds a general position with quantity 1 under a sum and returns its ID (spec 010).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @param version the version the change is based on
   * @param sum the field name of the insured sum
   * @param amount the amount
   * @return the ID of the new position
   * @throws Exception if the request fails or is not accepted
   */
  protected String addGeneralPosition(
      TrustedPerson person, String id, long version, String sum, String amount) throws Exception {
    String json =
        "{\"version\":"
            + version
            + ",\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\""
            + sum
            + "\",\"title\":\"Testposition\",\"amount\":\""
            + amount
            + "\",\"quantity\":\"1\"}}";
    MvcResult result = postJson(person, "/api/mandates/" + id + "/positions", json);
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    java.util.List<String> ids =
        JsonPath.read(body(result), "$.positions[?(@.title=='Testposition')].id");
    return ids.getFirst();
  }

  /**
   * Removes a position (spec 010).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @param positionId the position
   * @param version the version the change is based on
   * @throws Exception if the request fails or is not accepted
   */
  protected void removePosition(TrustedPerson person, String id, String positionId, long version)
      throws Exception {
    MvcResult result =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.delete("/api/mandates/" + id + "/positions/" + positionId)
                    .param("version", Long.toString(version)));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * Sends a POST request with JSON body.
   *
   * @param person the logged in person
   * @param path the path
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult postJson(TrustedPerson person, String path, String json) throws Exception {
    return person.browser().send(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
  }

  /**
   * Lists the own running mandates ({@code listMandates} with the default values).
   *
   * @param person the logged in person
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult list(TrustedPerson person) throws Exception {
    return list(person, "{}");
  }

  /**
   * Lists the own mandates ({@code listMandates}).
   *
   * @param person the logged in person
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult list(TrustedPerson person, String json) throws Exception {
    return person.browser().listMandates(json);
  }

  /**
   * Sends a GET request.
   *
   * @param person the logged in person
   * @param path the path with query
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult get(TrustedPerson person, String path) throws Exception {
    return person.browser().send(MockMvcRequestBuilders.get(path));
  }

  /**
   * Reads the body of an answer.
   *
   * @param result the result
   * @return the body as text
   * @throws Exception if the body cannot be read
   */
  protected static String body(MvcResult result) throws Exception {
    return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
  }

  /**
   * Reads the current version of a mandate over HTTP.
   *
   * @param person the logged in owner
   * @param id the mandate
   * @return the version
   * @throws Exception if the request fails
   */
  protected long versionOf(TrustedPerson person, String id) throws Exception {
    MvcResult result = get(person, "/api/mandates/" + id);
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    return ((Number) JsonPath.read(body(result), "$.version")).longValue();
  }

  /**
   * Closes the open version of the insurance certificate (020); version 1 takes the valid-from date
   * of the mandate and today as handover of the documents (033), later versions apply from today.
   *
   * @param person the logged in owner
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails or is not accepted
   */
  protected MvcResult closeVersion(TrustedPerson person, String id) throws Exception {
    return closeVersion(person, id, berlinToday());
  }

  /**
   * Today in Europe/Berlin.
   *
   * @return the day as ISO text
   */
  protected String berlinToday() {
    return java.time.LocalDate.now(clock.withZone(java.time.ZoneId.of("Europe/Berlin"))).toString();
  }

  /**
   * Closes the open version; version 1 with a handover of the documents (033 FR-006).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @param handover the handover as ISO text, used for version 1 only
   * @return the result
   * @throws Exception if the request fails or is not accepted
   */
  protected MvcResult closeVersion(TrustedPerson person, String id, String handover)
      throws Exception {
    MvcResult mandate = get(person, "/api/mandates/" + id);
    assertThat(mandate.getResponse().getStatus()).isEqualTo(200);
    int version = JsonPath.read(body(mandate), "$.version");
    int number = JsonPath.read(body(mandate), "$.openVersion.number");
    String date =
        number == 1
            ? "\"documentsHandedOverOn\":\"" + handover + "\""
            : "\"validFrom\":\"" + berlinToday() + "\"";
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":" + version + "," + date + "}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return result;
  }

  /**
   * Creates a mandate with the valid input and closes its version 1 with a handover of the
   * documents, so that an objection is possible (033 FR-006, FR-011).
   *
   * @param person the logged in person
   * @param handover the handover as ISO text
   * @return the public ID
   * @throws Exception if a request fails
   */
  protected String createHandedOver(TrustedPerson person, String handover) throws Exception {
    String id = createMandate(person);
    closeVersion(person, id, handover);
    return id;
  }

  /**
   * Creates a mandate with the valid input and closes its version 1, so it counts for contribution
   * and export (020 FR-018).
   *
   * @param person the logged in person
   * @return the public ID
   * @throws Exception if a request fails
   */
  protected String createClosedMandate(TrustedPerson person) throws Exception {
    return createClosedMandate(person, MandateTestData.valid());
  }

  /**
   * Creates a mandate and closes its version 1 (020 FR-018).
   *
   * @param person the logged in person
   * @param input the content
   * @return the public ID
   * @throws Exception if a request fails
   */
  protected String createClosedMandate(TrustedPerson person, MandateInput input) throws Exception {
    String id = createMandate(person, input);
    closeVersion(person, id);
    return id;
  }

  /**
   * Opens a new version of the insurance certificate (020).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @return the result
   * @throws Exception if the request fails or is not accepted
   */
  protected MvcResult openVersion(TrustedPerson person, String id) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/versions",
            "{\"version\":" + versionOf(person, id) + "}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return result;
  }

  /**
   * Records or replaces a change of policyholder (042).
   *
   * @param person the logged in person
   * @param id the mandate
   * @param body the body
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  protected MvcResult changePolicyholder(TrustedPerson person, String id, ObjectNode body)
      throws Exception {
    return person
        .browser()
        .sendJson(
            MockMvcRequestBuilders.put("/api/mandates/" + id + "/policyholder-change"),
            MandateTestData.json(body));
  }

  /**
   * Closes the open version of a later number with the handover of a change of policyholder (042
   * FR-008).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @param validFrom from when the version applies
   * @param handover the handover as ISO text, or null to leave it out
   * @return the result, also a refused one
   * @throws Exception if a request fails
   */
  protected MvcResult closeChange(
      TrustedPerson person, String id, String validFrom, @Nullable String handover)
      throws Exception {
    String date = handover == null ? "" : ",\"documentsHandedOverOn\":\"" + handover + "\"";
    return postJson(
        person,
        "/api/mandates/" + id + "/versions/open/close",
        "{\"version\":"
            + versionOf(person, id)
            + ",\"validFrom\":\""
            + validFrom
            + "\""
            + date
            + "}");
  }

  /**
   * Transfers a mandate with closed versions to the invented new policyholder and closes the
   * version with it today (042).
   *
   * @param person the logged in owner
   * @param id the mandate
   * @param reason {@code FARM_TRANSFER} or {@code INHERITANCE}
   * @param effectiveOn the day of the transfer
   * @throws Exception if a request fails or is not accepted
   */
  protected void transfer(TrustedPerson person, String id, String reason, String effectiveOn)
      throws Exception {
    MvcResult changed =
        changePolicyholder(
            person,
            id,
            MandateTestData.policyholderChange(versionOf(person, id), reason, effectiveOn));
    assertThat(changed.getResponse().getStatus()).as(body(changed)).isEqualTo(200);
    MvcResult closed = closeChange(person, id, berlinToday(), berlinToday());
    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
  }

  /**
   * Changes a stored mandate directly in the database, for states later stories create.
   *
   * @param id the public ID
   * @param set the fields to set
   */
  protected void storeDirectly(String id, Document set) {
    mongo.getCollection("mandates").updateOne(new Document("_id", id), new Document("$set", set));
  }

  /**
   * Changes data that the role of the application may not change.
   *
   * @param collection the collection
   * @param change the change
   */
  protected void asAdministrator(String collection, Consumer<MongoCollection<Document>> change) {
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      change.accept(client.getDatabase(mongo.getDb().getName()).getCollection(collection));
    }
  }

  /**
   * Moves the closing of version 1 into the past, so a review of the insured sums is due (040).
   *
   * @param id the mandate
   * @param instant when it was closed
   */
  protected void closedAt(String id, String instant) {
    asAdministrator(
        "mandate_versions",
        versions ->
            versions.updateOne(
                new Document("mandateId", id).append("number", 1),
                new Document("$set", new Document("closedAt", Date.from(Instant.parse(instant))))));
  }

  /**
   * Counts documents of a collection.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the number
   */
  protected long count(String collection, Document filter) {
    return mongo.getCollection(collection).countDocuments(filter);
  }

  /**
   * A logged in trusted person.
   *
   * @param id the user ID
   * @param username the user name
   * @param browser the logged in browser
   * @param passkey the registered passkey
   */
  public record TrustedPerson(
      UserId id, String username, LoginBrowser browser, SoftwarePasskey passkey) {}

  /**
   * Logs the person in again with password and passkey, for example after the clock jumped.
   *
   * @param person the person
   * @return the person with a new session on the same device
   * @throws Exception if a request fails
   */
  protected TrustedPerson logInAgain(TrustedPerson person) throws Exception {
    LoginBrowser browser = person.browser().sameDeviceNewSession();
    assertThat(browser.login(person.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    assertThat(browser.loginWithPasskey(person.passkey(), true, false)).isEqualTo(200);
    return new TrustedPerson(person.id(), person.username(), browser, person.passkey());
  }
}
