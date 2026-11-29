package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import java.net.URI;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Foreign and invented mandate IDs are indistinguishable from missing ones (tasks.md T071; US3
 * scenario 3; FR-010, FR-013; threat T4 of plan.md).
 */
class ForeignMandateReadIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * Body of a problem answer without the correlation ID, which differs per request.
   *
   * @param result the result
   * @return the body without {@code correlationId}
   * @throws Exception if the body cannot be read
   */
  private static String withoutCorrelationId(MvcResult result) throws Exception {
    ObjectNode node = (ObjectNode) JSON.readTree(body(result));
    node.remove("correlationId");
    return node.toString();
  }

  /** Scenario 3: a foreign mandate gives the same answer as an invented ID; both are recorded. */
  @Test
  @DisplayName("fremdes Mandat und erfundene Kennung: gleiche Antwort, beide protokolliert")
  void foreignLikeUnknown() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);

    MvcResult foreignAnswer = get(a, "/api/mandates/" + foreign);
    MvcResult unknownAnswer = get(a, "/api/mandates/AAAAAAAAAAAAAAAAAAAAAA");

    assertThat(foreignAnswer.getResponse().getStatus()).isEqualTo(404);
    assertThat(unknownAnswer.getResponse().getStatus()).isEqualTo(404);
    assertThat(withoutCorrelationId(foreignAnswer)).isEqualTo(withoutCorrelationId(unknownAnswer));
    assertThat(foreignAnswer.getResponse().getContentType())
        .isEqualTo(unknownAnswer.getResponse().getContentType());
    assertThat(body(foreignAnswer)).doesNotContain("Mustermann");
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_NOT_ACCESSIBLE").append("userId", a.id().value())))
        .isEqualTo(2);
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_READ").append("userId", a.id().value())))
        .isZero();
  }

  /**
   * Malformed IDs give the same answer as unknown ones.
   *
   * @param id the id of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"abc", "AAAAAAAAAAAAAAAAAAAAAAA", "%24ne", "AAAAAAAAAAAAAAAAAAAAA%21"})
  @DisplayName("fehlerhafte Kennungen: gleiche Antwort wie unbekannte")
  void malformedLikeUnknown(String id) throws Exception {
    TrustedPerson a = loggedIn();

    MvcResult malformed =
        a.browser().send(MockMvcRequestBuilders.get(URI.create("/api/mandates/" + id)));
    MvcResult unknown = get(a, "/api/mandates/AAAAAAAAAAAAAAAAAAAAAA");

    assertThat(malformed.getResponse().getStatus()).isEqualTo(404);
    assertThat(withoutCorrelationId(malformed)).isEqualTo(withoutCorrelationId(unknown));
  }

  /**
   * Encoded slashes and NUL are rejected by the firewall before any mandate is looked up.
   *
   * @param id the id of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"..%2F..%2Fapi", "A%00AAAAAAAAAAAAAAAAAAAA"})
  @DisplayName("kodierte Schrägstriche und NUL weist die Firewall vor jeder Suche ab")
  void firewallRejectsPathTricks(String id) throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    createMandate(b);

    MvcResult result =
        a.browser().send(MockMvcRequestBuilders.get(URI.create("/api/mandates/" + id)));

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(body(result)).doesNotContain("Mustermann");
    assertThat(count("security_events", new Document("type", "MANDATE_NOT_ACCESSIBLE"))).isZero();
  }

  /** The list of a person never contains foreign mandates, in no status. */
  @Test
  @DisplayName("fremde Mandate erscheinen in keiner Liste")
  void foreignNeverListed() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String active = createMandate(b);
    String archived = createMandate(b);
    storeDirectly(archived, new Document("status", "ARCHIVED"));

    String lists = body(get(a, "/api/mandates")) + body(get(a, "/api/mandates?status=ARCHIVED"));

    assertThat(lists).doesNotContain(active).doesNotContain(archived);
  }

  /** Without the role of a fully logged in trusted person access is denied and recorded. */
  @Test
  @DisplayName("ohne Rolle Vertrauensperson verweigert und protokolliert")
  void withoutRoleDenied() throws Exception {
    TrustedPerson b = loggedIn();
    String id = createMandate(b);
    LoginBrowser passwordOnly = b.browser().sameDeviceNewSession();
    assertThat(passwordOnly.login(b.username(), IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    long deniedBefore = count("security_events", new Document("type", "ACCESS_DENIED"));

    List<Integer> statuses =
        List.of(
            passwordOnly
                .send(MockMvcRequestBuilders.get("/api/mandates"))
                .getResponse()
                .getStatus(),
            passwordOnly
                .send(MockMvcRequestBuilders.get("/api/mandates/" + id))
                .getResponse()
                .getStatus());

    assertThat(statuses).containsOnly(403);
    assertThat(count("security_events", new Document("type", "ACCESS_DENIED")) - deniedBefore)
        .isEqualTo(2);
  }
}
