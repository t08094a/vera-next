package de.vera.next.mandate;

import static de.vera.next.mandate.TransferRequests.ABSENCES;
import static de.vera.next.mandate.TransferRequests.JSON;
import static de.vera.next.mandate.TransferRequests.TRANSFERS;
import static de.vera.next.mandate.TransferRequests.assertField;
import static de.vera.next.mandate.TransferRequests.assertRefused;
import static de.vera.next.mandate.TransferRequests.created;
import static de.vera.next.mandate.TransferRequests.decide;
import static de.vera.next.mandate.TransferRequests.lock;
import static de.vera.next.mandate.TransferRequests.offerBody;
import static de.vera.next.mandate.TransferRequests.offerFor;
import static de.vera.next.mandate.TransferRequests.offered;
import static de.vera.next.mandate.TransferRequests.ok;
import static de.vera.next.mandate.TransferRequests.read;
import static de.vera.next.mandate.TransferRequests.renew;
import static de.vera.next.mandate.TransferRequests.roles;
import static de.vera.next.mandate.TransferRequests.send;
import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.support.LoginBrowser;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Handing over the mandates of a locked account (049 US4; FR-013 to FR-017; plan T-H1, T-H7 to
 * T-H9).
 */
class AbsenceTransferIT extends MandateIntegrationTest {

  private static final String UNKNOWN = "AAAAAAAAAAAAAAAAAAAAAA";

  /**
   * Both roles hand the mandates of a locked account over; only the Geschäftsführer sees names.
   *
   * @param role the role
   * @param seesNames whether names are shown
   */
  @ParameterizedTest
  @CsvSource({"OFFICE_MANAGER,true", "ADMINISTRATOR,false"})
  @DisplayName("Übergabe bei Ausfall je Rolle; Namen der Mitglieder nur für den Geschäftsführer")
  void handsOver(String role, boolean seesNames) throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String first = createClosedMandate(from);
    String second = createClosedMandate(from);
    TrustedPerson staff = roles(mongo, loggedIn(), role);
    assertThat(read(staff, ABSENCES).toString()).isEqualTo("{\"persons\":[],\"transfers\":[]}");
    lock(mongo, from, clock.instant());

    JsonNode persons = read(staff, ABSENCES).path("persons");
    assertThat(persons)
        .isEqualTo(
            JSON.readTree(
                "[{\"id\":\"%s\",\"name\":\"Test %s\",\"mandateCount\":2}]"
                    .formatted(from.id().value(), from.username())));
    MvcResult candidates = candidates(staff, from);
    assertThat(ok(candidates).path("mandates").get(0).path("policyholderName"))
        .isEqualTo(
            seesNames
                ? JSON.getNodeFactory().stringNode(MandateTestData.NAME)
                : JSON.getNodeFactory().nullNode());
    assertThat(body(candidates).contains(MandateTestData.NAME)).isEqualTo(seesNames);
    assertThat(ok(candidates).path("recipients").size()).isEqualTo(1);

    JsonNode open = created(offerFor(staff, from, to, first));
    assertThat(open.has("direction")).isFalse();
    assertThat(open.path("byStaff").asBoolean()).isTrue();
    assertThat(owner(first)).isEqualTo(from.id().value());
    String id = open.path("id").asString();
    assertThat(read(to, TRANSFERS).path("transfers").get(0).path("byStaff").asBoolean()).isTrue();
    ok(decide(to, id, "acceptance"));

