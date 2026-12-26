package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.mongodb.client.MongoClient;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.MongoTestSupport;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Search for positions over HTTP (026 US1 to US3; FR-006 to FR-013; tasks.md T012, T023, T029). */
class PositionSearchIT extends MandateIntegrationTest {

  private static final String PATH = "/api/mandates/position-search";

  private static final String TRACTOR =
      "{\"kind\":\"VEHICLE\",\"insuredSum\":\"deadStock\",\"title\":\"Vario 724\","
          + "\"amount\":\"45000.00\",\"quantity\":\"1\",\"vehicle\":{\"registrationPlate\":"
          + "\"NEA-AB 123\",\"manufacturer\":\"Fendt\",\"vehicleType\":\"TRACTOR\"}}";

  /**
   * Searches.
   *
   * @param test the running test
   * @param person the logged in person
   * @param query the term
   * @param options further fields of the body, each with a leading comma
   * @return the answer, expected to be successful
   * @throws Exception if the request fails
   */
  static String search(
      MandateIntegrationSupport test, TrustedPerson person, String query, String options)
      throws Exception {
    MvcResult result = test.postJson(person, PATH, "{\"query\":\"" + query + "\"" + options + "}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    return body(result);
  }

  /**
   * Searches all own mandates.
   *
   * @param person the logged in person
   * @param query the term
   * @return the answer
   * @throws Exception if the request fails
   */
  private String all(TrustedPerson person, String query) throws Exception {
    return search(this, person, query, "");
  }

  /**
   * Searches one mandate.
   *
   * @param person the logged in person
   * @param id the mandate
   * @param query the term
   * @param options further fields
   * @return the answer
   * @throws Exception if the request fails
   */
  private String in(TrustedPerson person, String id, String query, String options)
      throws Exception {
    return search(this, person, query, ",\"mandateId\":\"" + id + "\"" + options);
  }

  /**
   * Adds a position.
   *
   * @param person the owner
   * @param id the mandate
   * @param position the position as JSON
   * @return the ID of the position with the same title
   * @throws Exception if the request fails
   */
  private String add(TrustedPerson person, String id, String position) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/positions",
            "{\"version\":" + versionOf(person, id) + ",\"position\":" + position + "}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    String title = JsonPath.read(position, "$.title");
    List<String> ids = JsonPath.read(body(result), "$.positions[?(@.title=='" + title + "')].id");
    return ids.getLast();
  }

  /**
   * A general position.
   *
   * @param title the title
   * @param sum the insured sum
   * @param more further fields, each with a leading comma
   * @return the JSON
   */
  private static String general(String title, String sum, String more) {
    return "{\"kind\":\"GENERAL\",\"insuredSum\":\""
        + sum
        + "\",\"title\":\""
        + title
        + "\",\"amount\":\"10.00\",\"quantity\":\"2\""
        + more
        + "}";
  }

  /**
   * Changes a position.
   *
   * @param person the owner
   * @param id the mandate
   * @param positionId the position
   * @param position the new state as JSON
   * @throws Exception if the request fails
   */
  private void change(TrustedPerson person, String id, String positionId, String position)
      throws Exception {
    MvcResult result =
        person
            .browser()
            .send(
                MockMvcRequestBuilders.put("/api/mandates/" + id + "/positions/" + positionId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"version\":"
                            + versionOf(person, id)
                            + ",\"position\":"
                            + position
                            + "}"));
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }

