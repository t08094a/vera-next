package de.vera.next.mandate;

import static de.vera.next.mandate.TransferRequests.JSON;
import static de.vera.next.mandate.TransferRequests.TRANSFERS;
import static de.vera.next.mandate.TransferRequests.assertField;
import static de.vera.next.mandate.TransferRequests.assertRefused;
import static de.vera.next.mandate.TransferRequests.created;
import static de.vera.next.mandate.TransferRequests.decide;
import static de.vera.next.mandate.TransferRequests.handOver;
import static de.vera.next.mandate.TransferRequests.lock;
import static de.vera.next.mandate.TransferRequests.offer;
import static de.vera.next.mandate.TransferRequests.offerBody;
import static de.vera.next.mandate.TransferRequests.offered;
import static de.vera.next.mandate.TransferRequests.ok;
import static de.vera.next.mandate.TransferRequests.read;
import static de.vera.next.mandate.TransferRequests.renew;
import static de.vera.next.mandate.TransferRequests.send;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

import de.vera.next.audit.ChangeAction;
import de.vera.next.audit.ChangeLog;
import de.vera.next.audit.ChangeRecord;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.UserId;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Offering mandates to another trusted person and deciding on it (049 US1 to US3; FR-001 to FR-012,
 * FR-018, FR-020 to FR-023; plan T-H1 to T-H6, T-H10, T-H11).
 */
class TransferIT extends MandateIntegrationTest {

  private static final String UNKNOWN = "AAAAAAAAAAAAAAAAAAAAAA";

  @MockitoSpyBean private SecurityEventLog securityEvents;
  @MockitoSpyBean private ChangeLog changeLog;

  /** Removes injected failures. */
  @AfterEach
  void resetSpies() {
    reset(securityEvents, target(changeLog));
  }

  /**
   * The spy behind its transaction proxy; the proxy would demand a transaction for the stubbing.
   *
   * @param bean the injected bean
   * @return the spy
   */
  private static ChangeLog target(ChangeLog bean) {
    return AopTestUtils.getUltimateTargetObject(bean);
  }

  /** The selection names all own mandates and everybody who can take them over (FR-001, FR-002). */
  @Test
  @DisplayName("Auswahl: eigene Mandate mit Name und Stand, wählbare Personen ohne sich selbst")
  void candidates() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    loggedInWithoutDetails();
    TrustedPerson locked = loggedIn();
    lock(mongo, locked, clock.instant());
    String running = createClosedMandate(from);
    String archived = createClosedMandate(from, MandateTestData.named("Archiv-Testhof"));
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String deleted = createClosedMandate(from);
    storeDirectly(deleted, new Document("status", "DELETED"));
    createClosedMandate(to);

    JsonNode found = read(from, TRANSFERS + "/candidates");

