package de.vera.next.office;

import static de.vera.next.mandate.TransferRequests.decide;
import static de.vera.next.mandate.TransferRequests.handOver;
import static de.vera.next.mandate.TransferRequests.lock;
import static de.vera.next.mandate.TransferRequests.offerFor;
import static de.vera.next.mandate.TransferRequests.offered;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.mandate.MandateTestData;
import java.time.Duration;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import tools.jackson.databind.JsonNode;

/** The notice about mandates that were handed over (049 US5; FR-019, SC-003). */
class OfficeTransferIT extends OfficeIntegrationTest {

  @MockitoSpyBean private ChangeLog changeLog;

  /** Removes injected failures. */
  @AfterEach
  void resetSpies() {
    reset(target());
  }

  /**
   * The spy behind its transaction proxy.
   *
   * @return the spy
   */
  private ChangeLog target() {
    return AopTestUtils.getUltimateTargetObject(changeLog);
  }

  /** One notice for all mandates of a transfer, processed like any other. */
  @Test
  @DisplayName("Annahme: eine Meldung mit allen Nummern; öffnen, erledigen, wieder öffnen")
  void oneNotice() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String first = createClosedMandate(from);
    String second = createClosedMandate(from);
    clock.advance(Duration.ofMinutes(1));
    handOver(from, to, first, second);
    TrustedPerson manager = manager();

    assertThat(kinds()).containsExactlyInAnyOrder("NEW_MANDATE", "NEW_MANDATE", "TRANSFERRED");
    JsonNode row = json(manager, NOTICES).path("items").get(0);
    assertThat(row.path("kind").asString()).isEqualTo("TRANSFERRED");
    assertThat(row.path("mandateState").asString()).isEqualTo("UNAVAILABLE");
    assertThat(row.path("mandateNumber").isNull()).isTrue();
    assertThat(row.path("transfer"))
        .isEqualTo(
            JSON.readTree(
                """
                {"from":"Test %s","to":"Test %s","reason":"MEMBER_MOVED","mandateNumbers":[%d,%d]}
                """
                    .formatted(from.username(), to.username(), number(first), number(second))));
    assertThat(row.toString()).doesNotContain(MandateTestData.NAME, first, second);
    String id = row.path("id").asString();
    assertThat(subjects("OFFICE_NOTICES_READ")).containsExactly(first, second);

    JsonNode opened = open(manager, id);

    assertThat(opened.path("notice").path("transfer")).isEqualTo(row.path("transfer"));
    assertThat(opened.path("version").isNull()).isTrue();
    assertThat(opened.path("certificate").asBoolean()).isFalse();
    assertThat(subjects("OFFICE_NOTICE_READ")).containsExactly(id, first, second);
    assertRefused(ask(manager, id, "Warum?"), 409, "MANDATE_NOT_AVAILABLE");
    assertThat(get(manager, NOTICES + "/" + id + "/certificate").getResponse().getStatus())
        .isEqualTo(404);
    assertThat(json(complete(manager, id)).path("status").asString()).isEqualTo("DONE");
    assertThat(subjects("OFFICE_NOTICE_CHANGED")).containsExactly(id, first, second);
    assertThat(json(reopen(manager, id)).path("status").asString()).isEqualTo("SEEN");
  }

  /** Offering, refusing and withdrawing are no news for the office. */
  @Test
  @DisplayName("Anbieten, Ablehnen und Zurückziehen melden nichts")
  void onlyAcceptance() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    decide(to, offered(from, to, mandate), "refusal");
    decide(from, offered(from, to, mandate), "withdrawal");

    assertThat(kinds()).containsExactly("NEW_MANDATE");
  }

  /** A transfer after an absence is reported too, whoever offered it. */
  @Test
  @DisplayName("Übergabe bei Ausfall meldet ebenso, mit Grund")
  void afterAbsence() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    lock(mongo, from, clock.instant());
    TrustedPerson manager = manager();
    String id = JSON.readTree(body(offerFor(manager, from, to, mandate))).path("id").asString();
    clock.advance(Duration.ofMinutes(1));
    json(decide(to, id, "acceptance"));

    assertThat(
            json(manager, NOTICES).path("items").get(0).path("transfer").path("reason").asString())
        .isEqualTo("ABSENCE");
  }

  /** Transfer and notice are stored together or not at all (046 FR-005). */
  @Test
  @DisplayName("scheitert die Übergabe, gibt es keine Meldung")
  void togetherOrNotAtAll() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String id = offered(from, to, mandate);
    doThrow(new IllegalStateException("change log down"))
        .when(target())
        .record(
            ArgumentMatchers.argThat((ChangeRecord entry) ->
                entry != null && entry.action() == ChangeAction.TRANSFERRED));

    assertThat(decide(to, id, "acceptance").getResponse().getStatus()).isEqualTo(500);

    assertThat(kinds()).containsExactly("NEW_MANDATE");
  }

  /** Queries about older notices reach whoever is responsible now (046 FR-020). */
  @Test
  @DisplayName("Rückfragen, auch schon gestellte, sieht und beantwortet die neue Person")
  void queriesMove() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    TrustedPerson manager = manager();
    String notice = onlyNotice();
    open(manager, notice);
    json(ask(manager, notice, "Welche Halle?"));
    clock.advance(Duration.ofMinutes(1));
    handOver(from, to, mandate);

    assertThat(json(from, "/api/mandates/queries").path("mandates").size()).isZero();
    assertThat(json(to, "/api/mandates/queries").path("mandates").size()).isEqualTo(1);
    String query =
        json(to, "/api/mandates/" + mandate + "/queries")
            .path("queries")
            .get(0)
            .path("id")
            .asString();
    assertThat(answer(from, mandate, query, "Nein").getResponse().getStatus()).isEqualTo(404);
    json(answer(to, mandate, query, "Die östliche."));
    assertThat(open(manager, notice).path("notice").path("trustedPerson").asString())
        .isEqualTo("Test " + to.username());
  }

  /**
   * The IDs in the last security event of a type.
   *
   * @param type the type
   * @return the IDs
   */
  private List<String> subjects(String type) {
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", type))
            .sort(new Document("occurredAt", -1))
            .first();
    assertThat(event).isNotNull();
    return event.getList("subjectIds", String.class);
  }
}