  /**
   * Closes the open version with a date.
   *
   * @param person the owner
   * @param id the mandate
   * @param validFrom the ISO date
   * @throws Exception if the request fails
   */
  private void close(TrustedPerson person, String id, String validFrom) throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":" + versionOf(person, id) + ",\"validFrom\":\"" + validFrom + "\"}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
  }

  /**
   * The valid input with another policyholder.
   *
   * @param name the name
   * @return the input
   */
  private static MandateInput named(String name) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        new MandateInput.PolicyholderInput(null, null, name, null),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * One value of all hits.
   *
   * @param answer the answer
   * @param field the field
   * @return the values
   */
  private static List<Object> hits(String answer, String field) {
    return JsonPath.read(answer, "$.hits[*]." + field);
  }

  /**
   * The only hit.
   *
   * @param answer the answer
   * @return its fields
   */
  private static Map<String, Object> onlyHit(String answer) {
    List<Map<String, Object>> hits = JsonPath.read(answer, "$.hits");
    assertThat(hits).as(answer).hasSize(1);
    return hits.getFirst();
  }

  /** The plate in another spelling finds one position with everything a hit shows (US1). */
  @Test
  @DisplayName("Kennzeichen in allen Mandaten: ein Treffer mit allen Angaben und Fundstelle")
  void findsPlateInAllMandates() throws Exception {
    TrustedPerson person = loggedIn();
    String huber = createMandate(person, named("Huber, Anna"));
    String tractor = add(person, huber, TRACTOR);
    closeVersion(person, huber);
    String maier = createMandate(person, named("Maier, Karl"));
    add(person, maier, general("Traktor alt", "deadStock", ""));

    String answer = all(person, "nea ab123");
    Map<String, Object> hit = onlyHit(answer);

    assertThat((Boolean) JsonPath.read(answer, "$.complete")).isTrue();
    assertThat((Integer) JsonPath.read(answer, "$.total")).isEqualTo(1);
    assertThat(hit)
        .containsEntry("mandateId", huber)
        .containsEntry("policyholderName", "Huber, Anna")
        .containsEntry("positionId", tractor)
        .containsEntry("title", "Vario 724")
        .containsEntry("amount", "45000.00")
        .containsEntry("quantity", "1")
        .containsEntry("insuredSum", "deadStock")
        .containsEntry("archived", false)
        .containsEntry("state", "CURRENT");
    assertThat(hit.get("versionNumber")).isNull();
    assertThat((String) JsonPath.read(answer, "$.hits[0].matches[0].field"))
        .isEqualTo("vehicle.registrationPlate");
    assertThat((String) JsonPath.read(answer, "$.hits[0].matches[0].text")).isEqualTo("NEA-AB 123");
    assertThat(answer).doesNotContain("iban").doesNotContain("Musterweg");
    assertThat(hits(all(person, "traktor"), "mandateId")).containsExactly(huber, maier);
    assertThat(hits(all(person, "huber traktor"), "mandateId")).containsExactly(huber);
    assertThat(hits(all(person, "huber"), "mandateId")).isEmpty();
  }

  /** In an opened mandate only its positions count, and the policyholder does not (FR-001). */
  @Test
  @DisplayName("im geöffneten Mandat nur dessen Positionen, ohne Name")
  void searchesOneMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String huber = createMandate(person, named("Huber, Anna"));
    add(person, huber, TRACTOR);
    String maier = createMandate(person, named("Maier, Karl"));
    add(person, maier, general("Traktor alt", "deadStock", ""));

    assertThat(hits(in(person, maier, "traktor", ""), "mandateId")).containsExactly(maier);
    assertThat(hits(in(person, huber, "huber traktor", ""), "mandateId")).isEmpty();
  }

  /** The internal remark is searched, but its text never leaves the server (FR-009). */
  @Test
  @DisplayName("interne Bemerkung gefunden, Text nie in der Antwort")
  void hidesInternalNote() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    add(
        person,
        id,
        general("Pflug", "deadStock", ",\"internalNote\":\"Rechnung fehlt, Wert geschätzt\""));

    String answer = all(person, "rechnung");

    assertThat((String) JsonPath.read(answer, "$.hits[0].matches[0].field"))
        .isEqualTo("internalNote");
    assertThat(answer).doesNotContain("Rechnung").doesNotContain("geschätzt");
  }

  /** Hits follow the mandate number and within a mandate the order of its page (FR-008). */
  @Test
  @DisplayName("Reihenfolge: Mandatsnummer, Summe, Position")
  void order() throws Exception {
    TrustedPerson person = loggedIn();
    String first = createMandate(person);
    add(person, first, general("Pflug C", "livestock", ""));
    add(person, first, general("Pflug B", "deadStock", ""));
    add(person, first, general("Pflug A", "deadStock", ""));
    add(person, first, general("Pflug Z", "deadStock", ",\"sortOrder\":\"1\""));
    String second = createMandate(person);
    add(person, second, general("Pflug 0", "deadStock", ""));

    assertThat(hits(all(person, "pflug"), "title"))
        .containsExactly("Pflug Z", "Pflug A", "Pflug B", "Pflug C", "Pflug 0");
  }

  /**
   * Group, room and building narrow the search and give the order; the building is named only if
   * the mandate has several (FR-002, FR-008, FR-009; T038).
   */
  @Test
  @DisplayName("Gruppe, Raum und Gebäude grenzen ein, ordnen und stehen am Treffer")
  void groupsAndBuildings() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String household = "householdContents";
    String first = JsonPath.read(body(get(person, "/api/mandates/" + id)), "$.buildings[0].id");
    String kitchen = addGroup(person, id, household, "KITCHEN", "Küche", first);
    add(person, id, general("Pflug ohne Gruppe", "deadStock", ""));
    String hall = addGroup(person, id, "deadStock", "GENERAL", "Maschinenhalle", null);
    add(person, id, general("Pflug in Halle", "deadStock", ",\"groupId\":\"" + hall + "\""));
    add(person, id, general("Schrank", household, ",\"groupId\":\"" + kitchen + "\""));

    assertThat(onlyHit(all(person, "schrank küche")))
        .containsEntry("groupName", "Küche")
        .extractingByKey("buildingName")
        .isNull();
    assertThat(hits(all(person, "pflug"), "title"))
        .containsExactly("Pflug in Halle", "Pflug ohne Gruppe");
    assertThat(onlyHit(all(person, "pflug maschinenhalle")))
        .containsEntry("title", "Pflug in Halle")
        .containsEntry("groupName", "Maschinenhalle");
    assertThat(hits(all(person, "maschinenhalle"), "title")).isEmpty();

    MvcResult building =
        postJson(
            person,
            "/api/mandates/" + id + "/buildings",
            "{\"version\":" + versionOf(person, id) + ",\"building\":{\"name\":\"Austragshaus\"}}");
    assertThat(building.getResponse().getStatus()).as(body(building)).isEqualTo(200);
    List<String> added = JsonPath.read(body(building), "$.buildings[?(@.name=='Austragshaus')].id");
    String room = addGroup(person, id, household, "BEDROOM", "Kammer", added.getFirst());
    add(person, id, general("Alter Schrank", household, ",\"groupId\":\"" + room + "\""));

    // The first building comes first, although „Alter Schrank“ would sort before „Schrank“.
    assertThat(hits(all(person, "schrank"), "title")).containsExactly("Schrank", "Alter Schrank");
    assertThat(onlyHit(all(person, "schrank austragshaus")))
        .containsEntry("title", "Alter Schrank")
        .containsEntry("groupName", "Kammer")
        .containsEntry("buildingName", "Austragshaus");
    assertThat(onlyHit(in(person, id, "schrank kammer", "")))
        .containsEntry("title", "Alter Schrank");
  }

  /**
   * Adds a group or room.
   *
   * @param person the owner
   * @param id the mandate
   * @param sum the insured sum
   * @param kind the kind
   * @param name the name
   * @param buildingId the building, null outside of the household contents
   * @return the ID of the group
   * @throws Exception if the request fails
   */
  private String addGroup(
      TrustedPerson person, String id, String sum, String kind, String name, String buildingId)
      throws Exception {
    MvcResult result =
        postJson(
            person,
            "/api/mandates/" + id + "/position-groups",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"group\":{\"insuredSum\":\""
                + sum
                + "\",\"kind\":\""
                + kind
                + "\",\"name\":\""
                + name
                + "\""
                + (buildingId == null ? "" : ",\"buildingId\":\"" + buildingId + "\"")
                + "}}");
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    List<String> ids =
        JsonPath.read(body(result), "$.positionGroups[?(@.name=='" + name + "')].id");
    return ids.getFirst();
  }

  /** Archived mandates only if asked for; terminated ones are marked (FR-007, FR-010). */
  @Test
  @DisplayName("archivierte nur auf Wunsch, Kündigung am Treffer")
  void archivedAndTerminated() throws Exception {
    TrustedPerson person = loggedIn();
    String archived = createMandate(person);
    add(person, archived, general("Pflug", "deadStock", ""));
    closeVersion(person, archived);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    String terminated = createMandate(person);
    add(person, terminated, general("Pflug", "deadStock", ""));
    closeVersion(person, terminated);
    storeDirectly(
        terminated,
        new Document(
            "termination", new Document("kind", "ORDINARY").append("endsOn", "2026-12-31")));

    Map<String, Object> hit = onlyHit(all(person, "pflug"));
    assertThat(hit)
        .containsEntry("mandateId", terminated)
        .containsEntry("terminationKind", "ORDINARY")
        .containsEntry("terminationEndsOn", "2026-12-31")
        .containsEntry("state", "CURRENT");
    String both = search(this, person, "pflug", ",\"includeArchived\":true");
    assertThat(hits(both, "mandateId")).containsExactly(archived, terminated);
    assertThat(hits(both, "archived")).containsExactly(true, false);
    assertThat(hits(in(person, archived, "pflug", ""), "archived")).containsExactly(true);
  }

  /** Restricted and deleted mandates are never found (FR-007). */
  @Test
  @DisplayName("eingeschränkte und gelöschte Mandate nie gefunden")
  void neverRestricted() throws Exception {
    TrustedPerson person = loggedIn();
    String restricted = createMandate(person);
    add(person, restricted, general("Pflug", "deadStock", ""));
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    String deleted = createMandate(person);
    add(person, deleted, general("Pflug", "deadStock", ""));
    storeDirectly(deleted, new Document("status", "DELETED"));

    String answer =
        search(this, person, "pflug", ",\"includeArchived\":true,\"includeEarlierVersions\":true");

    assertThat((Integer) JsonPath.read(answer, "$.total")).isZero();
    assertThat((Boolean) JsonPath.read(answer, "$.complete")).isTrue();
  }

  /** An unreadable mandate makes the result incomplete, never an empty complete one (FR-013). */
  @Test
  @DisplayName("unlesbares Mandat: unvollständig")
  void unreadable() throws Exception {
    TrustedPerson person = loggedIn();
    String broken = createMandate(person);
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));

    assertThat((Boolean) JsonPath.read(all(person, "pflug"), "$.complete")).isFalse();
    assertThat((Boolean) JsonPath.read(in(person, broken, "pflug", ""), "$.complete")).isFalse();
  }

  /** A damaged old version only matters if it is searched (FR-006, FR-013). */
  @Test
  @DisplayName("beschädigte frühere Version: nur unvollständig, wenn sie durchsucht wird")
  void damagedOldVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    add(person, id, general("Pflug", "deadStock", ""));
    closeVersion(person, id);
    openVersion(person, id);
    add(person, id, general("Anhänger", "deadStock", ""));
    closeVersion(person, id);
    // The application role may not change closed versions.
    try (MongoClient admin = MongoTestSupport.openAdministratorClient()) {
      admin
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("mandate_versions")
          .updateOne(
              new Document("mandateId", id).append("number", 1),
              new Document("$set", new Document("content", new Binary(new byte[64]))));
    }

    for (String options : List.of("", ",\"versionNumber\":2")) {
      String answer = in(person, id, "pflug", options);
      assertThat(hits(answer, "title")).as(options).containsExactly("Pflug");
      assertThat((Boolean) JsonPath.read(answer, "$.complete")).as(options).isTrue();
    }
    for (String options : List.of(",\"includeEarlierVersions\":true", ",\"versionNumber\":1")) {
      assertThat((Boolean) JsonPath.read(in(person, id, "pflug", options), "$.complete"))
          .as(options)
          .isFalse();
    }
    // A version that does not exist stays a 404, whatever the state of the others.
    MvcResult unknown =
        postJson(
            person, PATH, "{\"query\":\"pflug\",\"mandateId\":\"" + id + "\",\"versionNumber\":0}");
    assertThat(unknown.getResponse().getStatus()).isEqualTo(404);
  }

  /** One event per search with the mandates of the hits, also without hits (FR-015). */
  @Test
  @DisplayName("ein Ereignis je Suche mit den gezeigten Mandaten")
  void recordsSearch() throws Exception {
    TrustedPerson person = loggedIn();
    String with = createMandate(person);
    add(person, with, general("Pflug", "deadStock", ""));
    add(person, with, general("Pflug 2", "deadStock", ""));
    String without = createMandate(person);

    all(person, "pflug");
    all(person, "nichts dergleichen");
    in(person, without, "pflug", "");

    List<Document> events =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "POSITION_SEARCHED"))
            .sort(new Document("_id", 1))
            .into(new java.util.ArrayList<>());
    assertThat(events).hasSize(3);
    assertThat(events)
        .filteredOn(event -> event.containsKey("subjectIds"))
        .extracting(event -> event.getList("subjectIds", String.class))
        .containsExactlyInAnyOrder(List.of(with), List.of(without));
    assertThat(events)
        .allSatisfy(event -> assertThat(event.get("userId")).isEqualTo(person.id().value()));
  }

  /** What the draft adds, changes and removes is marked; nothing insured is missing (US2). */
  @Test
  @DisplayName("Entwurf: neu, geändert, entfernt gekennzeichnet; entfernte öffnet Version 1")
  void marksDraft() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String trailer = add(person, id, general("Anhänger", "deadStock", ""));
    String plough = add(person, id, general("Pflug alt", "deadStock", ""));
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, trailer, versionOf(person, id));
    change(person, id, plough, general("Pflug neu", "deadStock", ""));
    add(person, id, general("Egge", "deadStock", ""));

    assertThat(onlyHit(all(person, "egge"))).containsEntry("state", "DRAFT_ADDED");
    assertThat(onlyHit(all(person, "pflug neu"))).containsEntry("state", "DRAFT_CHANGED");
    assertThat(onlyHit(all(person, "pflug alt")))
        .containsEntry("state", "DRAFT_CHANGED")
        .containsEntry("versionNumber", 1);
    assertThat(onlyHit(all(person, "anhänger")))
        .containsEntry("state", "DRAFT_REMOVED")
        .containsEntry("versionNumber", 1);
    // „Pflug“ matches both states of one position: it appears once, as in the draft (FR-006).
    assertThat(onlyHit(all(person, "pflug"))).containsEntry("title", "Pflug neu");
    // In the opened draft only the draft is searched.
    assertThat(hits(in(person, id, "anhänger", ""), "title")).isEmpty();
    assertThat(onlyHit(in(person, id, "anhänger", ",\"includeEarlierVersions\":true")))
        .containsEntry("state", "DRAFT_REMOVED");
  }

  /** A version that applies later does not hide what is insured today (FR-006). */
  @Test
  @DisplayName("künftig gültige Version: gilt ab, entfällt ab")
  void marksFutureVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String trailer = add(person, id, general("Anhänger", "deadStock", ""));
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, trailer, versionOf(person, id));
    add(person, id, general("Pflug", "deadStock", ""));
    close(person, id, "2027-02-01");

    assertThat(onlyHit(all(person, "pflug")))
        .containsEntry("state", "VALID_FROM")
        .containsEntry("stateDate", "2027-02-01");
    assertThat(onlyHit(all(person, "anhänger")))
        .containsEntry("state", "ENDS_ON")
        .containsEntry("stateDate", "2027-02-01")
        .containsEntry("versionNumber", 1);
  }

  /** Earlier versions only if asked for, with the last version and the end (US3). */
  @Test
  @DisplayName("frühere Versionen auf Wunsch: nicht mehr versichert, frühere Fassung")
  void earlierVersions() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person, named("Huber, Anna"));
    String trailer = add(person, id, general("Anhänger", "deadStock", ""));
    String tractor = add(person, id, TRACTOR);
    closeVersion(person, id);
    openVersion(person, id);
    removePosition(person, id, trailer, versionOf(person, id));
    change(person, id, tractor, TRACTOR.replace("NEA-AB 123", "AN-XY 9"));
    closeVersion(person, id);
    String earlier = ",\"includeEarlierVersions\":true";

    assertThat(hits(all(person, "anhänger"), "title")).isEmpty();
    assertThat(onlyHit(search(this, person, "anhänger", earlier)))
        .containsEntry("state", "NO_LONGER_INSURED")
        .containsEntry("stateVersion", 1)
        .containsEntry("stateDate", "2026-11-29")
        .containsEntry("versionNumber", 1);
    assertThat(onlyHit(search(this, person, "neaab123", earlier)))
        .containsEntry("state", "EARLIER_VERSION")
        .containsEntry("stateVersion", 1)
        .containsEntry("versionNumber", 1);
    assertThat(onlyHit(search(this, person, "vario", earlier))).containsEntry("state", "CURRENT");
    // The opened version 1 marks the end also without the option (research R4).
    assertThat(onlyHit(in(person, id, "anhänger", ",\"versionNumber\":1")))
        .containsEntry("state", "NO_LONGER_INSURED")
        .containsEntry("versionNumber", 1);
    // From version 1 only older versions are added, so the new plate of version 2 is not found.
    assertThat(hits(in(person, id, "anxy9", ",\"versionNumber\":1" + earlier), "title")).isEmpty();
    storeDirectly(id, new Document("status", "ARCHIVED"));
    assertThat(onlyHit(search(this, person, "anhänger", earlier + ",\"includeArchived\":true")))
        .containsEntry("archived", true)
        .containsEntry("state", "NO_LONGER_INSURED");
  }

  /** More than 60 searches in 10 minutes are refused; refused inputs count (FR-017). */
  @Test
  @DisplayName("61. Suche in 10 Minuten → 429, auch abgewiesene Eingaben zählen")
  void limitsSearches() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 30; i++) {
      all(person, "pflug");
      assertThat(postJson(person, PATH, "{\"query\":\"x\"}").getResponse().getStatus())
          .isEqualTo(422);
    }

    MvcResult refused = postJson(person, PATH, "{\"query\":\"pflug\"}");
    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(body(refused)).contains("USAGE_LIMIT_EXCEEDED");
    assertThat(get(person, "/api/mandates").getResponse().getStatus()).isEqualTo(200);

    clock.advance(Duration.ofMinutes(10));
    all(person, "pflug");
  }

  /** Bodies that cannot be read count too, so they cannot flood the log (FR-017). */
  @Test
  @DisplayName("unlesbare Anfragen zählen zur Grenze und füllen das Protokoll nicht")
  void limitsMalformedSearches() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 60; i++) {
      String json = i % 2 == 0 ? "{\"query\":\"pflug\",\"owner\":\"x\"}" : "";
      assertThat(postJson(person, PATH, json).getResponse().getStatus()).isEqualTo(400);
    }

    MvcResult refused = postJson(person, PATH, "{\"query\":\"pflug\",\"owner\":\"x\"}");

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED"))).isEqualTo(60);
    assertThat(postJson(person, PATH, "{\"query\":\"pflug\"}").getResponse().getStatus())
        .isEqualTo(429);
  }
}
