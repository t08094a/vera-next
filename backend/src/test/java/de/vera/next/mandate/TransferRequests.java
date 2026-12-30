package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationSupport.TrustedPerson;
import de.vera.next.shared.UserId;
import de.vera.next.support.IdentityTestSupport;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Requests that hand mandates over (049 contracts/api.md), shared by the tests. */
public final class TransferRequests {

  static final JsonMapper JSON = JsonMapper.builder().build();

  static final String TRANSFERS = "/api/mandates/transfers";
  static final String ABSENCES = "/api/absence-transfers";

  /** Utility class. */
  private TransferRequests() {}

  /**
   * Body of an offer.
   *
   * @param to the new trusted person
   * @param reason the reason
   * @param mandates the mandates
   * @return the body
   */
  static ObjectNode offerBody(UserId to, String reason, List<String> mandates) {
    ObjectNode body =
        JSON.createObjectNode().put("to", to.value().toString()).put("reason", reason);
    mandates.forEach(body.putArray("mandateIds")::add);
    return body;
  }

  /**
   * Sends an offer without renewing the login.
   *
   * @param person the logged in person
   * @param path the path
   * @param body the body
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  static MvcResult send(TrustedPerson person, String path, ObjectNode body) throws Exception {
    return person
        .browser()
        .send(
            MockMvcRequestBuilders.post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * Renews the login of a person with both factors.
   *
   * @param person the logged in person
   * @throws Exception if the request fails
   */
  static void renew(TrustedPerson person) throws Exception {
    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
  }

  /**
   * Offers own mandates after renewing the login.
   *
   * @param from the logged in trusted person
   * @param to the new trusted person
   * @param mandates the mandates
   * @return the result, also a refused one
   * @throws Exception if a request fails
   */
  public static MvcResult offer(TrustedPerson from, TrustedPerson to, String... mandates)
      throws Exception {
    renew(from);
    return send(from, TRANSFERS, offerBody(to.id(), "MEMBER_MOVED", List.of(mandates)));
  }

  /**
   * Offers own mandates and reads the ID of the transfer.
   *
   * @param from the logged in trusted person
   * @param to the new trusted person
   * @param mandates the mandates
   * @return the transfer
   * @throws Exception if a request fails or is refused
   */
  public static String offered(TrustedPerson from, TrustedPerson to, String... mandates)
      throws Exception {
    return created(offer(from, to, mandates)).path("id").asString();
  }

  /**
   * Offers the mandates of a locked account after renewing the login.
   *
   * @param staff the logged in Geschäftsführer or administrator
   * @param from the locked account
   * @param to the new trusted person
   * @param mandates the mandates
   * @return the result, also a refused one
   * @throws Exception if a request fails
   */
  public static MvcResult offerFor(
      TrustedPerson staff, TrustedPerson from, TrustedPerson to, String... mandates)
      throws Exception {
    renew(staff);
    ObjectNode body = offerBody(to.id(), "ABSENCE", List.of(mandates));
    return send(staff, ABSENCES, body.put("from", from.id().value().toString()));
  }

  /**
   * Decides on a transfer.
   *
   * @param person the logged in person
   * @param id the transfer
   * @param decision {@code acceptance}, {@code refusal} or {@code withdrawal}
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  public static MvcResult decide(TrustedPerson person, String id, String decision)
      throws Exception {
    return person
        .browser()
        .send(MockMvcRequestBuilders.post(TRANSFERS + "/" + id + "/" + decision));
  }

  /**
   * Hands mandates over: offered by one person and accepted by the other.
   *
   * @param from the former trusted person
   * @param to the new trusted person
   * @param mandates the mandates
   * @return the ID of the accepted transfer
   * @throws Exception if a request fails or is refused
   */
  public static String handOver(TrustedPerson from, TrustedPerson to, String... mandates)
      throws Exception {
    String id = offered(from, to, mandates);
    assertThat(ok(decide(to, id, "acceptance")).path("status").asString()).isEqualTo("ACCEPTED");
    return id;
  }

  /**
   * Reads JSON.
   *
   * @param person the logged in person
   * @param path the path
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  static JsonNode read(TrustedPerson person, String path) throws Exception {
    return ok(person.browser().send(MockMvcRequestBuilders.get(path)));
  }

  /**
   * Reads the answer of a successful request.
   *
   * @param result the result
   * @return the answer
   * @throws Exception if it was refused
   */
  static JsonNode ok(MvcResult result) throws Exception {
    return answer(result, 200);
  }

  /**
   * Reads the created transfer.
   *
   * @param result the result
   * @return the answer
   * @throws Exception if it was refused
   */
  static JsonNode created(MvcResult result) throws Exception {
    return answer(result, 201);
  }

  /**
   * Reads an answer.
   *
   * @param result the result
   * @param status the expected status
   * @return the answer
   * @throws Exception if it has another status
   */
  private static JsonNode answer(MvcResult result, int status) throws Exception {
    String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    assertThat(result.getResponse().getStatus()).as(body).isEqualTo(status);
    return JSON.readTree(body);
  }

  /**
   * Checks a refusal.
   *
   * @param result the result
   * @param status the expected status
   * @param code the expected code
   * @throws Exception if the body cannot be read
   */
  static void assertRefused(MvcResult result, int status, String code) throws Exception {
    assertThat(answer(result, status).path("code").asString()).isEqualTo(code);
  }

  /**
   * Checks that one field was refused.
   *
   * @param result the result
   * @param field the field
   * @param code the expected code
   * @throws Exception if the body cannot be read
   */
  static void assertField(MvcResult result, String field, String code) throws Exception {
    JsonNode errors = answer(result, 422).path("errors");
    assertThat(errors.size()).isEqualTo(1);
    assertThat(errors.get(0).path("field").asString()).isEqualTo(field);
    assertThat(errors.get(0).path("code").asString()).isEqualTo(code);
  }

  /**
   * Locks an account as the administrator does (003), or unlocks it.
   *
   * @param mongo the database
   * @param person the account
   * @param at when it was locked; {@code null} to unlock it
   */
  public static void lock(MongoTemplate mongo, TrustedPerson person, @Nullable Instant at) {
    Document change =
        at == null
            ? new Document("$unset", new Document("lock", ""))
            : new Document(
                "$set",
                new Document(
                    "lock",
                    new Document("lockedAt", Date.from(at))
                        .append("lockedBy", UserId.random().value())
                        .append("note", "Verstorben")));
    mongo.getCollection("accounts").updateOne(new Document("_id", person.id().value()), change);
  }

  /**
   * Gives an account other roles; they are read at every request.
   *
   * @param mongo the database
   * @param person the account
   * @param roles the roles
   * @return the same person
   */
  static TrustedPerson roles(MongoTemplate mongo, TrustedPerson person, String... roles) {
    mongo
        .getCollection("accounts")
        .updateOne(
            new Document("_id", person.id().value()),
            new Document("$set", new Document("roles", List.of(roles))));
    return person;
  }
}
