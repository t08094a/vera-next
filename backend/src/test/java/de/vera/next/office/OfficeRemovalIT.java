package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** End of mandates at the office (046 US3; FR-006, FR-007, FR-019; plan T-G6). */
class OfficeRemovalIT extends OfficeIntegrationTest {

  /** Recording, revoking and correcting a termination report. */
  @Test
  @DisplayName("Kündigung, Rücknahme, erneute Kündigung und „irrtümlich erfasst“ melden je einmal")
  void terminations() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);

    terminate(person, id, "2026-09-30");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":%d,\"receivedOn\":\"2026-10-10\"}".formatted(versionOf(person, id))));
    terminate(person, id, "2026-09-29");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination/error",
            "{\"version\":%d,\"confirmed\":true}".formatted(versionOf(person, id))));

    assertThat(kinds())
        .containsExactlyInAnyOrder(
            "NEW_MANDATE", "TERMINATED", "TERMINATION_LIFTED", "TERMINATED", "TERMINATION_LIFTED");
    assertThat(stored()).allMatch(notice -> notice.getInteger("versionNumber") == 1);
  }

  /** The exclusion replaces a termination and is reported again. */
  @Test
  @DisplayName("Ausschluss nach einer Kündigung meldet erneut; die Meldung zeigt den Ausschluss")
  void exclusion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    terminate(person, id, "2026-09-30");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination",
            """
            {"version":%d,"confirmed":true,"archivesImmediately":true,"kind":"NON_PAYMENT",
             "endsOn":"2026-11-29"}
            """
                .formatted(versionOf(person, id))));

    assertThat(kinds()).containsExactlyInAnyOrder("NEW_MANDATE", "TERMINATED", "TERMINATED");
    JsonNode notice = open(manager(), stored().getLast().getString("_id"));
    assertThat(notice.path("termination"))
        .isEqualTo(
            JSON.readTree(
                """
                {"kind":"NON_PAYMENT","receivedOn":null,"endsOn":"2026-11-29"}
                """));
  }

  /**
   * Setting a terminated mandate to 0,00 € closes a version; revoking the termination lifts it (045
   * FR-013). The next version is compared with the one that counts, not with the lifted one.
   */
  @Test
  @DisplayName("Mandat auf 0,00 €: Reduzierung; nach der Rücknahme gilt die Version als aufgehoben")
  void setToZeroAndLifted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    terminate(person, id, "2026-11-20");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/zero-version",
            "{\"version\":%d,\"confirmed\":true,\"validFrom\":\"%s\"}"
                .formatted(versionOf(person, id), berlinToday())));
    TrustedPerson manager = manager();
    String zeroed = stored().getLast().getString("_id");

    assertThat(kinds()).containsExactlyInAnyOrder("NEW_MANDATE", "TERMINATED", "DECREASE");
    JsonNode version = open(manager, zeroed).path("version");
    assertThat(version.path("number").asInt()).isEqualTo(2);
    assertThat(version.path("totalSumAfter").asString()).isEqualTo("0.00");
    assertThat(version.path("liftedAt").isNull()).isTrue();
    String totalBefore = version.path("totalSumBefore").asString();

    clock.advance(Duration.ofMinutes(1));
    Instant revoked = clock.instant();
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination/revocation",
            "{\"version\":%d,\"receivedOn\":\"%s\"}"
                .formatted(versionOf(person, id), berlinToday())));

    Document lifting = stored().getLast();
    assertThat(lifting.getString("kind")).isEqualTo("TERMINATION_LIFTED");
    assertThat(lifting.getInteger("versionNumber")).isEqualTo(1);
    JsonNode lifted = open(manager, zeroed);
    assertThat(Instant.parse(lifted.path("version").path("liftedAt").asString()))
        .isEqualTo(revoked);
    assertThat(lifted.path("termination").isNull()).isTrue();
    assertThat(lifted.path("certificate").asBoolean()).isTrue();

    clock.advance(Duration.ofMinutes(1));
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "600.00");
    closeVersion(person, id);
    JsonNode next = open(manager, stored().getLast().getString("_id")).path("version");
    assertThat(next.path("number").asInt()).isEqualTo(3);
    assertThat(next.path("totalSumBefore").asString()).isEqualTo(totalBefore);
    assertThat(next.path("sums"))
        .isEqualTo(
            JSON.readTree(
                """
                [{"field":"deadStock","before":"0.00","after":"600.00"}]
                """));
  }

  /** Without a closed version there is nothing to report. */
  @Test
  @DisplayName("Kündigung und Löschung ohne abgeschlossene Version melden nichts")
  void nothingWithoutVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    terminate(person, id, "2026-09-30");
    accepted(
        postJson(
            person,
            "/api/mandates/" + id + "/termination/error",
            "{\"version\":%d,\"confirmed\":true}".formatted(versionOf(person, id))));
    delete(person, id);

    assertThat(stored()).isEmpty();
  }

  /** An objection replaces the notices of the mandate by one that names only its number. */
  @Test
  @DisplayName("Widerspruch ersetzt die Meldungen durch „Mandat gelöscht“ mit der Nummer")
  void objection() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-25");
    String other = createClosedMandate(person);
    int number =
        mongo
            .getCollection("mandates")
            .find(new Document("_id", id))
            .first()
            .getInteger("mandateNumber");
    clock.advance(Duration.ofMinutes(1));

    MvcResult objected =
        postJson(
            person,
            "/api/mandates/" + id + "/objection",
            "{\"version\":%d,\"confirmed\":true,\"receivedOn\":\"2026-11-28\"}"
                .formatted(versionOf(person, id)));
    assertThat(objected.getResponse().getStatus()).as(body(objected)).isEqualTo(204);

    assertThat(count("office_notices", new Document("mandateId", id))).isEqualTo(1);
    assertThat(count("office_notices", new Document("mandateId", other))).isEqualTo(1);
    Document removed = stored().getLast();
    assertThat(removed.keySet())
        .containsExactlyInAnyOrder(
            "_id", "mandateId", "mandateNumber", "kind", "occurredAt", "status");
    TrustedPerson manager = manager();
    JsonNode answer = open(manager, removed.getString("_id"));
    assertThat(answer.path("notice").path("kind").asString()).isEqualTo("MANDATE_REMOVED");
    assertThat(answer.path("notice").path("mandateState").asString()).isEqualTo("UNAVAILABLE");
    assertThat(answer.path("notice").path("mandateNumber").asInt()).isEqualTo(number);
    assertThat(answer.path("notice").path("policyholderName").isNull()).isTrue();
    assertThat(answer.path("version").isNull()).isTrue();
    assertThat(answer.path("certificate").asBoolean()).isFalse();
    accepted(complete(manager, removed.getString("_id")));
  }

  /** An erroneous creation is reported like an objection. */
  @Test
  @DisplayName("Fehlanlage mit Meldung: „Mandat gelöscht“")
  void erroneousCreation() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);

    delete(person, id);

    assertThat(kinds()).containsExactly("MANDATE_REMOVED");
  }

  /** A restricted mandate is no longer shown, but its notice can be completed (FR-019). */
  @Test
  @DisplayName("eingeschränktes Mandat: keine Inhalte, kein Schein, erledigbar")
  void restricted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    restrict(id);
    TrustedPerson manager = manager();
    String notice = onlyNotice();

    JsonNode row = json(manager, NOTICES).path("items").get(0);
    JsonNode details = open(manager, notice);

    for (JsonNode shown : List.of(row, details.path("notice"))) {
      assertThat(shown.path("mandateState").asString()).isEqualTo("UNAVAILABLE");
      for (String field :
          List.of("mandateNumber", "policyholderName", "trustedPerson", "totalSum")) {
        assertThat(shown.path(field).isNull()).as(field).isTrue();
      }
    }
    assertThat(details.path("version").isNull()).isTrue();
    assertThat(details.path("termination").isNull()).isTrue();
    assertThat(details.path("certificate").asBoolean()).isFalse();
    assertThat(get(manager, NOTICES + "/" + notice + "/certificate").getResponse().getStatus())
        .isEqualTo(404);
    accepted(complete(manager, notice));
  }

  /** Done notices end after two years, open ones never (FR-019). */
  @Test
  @DisplayName("erledigt: Ablauf nach 731 Tagen; wieder offen: kein Ablauf")
  void expiry() throws Exception {
    TrustedPerson person = loggedIn();
    createClosedMandate(person);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);

    Instant done = clock.instant();
    accepted(complete(manager, notice));
    assertThat(stored().getFirst().getDate("expiresAt"))
        .isEqualTo(Date.from(done.plus(Duration.ofDays(731))));

    accepted(reopen(manager, notice));
    assertThat(stored().getFirst().keySet()).doesNotContain("expiresAt", "doneBy", "doneAt");
    assertThat(
            mongo.getCollection("office_notices").listIndexes().into(new java.util.ArrayList<>()))
        .anyMatch(index ->
            index.get("key", Document.class).containsKey("expiresAt")
                && ((Number) index.get("expireAfterSeconds")).longValue() == 0);
  }

  /**
   * Deletes an erroneously created mandate.
   *
   * @param person the owner
   * @param id the mandate
   * @throws Exception if the request fails or is refused
   */
  private void delete(TrustedPerson person, String id) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/deletion",
            "{\"version\":%d,\"confirmed\":true}".formatted(versionOf(person, id)));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(204);
  }

  /**
   * Checks that a request was accepted.
   *
   * @param result the result
   * @throws Exception if the body cannot be read
   */
  private static void accepted(MvcResult result) throws Exception {
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }
}