    assertThat(found)
        .isEqualTo(
            JSON.readTree(
                """
                {"mandates":[
                  {"id":"%s","number":%d,"policyholderName":"%s","status":"RUNNING",
                   "obstacles":[]},
                  {"id":"%s","number":%d,"policyholderName":"Archiv-Testhof",
                   "status":"ARCHIVED","obstacles":[]}],
                 "recipients":[{"id":"%s","name":"Test %s","phone":"+49 911 000000"}]}
                """
                    .formatted(
                        running,
                        number(running),
                        MandateTestData.NAME,
                        archived,
                        number(archived),
                        to.id().value(),
                        to.username())));
    assertThat(event("MANDATE_TRANSFERS_READ").getList("subjectIds", String.class))
        .containsExactly(running, archived);
  }

  /** An offer changes nothing about the mandates and names no member (FR-006, FR-008). */
  @Test
  @DisplayName("Anbieten: Mandate bleiben, die andere Person sieht Nummern, aber keine Namen")
  void offers() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String first = createClosedMandate(from);
    String second = createClosedMandate(from);

    JsonNode outgoing = created(offer(from, to, second, first));

    assertThat(outgoing.path("id").asString()).matches("[A-Za-z0-9_-]{22}");
    ObjectNode shown = outgoing.deepCopy().asObject();
    shown.remove("id");
    assertThat(shown)
        .isEqualTo(
            JSON.readTree(
                """
                {"direction":"OUTGOING","from":"Test %s","to":"Test %s","byStaff":false,
                 "reason":"MEMBER_MOVED","status":"OPEN","offeredAt":"2026-11-29T09:00:00Z",
                 "decidedAt":null,"mandateNumbers":[%d,%d],"keptBack":[]}
                """
                    .formatted(from.username(), to.username(), number(first), number(second))));
    JsonNode incoming = read(to, TRANSFERS).path("transfers").get(0);
    assertThat(incoming.path("direction").asString()).isEqualTo("INCOMING");
    assertThat(incoming.toString()).doesNotContain(MandateTestData.NAME, first, second);
    assertThat(read(to, TRANSFERS + "/count").path("incoming").asInt()).isEqualTo(1);
    assertThat(read(from, TRANSFERS + "/count").path("incoming").asInt()).isZero();
    assertThat(owner(first)).isEqualTo(from.id().value());
    assertThat(get(to, "/api/mandates/" + first).getResponse().getStatus()).isEqualTo(404);
    Document stored = mongo.getCollection("mandate_transfers").find().first();
    assertThat(stored).isNotNull();
    assertThat(stored.toJson()).doesNotContain(MandateTestData.NAME);
    Document event = event("MANDATE_TRANSFER_CHANGED");
    assertThat(event.getList("subjectIds", String.class))
        .containsExactly(outgoing.path("id").asString(), first, second);
    assertThat(event.get("details", Document.class).getString("action")).isEqualTo("OFFERED");
  }

  /** Without a renewed login nothing is offered (FR-006, T-H6). */
  @Test
  @DisplayName("Anbieten verlangt die erneute Anmeldung, auch nach fünf Minuten")
  void needsRenewedLogin() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String id = createClosedMandate(from);
    ObjectNode body = offerBody(to.id(), "SUCCESSION", List.of(id));

    assertRefused(send(from, TRANSFERS, body), 403, "REAUTHENTICATION_REQUIRED");
    renew(from);
    clock.advance(Duration.ofMinutes(6));
    assertRefused(send(from, TRANSFERS, body), 403, "REAUTHENTICATION_REQUIRED");

    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** Wrong values are answered at their field (FR-001 to FR-003, FR-021). */
  @Test
  @DisplayName("Eingaberegeln: Mandate, Person und Grund je mit eigenem Feldfehler")
  void validates() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    TrustedPerson incomplete = loggedInWithoutDetails();
    TrustedPerson locked = loggedIn();
    lock(mongo, locked, clock.instant());
    String id = createClosedMandate(from);
    renew(from);
    ObjectNode valid = offerBody(to.id(), "OTHER", List.of(id));

    assertField(sendWithout(from, valid, "mandateIds"), "mandateIds", "REQUIRED");
    assertField(sendWithout(from, valid, "to"), "to", "REQUIRED");
    assertField(sendWithout(from, valid, "reason"), "reason", "REQUIRED");
    assertField(
        send(from, TRANSFERS, offerBody(to.id(), "OTHER", List.of())), "mandateIds", "REQUIRED");
    assertField(
        send(from, TRANSFERS, offerBody(to.id(), "OTHER", List.of(id, id))),
        "mandateIds",
        "DUPLICATE");
    assertField(
        send(
            from,
            TRANSFERS,
            offerBody(
                to.id(),
                "OTHER",
                IntStream.range(0, 1001).mapToObj("load%018d"::formatted).toList())),
        "mandateIds",
        "TOO_MANY");
    assertField(
        send(from, TRANSFERS, offerBody(to.id(), "BECAUSE", List.of(id))), "reason", "NOT_ALLOWED");
    for (UserId refused : List.of(from.id(), incomplete.id(), locked.id(), UserId.random())) {
      assertField(
          send(from, TRANSFERS, offerBody(refused, "OTHER", List.of(id))), "to", "NOT_ALLOWED");
    }
    assertField(
        send(from, TRANSFERS, valid.deepCopy().asObject().put("to", "1-1-1-1-1")),
        "to",
        "NOT_ALLOWED");
    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** Foreign, unknown, malformed and restricted mandates cannot be told apart (T-H2). */
  @Test
  @DisplayName("Anbieten: fremde, unbekannte und eingeschränkte Mandate sind nicht zu finden")
  void foreignMandates() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String own = createClosedMandate(from);
    String foreign = createClosedMandate(to);
    String restricted = createClosedMandate(from);
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));

    for (String id : List.of(foreign, UNKNOWN, "x", "$ne", restricted)) {
      assertThat(offer(from, to, own, id).getResponse().getStatus()).isEqualTo(404);
    }

    assertThat(count("mandate_transfers", new Document())).isZero();
  }

  /** A mandate is part of one open offer at most, also with concurrent offers (FR-005, T-H5). */
  @Test
  @DisplayName("ein Mandat steht nur in einem offenen Angebot, auch bei gleichzeitigem Anbieten")
  void onceOnly() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    TrustedPerson third = loggedIn();
    String id = createClosedMandate(from);
    String other = createClosedMandate(from);
    TrustedPerson second = logInAgain(from);
    renew(from);
    renew(second);

    List<Integer> statuses =
        together(
            List.of(
                () -> send(from, TRANSFERS, offerBody(to.id(), "OTHER", List.of(id))),
                () -> send(second, TRANSFERS, offerBody(third.id(), "OTHER", List.of(id, other)))));

    assertThat(statuses).containsExactlyInAnyOrder(201, 409);
    assertRefused(
        send(from, TRANSFERS, offerBody(to.id(), "OTHER", List.of(id))), 409, "ALREADY_OFFERED");
    assertThat(count("mandate_transfers", new Document())).isEqualTo(1);
    JsonNode shown = read(from, TRANSFERS + "/candidates").path("mandates").get(0);
    assertThat(shown.path("obstacles").toString()).isEqualTo("[\"OFFERED\"]");
  }

  /** Acceptance changes the owner and nothing else, with an entry per mandate (FR-007, SC-004). */
  @Test
  @DisplayName("Annehmen: neue Zuständigkeit, Nummer und Inhalt gleich, Eintrag je Mandat")
  void accepts() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String running = createClosedMandate(from);
    String archived = createClosedMandate(from);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    final String kept = createClosedMandate(from);
    Document before = mandate(running);
    final long log = count("change_log", new Document("subjectId", running));
    String id = offered(from, to, running, archived);
    clock.advance(Duration.ofMinutes(3));

    JsonNode accepted = ok(decide(to, id, "acceptance"));

    assertThat(accepted.path("status").asString()).isEqualTo("ACCEPTED");
    assertThat(accepted.path("decidedAt").asString()).isEqualTo("2026-11-29T09:03:00Z");
    assertThat(accepted.path("keptBack").size()).isZero();
    Document after = mandate(running);
    assertThat(after.get("ownerId")).isEqualTo(to.id().value());
    assertThat(after.getDate("updatedAt")).isEqualTo(Date.from(clock.instant()));
    assertThat(after.get("version", Number.class).longValue())
        .isEqualTo(before.get("version", Number.class).longValue() + 1);
    for (Document changed : List.of(before, after)) {
      List.of("ownerId", "updatedAt", "version").forEach(changed::remove);
    }
    assertThat(after).isEqualTo(before);
    assertThat(owner(archived)).isEqualTo(to.id().value());
    assertThat(owner(kept)).isEqualTo(from.id().value());
    assertThat(count("change_log", new Document("subjectId", running))).isEqualTo(log + 1);
    assertThat(count("change_log", new Document("action", "TRANSFERRED"))).isEqualTo(2);
    Document entry =
        mongo
            .getCollection("change_log")
            .find(new Document("action", "TRANSFERRED").append("subjectId", running))
            .first();
    assertThat(entry).isNotNull();
    assertThat(entry.getList("fields", String.class))
        .containsExactly("ownerId", "transferReason", "transferredBy");
    Document event = event("MANDATE_TRANSFER_CHANGED");
    assertThat(event.getList("subjectIds", String.class)).containsExactly(id, running, archived);
    assertThat(event.get("details", Document.class).getString("action")).isEqualTo("ACCEPTED");
    assertRefused(decide(to, id, "acceptance"), 409, "TRANSFER_CLOSED");
  }

  /** Either everything changes or nothing (FR-010, T-H10). */
  @Test
  @DisplayName("ohne Eintrag im Änderungsprotokoll geht kein Mandat über, das Angebot bleibt offen")
  void allOrNothing() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String first = createClosedMandate(from);
    String second = createClosedMandate(from);
    String id = offered(from, to, first, second);
    doThrow(new IllegalStateException("change log down"))
        .when(target(changeLog))
        .record(
            argThat((ChangeRecord entry) ->
                entry != null
                    && entry.action() == ChangeAction.TRANSFERRED
                    && entry.subjectId().equals(second)));

    assertThat(decide(to, id, "acceptance").getResponse().getStatus()).isEqualTo(500);

    assertThat(owner(first)).isEqualTo(from.id().value());
    assertThat(count("change_log", new Document("action", "TRANSFERRED"))).isZero();
    assertThat(read(to, TRANSFERS + "/count").path("incoming").asInt()).isEqualTo(1);
  }

  /** Nothing is shown unless the read was recorded (FR-020). */
  @Test
  @DisplayName("ohne protokollierten Lesezugriff keine Ausgabe")
  void recordedFirst() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String id = createClosedMandate(from);
    offered(from, to, id);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.MANDATE_TRANSFERS_READ, new IllegalStateException("down")))
        .when(securityEvents)
        .record(
            argThat((SecurityEvent event) ->
                event != null && event.type() == SecurityEventType.MANDATE_TRANSFERS_READ));

    for (String path : List.of(TRANSFERS, TRANSFERS + "/candidates")) {
      MvcResult refused = get(from, path);
      assertThat(refused.getResponse().getStatus()).isEqualTo(503);
      assertThat(body(refused)).doesNotContain(MandateTestData.NAME, id);
    }
  }

  /** Open versions and drafts with unsaved input hold a mandate back (FR-004, US2). */
  @Test
  @DisplayName("offene Version und offener Entwurf: Auswahl nennt sie, Anbieten abgewiesen")
  void unsettled() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String open = createMandate(from);
    String drafted = createClosedMandate(from);
    String both = createMandate(from);
    String saved = createClosedMandate(from);
    draft(from, drafted);
    draft(from, both);
    assertThat(DraftServiceIT.saved(from, draft(from, saved), "{}").getResponse().getStatus())
        .isBetween(200, 204);

    JsonNode mandates = read(from, TRANSFERS + "/candidates").path("mandates");

    assertThat(IntStream.range(0, 4).mapToObj(i -> mandates.get(i).path("obstacles").toString()))
        .containsExactly("[\"OPEN_VERSION\"]", "[\"DRAFT\"]", "[\"OPEN_VERSION\",\"DRAFT\"]", "[]");
    for (String id : List.of(open, drafted, both)) {
      assertRefused(offer(from, to, saved, id), 409, "MANDATE_UNSETTLED");
    }
    handOver(from, to, saved);
    assertThat(count("mandate_drafts", new Document("mandateId", saved))).isZero();
    assertThat(count("mandate_drafts", new Document("mandateId", drafted))).isEqualTo(1);
  }

  /** What became unsettled after the offer stays behind, the rest changes hands (FR-009). */
  @Test
  @DisplayName("Annehmen: inzwischen ungeklärte Mandate bleiben zurück, mit Nummer und Grund")
  void keepsBack() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String fine = createClosedMandate(from);
    String opened = createClosedMandate(from);
    String drafted = createClosedMandate(from);
    String deleted = createClosedMandate(from);
    String id = offered(from, to, fine, opened, drafted, deleted);
    openVersion(from, opened);
    draft(from, drafted);
    storeDirectly(deleted, new Document("status", "DELETED"));

    JsonNode accepted = ok(decide(to, id, "acceptance"));

    assertThat(accepted.path("keptBack"))
        .isEqualTo(
            JSON.readTree(
                """
                [{"number":%d,"obstacle":"OPEN_VERSION"},{"number":%d,"obstacle":"DRAFT"},
                 {"number":%d,"obstacle":"NOT_AVAILABLE"}]
                """
                    .formatted(number(opened), number(drafted), number(deleted))));
    assertThat(owner(fine)).isEqualTo(to.id().value());
    assertThat(owner(opened)).isEqualTo(from.id().value());
    assertThat(owner(drafted)).isEqualTo(from.id().value());
    assertThat(count("mandate_drafts", new Document("mandateId", drafted))).isEqualTo(1);
    assertThat(count("change_log", new Document("action", "TRANSFERRED"))).isEqualTo(1);
    // Free again for the next offer.
    discardVersion(from, opened);
    created(offer(from, to, opened));
  }

  /** If nothing can change hands, the offer stays open (FR-009). */
  @Test
  @DisplayName("kein Mandat übertragbar: 409, Angebot bleibt offen und gilt nach der Klärung")
  void nothingTransferable() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String id = offered(from, to, mandate);
    openVersion(from, mandate);

    assertRefused(decide(to, id, "acceptance"), 409, "NOTHING_TRANSFERABLE");
    discardVersion(from, mandate);

    assertThat(ok(decide(to, id, "acceptance")).path("status").asString()).isEqualTo("ACCEPTED");
    assertThat(owner(mandate)).isEqualTo(to.id().value());
  }

  /** Refusing and withdrawing free the mandates (FR-011, US3). */
  @Test
  @DisplayName("Ablehnen und Zurückziehen: Mandate bleiben und lassen sich neu anbieten")
  void refusesAndWithdraws() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String refused = offered(from, to, mandate);

    assertThat(ok(decide(to, refused, "refusal")).path("status").asString()).isEqualTo("REFUSED");
    clock.advance(Duration.ofMinutes(1));
    String withdrawn = offered(from, to, mandate);
    assertThat(ok(decide(from, withdrawn, "withdrawal")).path("status").asString())
        .isEqualTo("WITHDRAWN");
    clock.advance(Duration.ofMinutes(1));
    String open = offered(from, to, mandate);

    assertThat(owner(mandate)).isEqualTo(from.id().value());
    JsonNode listed = read(from, TRANSFERS).path("transfers");
    assertThat(IntStream.range(0, 3).mapToObj(i -> listed.get(i).path("id").asString()))
        .containsExactly(open, withdrawn, refused);
    for (String decision : List.of("acceptance", "refusal")) {
      assertRefused(decide(to, refused, decision), 409, "TRANSFER_CLOSED");
    }
    assertRefused(decide(from, withdrawn, "withdrawal"), 409, "TRANSFER_CLOSED");
    Document stored =
        mongo.getCollection("mandate_transfers").find(new Document("_id", refused)).first();
    assertThat(stored).isNotNull();
    assertThat(stored.getDate("expiresAt").toInstant())
        .isEqualTo(stored.getDate("decidedAt").toInstant().plus(Duration.ofDays(731)));
  }

  /** Only the right person decides; for everybody else there is no such transfer (T-H1). */
  @Test
  @DisplayName("Entscheiden: falsche Person, unbekannte und falsch geformte Kennung sind 404")
  void wrongPerson() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    TrustedPerson third = loggedIn();
    String id = offered(from, to, createClosedMandate(from));

    assertThat(status(decide(from, id, "acceptance"))).isEqualTo(404);
    assertThat(status(decide(from, id, "refusal"))).isEqualTo(404);
    assertThat(status(decide(to, id, "withdrawal"))).isEqualTo(404);
    for (String decision : List.of("acceptance", "refusal", "withdrawal")) {
      assertThat(status(decide(third, id, decision))).isEqualTo(404);
      assertThat(status(decide(to, UNKNOWN, decision))).isEqualTo(404);
      assertThat(status(decide(to, "$ne", decision))).isEqualTo(404);
    }

    assertThat(read(third, TRANSFERS).path("transfers").size()).isZero();
    assertThat(read(to, TRANSFERS + "/count").path("incoming").asInt()).isEqualTo(1);
  }

  /** Accepting and withdrawing at the same time: one of them counts (T-H5). */
  @Test
  @DisplayName("gleichzeitig Annehmen und Zurückziehen: genau eines gilt")
  void decidedOnce() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    for (int round = 0; round < 5; round++) {
      String mandate = createClosedMandate(from);
      String id = offered(from, to, mandate);

      List<Integer> statuses =
          together(
              List.of(() -> decide(to, id, "acceptance"), () -> decide(from, id, "withdrawal")));

      assertThat(statuses).containsExactlyInAnyOrder(200, 409);
      boolean accepted = statuses.getFirst() == 200;
      assertThat(owner(mandate)).isEqualTo((accepted ? to : from).id().value());
    }
  }

  /**
   * Two mandates from the same form cannot belong to one person (001 FR-021): the acceptance is
   * refused instead of failing.
   */
  @Test
  @DisplayName("zwei Mandate aus demselben Formular: Annahme abgewiesen statt Fehler")
  void sameForm() throws Exception {
    TrustedPerson from = loggedIn();
    TrustedPerson to = loggedIn();
    String mandate = createClosedMandate(from);
    String own = createClosedMandate(to);
    storeDirectly(
        own, new Document("creationRequestId", mandate(mandate).get("creationRequestId")));
    String id = offered(from, to, mandate);

    assertRefused(decide(to, id, "acceptance"), 409, "NOTHING_TRANSFERABLE");

    assertThat(owner(mandate)).isEqualTo(from.id().value());
  }

  /** After 50 changes of a day the next one is refused (FR-021, T-H11). */
  @Test
  @DisplayName("nach 50 Änderungen am Tag und 300 Abrufen in 10 Minuten abgewiesen")
  void limited() throws Exception {
    TrustedPerson from = loggedIn();
    for (int i = 0; i < 50; i++) {
      assertThat(status(decide(from, UNKNOWN, "refusal"))).isEqualTo(404);
    }
    assertRefused(decide(from, UNKNOWN, "refusal"), 429, "USAGE_LIMIT_EXCEEDED");
    for (int i = 0; i < 300; i++) {
      read(from, TRANSFERS + "/count");
    }
    assertRefused(get(from, TRANSFERS), 429, "USAGE_LIMIT_EXCEEDED");
  }

  /**
   * Sends requests at the same time.
   *
   * @param requests the requests
   * @return their status codes in the same order
   * @throws Exception if a request fails
   */
  private static List<Integer> together(List<Callable<MvcResult>> requests) throws Exception {
    try (ExecutorService executor = Executors.newFixedThreadPool(requests.size())) {
      List<Integer> statuses = new ArrayList<>();
      for (Future<MvcResult> result : executor.invokeAll(requests)) {
        statuses.add(status(result.get()));
      }
      return Collections.unmodifiableList(statuses);
    }
  }

  /**
   * Sends an offer that lacks a field.
   *
   * @param person the logged in person
   * @param body a valid offer
   * @param field the field to leave out
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult sendWithout(TrustedPerson person, ObjectNode body, String field)
      throws Exception {
    ObjectNode incomplete = body.deepCopy().asObject();
    incomplete.remove(field);
    return send(person, TRANSFERS, incomplete);
  }

  /**
   * Saves a draft of the edit form.
   *
   * @param person the logged in person
   * @param mandate the mandate
   * @return the ID of the draft
   * @throws Exception if the request fails or is refused
   */
  private String draft(TrustedPerson person, String mandate) throws Exception {
    return DraftServiceIT.idOf(
        DraftServiceIT.save(
            person,
            DraftServiceIT.editDraft(
                mandate, versionOf(person, mandate), "{\"lastName\":\"Entwurf\"}")));
  }

  /**
   * Discards the open version.
   *
   * @param person the logged in owner
   * @param mandate the mandate
   * @throws Exception if the request fails or is refused
   */
  private void discardVersion(TrustedPerson person, String mandate) throws Exception {
    ok(
        postJson(
            person,
            "/api/mandates/" + mandate + "/versions/open/discard",
            "{\"version\":" + versionOf(person, mandate) + "}"));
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
   * A stored mandate.
   *
   * @param id the ID
   * @return the document
   */
  private Document mandate(String id) {
    Document found = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(found).isNotNull();
    return found;
  }

  /**
   * The number of a mandate.
   *
   * @param id the ID
   * @return the number
   */
  private int number(String id) {
    return mandate(id).getInteger("mandateNumber");
  }

  /**
   * Who is responsible for a mandate.
   *
   * @param id the ID
   * @return the stored account
   */
  private Object owner(String id) {
    return mandate(id).get("ownerId");
  }

  /**
   * The last security event of a type.
   *
   * @param type the type
   * @return the event
   */
  private Document event(String type) {
    Document found =
        mongo
            .getCollection("security_events")
            .find(new Document("type", type))
            .sort(new Document("occurredAt", -1))
            .first();
    assertThat(found).isNotNull();
    return found;
  }
}
