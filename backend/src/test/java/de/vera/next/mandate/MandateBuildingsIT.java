package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.web.BuildingInput;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Integration tests of the buildings (spec 016 US3, FR-006 to FR-009, FR-013; tasks.md T035). */
class MandateBuildingsIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String HOUSEHOLD = "householdContents";

  private static final String FIRST = Building.FIRST_BUILDING_ID;

  /**
   * Sends a request with a body.
   *
   * @param person the person
   * @param method POST or PUT
   * @param path the path
   * @param version the version
   * @param key the key of the payload
   * @param payload the payload
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult send(
      TrustedPerson person, String method, String path, long version, String key, Object payload)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set(key, JSON.valueToTree(payload));
    var builder = "POST".equals(method) ? post(path) : put(path);
    return person
        .browser()
        .send(
            builder.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
  }

  /**
   * Sends {@code createBuilding}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param name the name
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addBuilding(TrustedPerson person, String id, long version, String name)
      throws Exception {
    return send(
        person,
        "POST",
        "/api/mandates/" + id + "/buildings",
        version,
        "building",
        new BuildingInput(name));
  }

  /**
   * Sends {@code deleteBuilding}.
   *
   * @param person the person
   * @param id the mandate
   * @param buildingId the building
   * @param version the version
   * @param confirm whether the contents may be deleted
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult removeBuilding(
      TrustedPerson person, String id, String buildingId, long version, boolean confirm)
      throws Exception {
    return person
        .browser()
        .send(
            delete("/api/mandates/" + id + "/buildings/" + buildingId)
                .param("version", Long.toString(version))
                .param("confirmContentsDeleted", Boolean.toString(confirm)));
  }

  /**
   * Sends {@code createPositionGroup} for a room.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param name the name
   * @param buildingId the building
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addRoom(
      TrustedPerson person, String id, long version, String name, String buildingId)
      throws Exception {
    return send(
        person,
        "POST",
        "/api/mandates/" + id + "/position-groups",
        version,
        "group",
        new PositionGroupInput(HOUSEHOLD, "KITCHEN", name, null, buildingId));
  }

  /**
   * Sends {@code createPosition} under 4.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param title the title
   * @param groupId the group, or null
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addPosition(
      TrustedPerson person, String id, long version, String title, @Nullable String groupId)
      throws Exception {
    return send(
        person,
        "POST",
        "/api/mandates/" + id + "/positions",
        version,
        "position",
        new PositionInput(
            "GENERAL", HOUSEHOLD, title, "100", "1", null, null, null, null, null, null, null, null,
            groupId));
  }

  /**
   * Reads a text of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value as text
   * @throws Exception if reading fails
   */
  private static String text(MvcResult result, String path) throws Exception {
    Object value = JsonPath.read(body(result), path);
    return String.valueOf(value);
  }

  /** Anlegen: am Ende, mit zwei Standardgruppen; Bezeichnung eindeutig; Protokoll (FR-006). */
  @Test
  @DisplayName("Gebäude anlegen: am Ende, mit Standardgruppen, eindeutig, protokolliert")
  void create() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult added = addBuilding(a, id, 0, "Altenteil");
    assertThat(added.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(added, "$.buildings[*].name")).isEqualTo("[\"Wohnhaus\",\"Altenteil\"]");
    String altenteil = text(added, "$.buildings[1].id");
    assertThat(text(added, "$.positionGroups[?(@.buildingId=='" + altenteil + "')].id"))
        .isEqualTo(
            "[\""
                + PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_MISC)
                + "\",\""
                + PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_NON_OWNER)
                + "\"]");

    MvcResult duplicate = addBuilding(a, id, 1, "ALTENTEIL");
    assertThat(duplicate.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(duplicate)).contains("name").contains("DUPLICATE");

    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(entries.getLast().getList("fields", String.class))
        .contains("buildings." + altenteil + ".name", "buildings." + altenteil + ".position");
  }

  /** Höchstens 20 Gebäude (FR-013). */
  @Test
  @DisplayName("21. Gebäude: TOO_MANY")
  void atMostTwenty() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    for (int i = 1; i < Building.MAX_BUILDINGS; i++) {
      assertThat(addBuilding(a, id, i - 1, "Gebäude " + i).getResponse().getStatus())
          .isEqualTo(200);
    }
    MvcResult tooMany = addBuilding(a, id, Building.MAX_BUILDINGS - 1, "Gebäude 20");
    assertThat(tooMany.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(tooMany)).contains("buildings").contains("TOO_MANY");
  }

  /** Umbenennen behält Räume und Positionen (US3 Szenario 4). */
  @Test
  @DisplayName("Gebäude umbenennen: Räume und Positionen bleiben zugeordnet")
  void rename() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    addRoom(a, id, 0, "Küche", FIRST);

    MvcResult renamed =
        send(
            a,
            "PUT",
            "/api/mandates/" + id + "/buildings/" + FIRST,
            1,
            "building",
            new BuildingInput("Haupthaus"));

    assertThat(renamed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(renamed, "$.buildings[0].name")).isEqualTo("Haupthaus");
    assertThat(text(renamed, "$.positionGroups[?(@.name=='Küche')].buildingId")).contains(FIRST);
    MvcResult unknown =
        send(
            a,
            "PUT",
            "/api/mandates/" + id + "/buildings/" + "Q".repeat(22),
            2,
            "building",
            new BuildingInput("X"));
    assertThat(unknown.getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Löschen: letztes Gebäude nie; mit Positionen nur mit Bestätigung, dann mit Räumen, Gruppen,
   * Positionen; danach ist das nächste das erste Gebäude (FR-009, SC-006).
   */
  @Test
  @DisplayName("Gebäude löschen: letztes nie, mit Positionen nur bestätigt, Summe 4 kleiner")
  void remove() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult last = removeBuilding(a, id, FIRST, 0, true);
    assertThat(last.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(last)).contains("buildings").contains("LAST_BUILDING");

    String altenteil = text(addBuilding(a, id, 0, "Altenteil"), "$.buildings[1].id");
    addPosition(a, id, 1, "Sofa", null);
    String kitchen = text(addRoom(a, id, 2, "Küche", FIRST), "$.positionGroups[0].id");
    addPosition(a, id, 3, "Herd", kitchen);
    addPosition(
        a, id, 4, "Truhe", PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_MISC));

    MvcResult unconfirmed = removeBuilding(a, id, FIRST, 5, false);
    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconfirmed)).contains("building").contains("CONFIRMATION_REQUIRED");

    MvcResult removed = removeBuilding(a, id, FIRST, 5, true);
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(removed, "$.buildings[*].name")).isEqualTo("[\"Altenteil\"]");
    assertThat(text(removed, "$.positions[*].title")).isEqualTo("[\"Truhe\"]");
    assertThat(text(removed, "$.content.insuredSums.householdContents")).isEqualTo("100.00");
    assertThat(text(removed, "$.positionGroups[?(@.insuredSum=='householdContents')].buildingId"))
        .doesNotContain(FIRST);

    MvcResult next = addPosition(a, id, 6, "Kleider", null);
    assertThat(text(next, "$.positions[?(@.title=='Kleider')].groupId"))
        .contains(PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_MISC));

    MvcResult empty = removeBuilding(a, id, altenteil, 7, false);
    assertThat(body(empty)).contains("LAST_BUILDING");
  }

  /** Gleicher Raumname in zwei Gebäuden; Raum per Gebäude verschieben (FR-007, FR-008). */
  @Test
  @DisplayName("Gleicher Raumname in zwei Gebäuden; Raum wandert mit Positionen ans Ende")
  void roomsInTwoBuildings() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String altenteil = text(addBuilding(a, id, 0, "Altenteil"), "$.buildings[1].id");
    String kitchen = text(addRoom(a, id, 1, "Küche", FIRST), "$.positionGroups[0].id");
    assertThat(addRoom(a, id, 2, "Küche", altenteil).getResponse().getStatus()).isEqualTo(200);
    addRoom(a, id, 3, "Bad", altenteil);
    addPosition(a, id, 4, "Herd", kitchen);

    // Same name in the target building is allowed; the page shows a name conflict (FR-007a).
    MvcResult moved =
        send(
            a,
            "PUT",
            "/api/mandates/" + id + "/position-groups/" + kitchen,
            5,
            "group",
            new PositionGroupInput(HOUSEHOLD, "KITCHEN", "Küche", null, altenteil));
    assertThat(moved.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(moved, "$.positionGroups[?(@.buildingId=='" + altenteil + "')].name"))
        .isEqualTo(
            "[\"Küche\",\"Bad\",\"Küche\",\"Sonstiges häusliches Inventar\","
                + "\"Nicht Hauseigent. o. häusliches Inventar\"]");
    assertThat(text(moved, "$.positions[0].groupId")).isEqualTo(kitchen);
  }

  /** Fremdes Mandat und veraltete Version (T-B1, V15.4). */
  @Test
  @DisplayName("Gebäude: fremdes Mandat 404, veraltete Version 409")
  void ownAndCurrent() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    assertThat(addBuilding(a, id, 1, "Altenteil").getResponse().getStatus()).isEqualTo(409);
    TrustedPerson b = loggedIn();
    assertThat(addBuilding(b, id, 0, "Altenteil").getResponse().getStatus()).isEqualTo(404);
    assertThat(removeBuilding(b, id, FIRST, 0, true).getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Gebäude mit den letzten Positionen unter 4 gelöscht: Summe 4 zeigt 0,00; mit verbleibenden
   * Positionen im anderen Gebäude deren Summe (spec 017 US1 Szenario 2).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Gebäude mit den letzten Positionen gelöscht: Summe 4 0,00")
  void lastPositionsRemovedWithBuilding() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String altenteil = text(addBuilding(a, id, 0, "Altenteil"), "$.buildings[1].id");
    addPosition(a, id, 1, "Sofa", null);
    addPosition(
        a, id, 2, "Truhe", PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_MISC));

    MvcResult oneLeft = removeBuilding(a, id, altenteil, 3, true);
    assertThat(oneLeft.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(oneLeft, "$.content.insuredSums.householdContents")).isEqualTo("100.00");

    String other = createMandate(a);
    String barn = text(addBuilding(a, other, 0, "Scheune"), "$.buildings[1].id");
    addPosition(
        a, other, 1, "Kiste", PositionGroup.standardGroupId(barn, GroupKind.HOUSEHOLD_MISC));

    MvcResult none = removeBuilding(a, other, barn, 2, true);
    assertThat(none.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(none, "$.content.insuredSums.householdContents")).isEqualTo("0.00");
    assertThat(text(none, "$.totalSumNew")).isEqualTo("3400.00");
  }
}
