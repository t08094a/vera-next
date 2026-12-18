package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Integration tests of the order of the household contents by drag and drop (spec 016 FR-006a,
 * FR-006b; research R13; tasks.md T024).
 */
class MandateHouseholdOrderIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String HOUSEHOLD = "householdContents";

  private static final String FIRST = Building.FIRST_BUILDING_ID;

  /**
   * Sends {@code reorderHousehold}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param order building ID to its room IDs, in the new order
   * @return the result
   * @throws Exception if the request fails
   */
  static MvcResult reorder(
      TrustedPerson person, String id, long version, List<Map.Entry<String, List<String>>> order)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    ArrayNode buildings = body.putObject("order").putArray("buildings");
    for (Map.Entry<String, List<String>> building : order) {
      ObjectNode entry = buildings.addObject();
      entry.put("buildingId", building.getKey());
      ArrayNode rooms = entry.putArray("roomIds");
      building.getValue().forEach(rooms::add);
    }
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/household-order")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * Creates a room of the first building.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param name the name
   * @return the ID of the room
   * @throws Exception if the request fails
   */
  private String addRoom(TrustedPerson person, String id, long version, String name)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set(
        "group",
        JSON.valueToTree(new PositionGroupInput(HOUSEHOLD, "OTHER_ROOM", name, null, FIRST)));
    MvcResult result =
        person
            .browser()
            .send(
                post("/api/mandates/" + id + "/position-groups")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(body)));
    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    List<String> ids =
        JsonPath.read(body(result), "$.positionGroups[?(@.name=='" + name + "')].id");
    return ids.getFirst();
  }

  /**
   * The names of the groups under 4 in the order of the answer.
   *
   * @param result the result
   * @return the names
   * @throws Exception if reading fails
   */
  private static List<String> householdNames(MvcResult result) throws Exception {
    return JsonPath.read(
        body(result), "$.positionGroups[?(@.insuredSum=='householdContents')].name");
  }

  /** Räume eines Gebäudes umordnen; Protokoll mit Platz; Summe 4 unverändert (US2). */
  @Test
  @DisplayName("Räume per Drag & Drop umordnen: gespeichert, protokolliert, Summe unverändert")
  void reorderRooms() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String kitchen = addRoom(a, id, 0, "Küche");
    String living = addRoom(a, id, 1, "Wohnzimmer");
    String bath = addRoom(a, id, 2, "Bad");
    ObjectNode body = JSON.createObjectNode();
    body.put("version", 3);
    body.set(
        "position",
        JSON.valueToTree(
            new PositionInput(
                "GENERAL", HOUSEHOLD, "Wanne", "700", "1", null, null, null, null, null, null, null,
                null, bath)));
    a.browser()
        .send(
            post("/api/mandates/" + id + "/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));

    MvcResult result = reorder(a, id, 4, List.of(Map.entry(FIRST, List.of(bath, kitchen, living))));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat(householdNames(result))
        .containsExactly(
            "Bad",
            "Küche",
            "Wohnzimmer",
            "Sonstiges häusliches Inventar",
            "Nicht Hauseigent. o. häusliches Inventar");
    assertThat((String) JsonPath.read(body(result), "$.content.insuredSums.householdContents"))
        .isEqualTo("700.00");
    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(entries.getLast().getList("fields", String.class))
        .contains("groups." + bath + ".position", "groups." + kitchen + ".position");
  }

  /** Nur eine vollständige Liste der eigenen Gebäude und Räume wird angenommen (T-B5). */
  @Test
  @DisplayName("Fehlende, doppelte, fremde Räume oder Standardgruppen: NOT_A_PERMUTATION")
  void onlyCompleteOrders() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String kitchen = addRoom(a, id, 0, "Küche");
    String living = addRoom(a, id, 1, "Wohnzimmer");
    String misc = PositionGroup.standardGroupId(FIRST, GroupKind.HOUSEHOLD_MISC);

    for (List<String> rooms :
        List.of(
            List.of(kitchen),
            List.of(kitchen, living, kitchen),
            List.of(kitchen, living, "Q".repeat(22)),
            List.of(kitchen, living, misc))) {
      MvcResult rejected = reorder(a, id, 2, List.of(Map.entry(FIRST, rooms)));
      assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
      assertThat(body(rejected)).contains("rooms").contains("NOT_A_PERMUTATION");
    }
    MvcResult wrongBuilding =
        reorder(a, id, 2, List.of(Map.entry("Q".repeat(22), List.of(kitchen, living))));
    assertThat(wrongBuilding.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(wrongBuilding)).contains("buildings").contains("NOT_A_PERMUTATION");

    MvcResult stale = reorder(a, id, 1, List.of(Map.entry(FIRST, List.of(living, kitchen))));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);

    TrustedPerson b = loggedIn();
    MvcResult foreign = reorder(b, id, 2, List.of(Map.entry(FIRST, List.of(living, kitchen))));
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Mehrere Gebäude: Gebäude umordnen, Raum in anderes Gebäude an bestimmte Stelle, Position in
   * Standardgruppe des zweiten Gebäudes; gleiche Bezeichnung im Ziel abgelehnt (016 US3; tasks.md
   * T036).
   */
  @Test
  @DisplayName("Mehrere Gebäude: umordnen, Raum hinüberziehen, Position im zweiten Gebäude")
  void severalBuildings() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    ObjectNode building = JSON.createObjectNode();
    building.put("version", 0);
    building.putObject("building").put("name", "Altenteil");
    MvcResult added =
        a.browser()
            .send(
                post("/api/mandates/" + id + "/buildings")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(building)));
    String altenteil = JsonPath.read(body(added), "$.buildings[1].id");
    String kitchen = addRoom(a, id, 1, "Küche");
    String bath = addRoom(a, id, 2, "Bad");
    ObjectNode room = JSON.createObjectNode();
    room.put("version", 3);
    room.set(
        "group",
        JSON.valueToTree(new PositionGroupInput(HOUSEHOLD, "STUDY", "Büro", null, altenteil)));
    MvcResult study =
        a.browser()
            .send(
                post("/api/mandates/" + id + "/position-groups")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(room)));
    List<String> studyIds = JsonPath.read(body(study), "$.positionGroups[?(@.name=='Büro')].id");
    String office = studyIds.getFirst();

    String altenteilMisc = PositionGroup.standardGroupId(altenteil, GroupKind.HOUSEHOLD_MISC);
    ObjectNode position = JSON.createObjectNode();
    position.put("version", 4);
    position.set(
        "position",
        JSON.valueToTree(
            new PositionInput(
                "GENERAL",
                HOUSEHOLD,
                "Truhe",
                "250",
                "1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                altenteilMisc)));
    MvcResult chest =
        a.browser()
            .send(
                post("/api/mandates/" + id + "/positions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(position)));
    assertThat((String) JsonPath.read(body(chest), "$.positions[0].groupId"))
        .isEqualTo(altenteilMisc);

    MvcResult reordered =
        reorder(
            a,
            id,
            5,
            List.of(
                Map.entry(altenteil, List.of(office, kitchen)), Map.entry(FIRST, List.of(bath))));
    assertThat(reordered.getResponse().getStatus()).isEqualTo(200);
    assertThat(JsonPath.read(body(reordered), "$.buildings[*].name").toString())
        .isEqualTo("[\"Altenteil\",\"Wohnhaus\"]");
    assertThat(householdNames(reordered))
        .containsExactly(
            "Büro",
            "Küche",
            "Sonstiges häusliches Inventar",
            "Nicht Hauseigent. o. häusliches Inventar",
            "Bad",
            "Sonstiges häusliches Inventar",
            "Nicht Hauseigent. o. häusliches Inventar");
    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(entries.getLast().getList("fields", String.class))
        .contains("buildings." + altenteil + ".position", "groups." + kitchen + ".buildingId");

    ObjectNode loose = JSON.createObjectNode();
    loose.put("version", 6);
    loose.set(
        "position",
        JSON.valueToTree(
            new PositionInput(
                "GENERAL", HOUSEHOLD, "Kleider", "50", "1", null, null, null, null, null, null,
                null, null, null)));
    MvcResult clothes =
        a.browser()
            .send(
                post("/api/mandates/" + id + "/positions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(loose)));
    assertThat(
            JsonPath.read(body(clothes), "$.positions[?(@.title=='Kleider')].groupId").toString())
        .contains(altenteilMisc);

    addRoom(a, id, 7, "Küche");
    MvcResult now = get(a, "/api/mandates/" + id);
    List<String> firstKitchen =
        JsonPath.read(
            body(now), "$.positionGroups[?(@.name=='Küche' && @.buildingId=='" + FIRST + "')].id");
    String secondKitchen = firstKitchen.getFirst();
    // Same name in the target building is allowed; the page shows a name conflict (FR-007a).
    MvcResult sameName =
        reorder(
            a,
            id,
            8,
            List.of(
                Map.entry(altenteil, List.of(office, kitchen, secondKitchen)),
                Map.entry(FIRST, List.of(bath))));
    assertThat(sameName.getResponse().getStatus()).isEqualTo(200);
    assertThat(
            JsonPath.read(
                    body(sameName),
                    "$.positionGroups[?(@.name=='Küche' && @.buildingId=='" + altenteil + "')]")
                .toString())
        .contains(kitchen)
        .contains(secondKitchen);
  }
}