    assertThat(owner(first)).isEqualTo(to.id().value());
    assertThat(owner(second)).isEqualTo(from.id().value());
    JsonNode after = read(staff, ABSENCES);
    assertThat(after.path("persons").get(0).path("mandateCount").asInt()).isEqualTo(1);
    assertThat(after.path("transfers").get(0).path("status").asString()).isEqualTo("ACCEPTED");
    assertThat(after.toString()).doesNotContain(MandateTestData.NAME, first, second);
    assertThat(status(get(staff, "/api/mandates/" + first))).isIn(403, 404);
  }

  /**
   * Other roles are refused (FR-013, T-H7).
   *
   * @param role the role
   */
  @ParameterizedTest
  @ValueSource(strings = {"OFFICE_CLERK", "TRUSTED_PERSON"})
  @DisplayName("Schreibkraft und Vertrauensperson: jede Adresse abgewiesen")
  void otherRoles(String role) throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    lock(mongo, from, clock.instant());
    TrustedPerson other = roles(mongo, loggedIn(), role);

    assertThat(status(get(other, ABSENCES))).isEqualTo(403);
    assertThat(status(candidates(other, from))).isEqualTo(403);
    assertThat(status(offerFor(other, from, to, mandate))).isEqualTo(403);
    assertThat(status(withdraw(other, UNKNOWN))).isEqualTo(403);
    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** Only a locked account counts as absent; waiting after failed logins does not (T-H8). */
  @Test
  @DisplayName("nicht gesperrte, gedrosselte und unbekannte Konten: abgewiesen, alle gleich")
  void lockedOnly() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    TrustedPerson manager = roles(mongo, loggedIn(), "OFFICE_MANAGER");
    for (int attempt = 0; attempt < 6; attempt++) {
      new LoginBrowser(mvc).login(from.username(), "falsches Passwort 4711");
    }

    assertRefused(candidates(manager, from), 409, "PERSON_NOT_LOCKED");
    assertRefused(offerFor(manager, from, to, mandate), 409, "PERSON_NOT_LOCKED");
    for (String invented : List.of("7c9e6679-7425-40de-944b-e07fc1f90ae7", "x", "")) {
      assertRefused(
          get(manager, ABSENCES + "/candidates?from=" + invented), 409, "PERSON_NOT_LOCKED");
    }
    assertThat(read(manager, ABSENCES).path("persons").size()).isZero();
    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** Values are checked as for an own offer, and nobody chooses themselves (FR-015, T-H9). */
  @Test
  @DisplayName("Eingaberegeln; niemand wählt sich selbst; erneute Anmeldung nötig")
  void validates() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String foreign = createClosedMandate(to);
    lock(mongo, from, clock.instant());
    TrustedPerson manager = roles(mongo, loggedIn(), "OFFICE_MANAGER", "TRUSTED_PERSON");
    ObjectNode valid = offerBody(to.id(), "ABSENCE", List.of(mandate));

    assertField(send(manager, ABSENCES, valid.deepCopy().asObject()), "from", "REQUIRED");
    valid.put("from", from.id().value().toString());
    assertRefused(send(manager, ABSENCES, valid), 403, "REAUTHENTICATION_REQUIRED");
    renew(manager);
    for (TrustedPerson refused : List.of(manager, from)) {
      ObjectNode body = valid.deepCopy().asObject();
      body.put("to", refused.id().value().toString());
      assertField(send(manager, ABSENCES, body), "to", "NOT_ALLOWED");
    }
    assertThat(status(offerFor(manager, from, to, mandate, foreign))).isEqualTo(404);

    assertThat(ok(candidates(manager, from)).path("recipients").toString())
        .contains(to.id().value().toString())
        .doesNotContain(manager.id().value().toString());
    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** Nobody can settle versions and drafts any more: versions go along, drafts end (FR-015). */
  @Test
  @DisplayName("offene Version geht mit, Entwürfe der bisherigen Person werden gelöscht")
  void unsettledMandates() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createMandate(from);
    DraftServiceIT.idOf(
        DraftServiceIT.save(
            from,
            DraftServiceIT.editDraft(
                mandate, versionOf(from, mandate), "{\"lastName\":\"Entwurf\"}")));
    lock(mongo, from, clock.instant());
    TrustedPerson manager = roles(mongo, loggedIn(), "OFFICE_MANAGER");
    assertThat(ok(candidates(manager, from)).path("mandates").get(0).path("obstacles").toString())
        .isEqualTo("[\"OPEN_VERSION\",\"DRAFT\"]");

    String id = created(offerFor(manager, from, to, mandate)).path("id").asString();
    JsonNode accepted = ok(decide(to, id, "acceptance"));

    assertThat(accepted.path("keptBack").size()).isZero();
    assertThat(owner(mandate)).isEqualTo(to.id().value());
    assertThat(count("mandate_drafts", new Document())).isZero();
    closeVersion(to, mandate);
  }

  /** If the person is back, the offer no longer counts and she can withdraw it (FR-017). */
  @Test
  @DisplayName("vor der Annahme entsperrt: Annahme abgewiesen, die Person zieht selbst zurück")
  void unlockedBefore() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    lock(mongo, from, clock.instant());
    TrustedPerson manager = roles(mongo, loggedIn(), "OFFICE_MANAGER");
    String id = created(offerFor(manager, from, to, mandate)).path("id").asString();
    lock(mongo, from, null);

    assertRefused(decide(to, id, "acceptance"), 409, "PERSON_NOT_LOCKED");
    TrustedPerson back = logInAgain(from);
    assertThat(ok(decide(back, id, "withdrawal")).path("status").asString()).isEqualTo("WITHDRAWN");

    assertThat(owner(mandate)).isEqualTo(from.id().value());
    assertThat(read(manager, ABSENCES).path("transfers").get(0).path("status").asString())
        .isEqualTo("WITHDRAWN");
  }

  /** The staff ends an own offer of a locked person, but no offer among others (FR-016). */
  @Test
  @DisplayName("offenes eigenes Angebot der ausgefallenen Person: sichtbar und zurückzuziehen")
  void ownOfferOfAbsentPerson() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String id = offered(from, to, mandate);
    TrustedPerson manager = roles(mongo, loggedIn(), "OFFICE_MANAGER");

    assertThat(read(manager, ABSENCES).path("transfers").size()).isZero();
    assertThat(status(withdraw(manager, id))).isEqualTo(404);
    assertThat(status(withdraw(manager, "x"))).isEqualTo(404);
    lock(mongo, from, clock.instant());
    assertRefused(offerFor(manager, from, to, mandate), 409, "ALREADY_OFFERED");
    assertThat(read(manager, ABSENCES).path("transfers").get(0).path("byStaff").asBoolean())
        .isFalse();
    assertThat(ok(withdraw(manager, id)).path("status").asString()).isEqualTo("WITHDRAWN");
    assertRefused(withdraw(manager, id), 409, "TRANSFER_CLOSED");
    clock.advance(Duration.ofMinutes(1));

    created(offerFor(manager, from, to, mandate));
  }

  /**
   * Asks for the mandates of an account.
   *
   * @param staff the logged in person
   * @param from the account
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  private MvcResult candidates(TrustedPerson staff, TrustedPerson from) throws Exception {
    return get(staff, ABSENCES + "/candidates?from=" + from.id().value());
  }

  /**
   * Withdraws a transfer as staff.
   *
   * @param staff the logged in person
   * @param id the transfer
   * @return the result, also a refused one
   * @throws Exception if the request fails
   */
  private static MvcResult withdraw(TrustedPerson staff, String id) throws Exception {
    return staff.browser().send(MockMvcRequestBuilders.post(ABSENCES + "/" + id + "/withdrawal"));
  }

  /**
   * The status of an answer.
   *
   * @param result the result
   * @return the code
   */
  private static int status(MvcResult result) {
    return result.getResponse().getStatus();
  }

  /**
   * Who is responsible for a mandate.
   *
   * @param id the ID
   * @return the stored account
   */
  private Object owner(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found.get("ownerId");
  }
}
