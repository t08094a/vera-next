package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.RetentionTestMandates;
import de.vera.next.mandate.internal.web.PositionGroupInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.protection.DataProtector;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Integration tests of the position groups (spec 015; tasks.md T008, T017, T020). */
class MandatePositionGroupsIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String HOUSEHOLD = "householdContents";

  /** ID of „Sonstiges häusliches Inventar“ of the first building. */
  private static final String FIRST_MISC =
      PositionGroup.standardGroupId(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC);

  @Autowired private DataProtector protector;

  /**
   * A general position.
   *
   * @param sum the insured sum
   * @param title the title
   * @param amount the amount
   * @param groupId the group, or null
   * @return the input
   */
  private static PositionInput position(
      String sum, String title, String amount, @Nullable String groupId) {
    return new PositionInput(
        "GENERAL", sum, title, amount, "1", null, null, null, null, null, null, null, null,
        groupId);
  }

  /**
   * A room of the first building.
   *
   * @param kind the kind
   * @param name the name
   * @return the input
   */
  private static PositionGroupInput room(String kind, String name) {
    return new PositionGroupInput(HOUSEHOLD, kind, name, null, Building.FIRST_BUILDING_ID);
  }

  /**
   * Sends {@code createPositionGroup}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param group the group
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addGroup(
      TrustedPerson person, String id, long version, PositionGroupInput group) throws Exception {
    return person
        .browser()
        .send(
            post("/api/mandates/" + id + "/position-groups")
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupBody(version, group)));
  }

  /**
   * Sends {@code updatePositionGroup}.
   *
   * @param person the person
   * @param id the mandate
   * @param groupId the group
   * @param version the version
   * @param group the group
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult changeGroup(
      TrustedPerson person, String id, String groupId, long version, PositionGroupInput group)
      throws Exception {
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/position-groups/" + groupId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(groupBody(version, group)));
  }

  /**
   * Sends {@code deletePositionGroup}.
   *
   * @param person the person
   * @param id the mandate
   * @param groupId the group
   * @param version the version
   * @param confirm whether the positions may stay without group
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult removeGroup(
      TrustedPerson person, String id, String groupId, long version, boolean confirm)
      throws Exception {
    return person
        .browser()
        .send(
            delete("/api/mandates/" + id + "/position-groups/" + groupId)
                .param("version", Long.toString(version))
                .param("confirmPositionsDeleted", Boolean.toString(confirm)));
  }

  /**
   * The body of a group request.
   *
   * @param version the version
   * @param group the group
   * @return the JSON
   */
  private static String groupBody(long version, PositionGroupInput group) {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("group", JSON.valueToTree(group));
    return JSON.writeValueAsString(body);
  }

  /**
   * Sends {@code createPosition}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param position the position
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addPosition(
      TrustedPerson person, String id, long version, PositionInput position) throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("position", JSON.valueToTree(position));
    return person
        .browser()
        .send(
            post("/api/mandates/" + id + "/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * Reads a value of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if reading fails
   */
  private static Object read(MvcResult result, String path) throws Exception {
    return JsonPath.read(body(result), path);
  }

  /**
   * Neues und altes Mandat (Inhalt aus 015) zeigen ein Gebäude „Wohnhaus“ mit zwei Standardgruppen
   * (016 FR-001, FR-002, FR-004; tasks.md T010).
   */
  @Test
  @DisplayName("Neues und altes Mandat: ein Gebäude „Wohnhaus“, zwei Standardgruppen")
  void buildingAndStandardGroups() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult fresh = get(a, "/api/mandates/" + id);
    assertThat(read(fresh, "$.buildings[*].name").toString()).isEqualTo("[\"Wohnhaus\"]");
    assertThat((String) read(fresh, "$.buildings[0].id")).isEqualTo(Building.FIRST_BUILDING_ID);
    assertThat(
            read(fresh, "$.positionGroups[?(@.insuredSum=='householdContents')].kind").toString())
        .isEqualTo("[\"HOUSEHOLD_MISC\",\"HOUSEHOLD_NON_OWNER\"]");
    assertThat(
            read(fresh, "$.positionGroups[?(@.insuredSum=='householdContents')].buildingId")
                .toString())
        .contains(Building.FIRST_BUILDING_ID);

    addPosition(a, id, 0, position(HOUSEHOLD, "Kleider", "400", null));
    addGroup(a, id, 1, new PositionGroupInput("deadStock", "CATTLE_STABLE", "Rinderstall", null));
    Document stored = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    storeDirectly(
        id, new Document("content", RetentionTestMandates.contentAsBefore016(protector, stored)));

    MvcResult old = get(a, "/api/mandates/" + id);
    assertThat(old.getResponse().getStatus()).isEqualTo(200);
    assertThat(read(old, "$.buildings[*].name").toString()).isEqualTo("[\"Wohnhaus\"]");
    assertThat((String) read(old, "$.positions[0].groupId")).isEqualTo(FIRST_MISC);
    assertThat((String) read(old, "$.content.insuredSums.householdContents")).isEqualTo("400.00");
    assertThat(read(old, "$.positionGroups[?(@.insuredSum=='deadStock')].buildingId").toString())
        .isEqualTo("[null]");
  }

  /**
   * Standardgruppen lassen sich weder anlegen noch ändern noch löschen (016 FR-003, SC-006;
   * tasks.md T013).
   */
  @Test
  @DisplayName("Standardgruppen: anlegen, ändern und löschen abgelehnt")
  void standardGroupsAreFixed() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult created =
        addGroup(
            a,
            id,
            0,
            new PositionGroupInput(
                HOUSEHOLD, "HOUSEHOLD_MISC", "Sonstiges häusliches Inventar", null));
    assertThat(created.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(created)).contains("kind").contains("KIND_NOT_ALLOWED");

    MvcResult renamed = changeGroup(a, id, FIRST_MISC, 0, room("KITCHEN", "Küche"));
    assertThat(renamed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(renamed)).contains("group").contains("STANDARD_GROUP");

    MvcResult removed = removeGroup(a, id, FIRST_MISC, 0, true);
    assertThat(removed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(removed)).contains("group").contains("STANDARD_GROUP");

    MvcResult unchanged = get(a, "/api/mandates/" + id);
    assertThat(read(unchanged, "$.positionGroups[*].kind").toString())
        .isEqualTo("[\"HOUSEHOLD_MISC\",\"HOUSEHOLD_NON_OWNER\"]");
    assertThat((Integer) read(unchanged, "$.version")).isZero();
  }

  /**
   * Räume neben den Standardgruppen: Gebäude muss existieren, Bezeichnung je Gebäude eindeutig auch
   * gegenüber den Standardgruppen, Position wandert aus „Sonstiges“ in einen Raum (016 US2;
   * tasks.md T023).
   */
  @Test
  @DisplayName("Räume neben den Standardgruppen: Gebäude, Bezeichnung, Verschieben einer Position")
  void roomsBesideStandardGroups() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult unknown =
        addGroup(
            a, id, 0, new PositionGroupInput(HOUSEHOLD, "KITCHEN", "Küche", null, "Q".repeat(22)));
    assertThat(unknown.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unknown)).contains("buildingId").contains("UNKNOWN_BUILDING");

    MvcResult sameAsStandard =
        addGroup(a, id, 0, room("OTHER_ROOM", "sonstiges häusliches inventar"));
    assertThat(sameAsStandard.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(sameAsStandard)).contains("name").contains("DUPLICATE");

    // Two rooms with the same name in one building are allowed (FR-007, Jochen 2026-12-18).
    assertThat(addGroup(a, id, 0, room("KITCHEN", "Küche")).getResponse().getStatus())
        .isEqualTo(200);
    MvcResult secondKitchen = addGroup(a, id, 1, room("KITCHEN", "KÜCHE"));
    assertThat(secondKitchen.getResponse().getStatus()).isEqualTo(200);
    assertThat(read(secondKitchen, "$.positionGroups[?(@.kind=='KITCHEN')].id").toString())
        .contains(",");
    MvcResult current = get(a, "/api/mandates/" + id);
    String firstKitchen = (String) read(current, "$.positionGroups[0].id");
    MvcResult renamedToStandard =
        changeGroup(
            a, id, firstKitchen, 2, room("KITCHEN", "Nicht Hauseigent. o. häusliches Inventar"));
    assertThat(body(renamedToStandard)).contains("DUPLICATE");

    MvcResult sortOrder =
        addGroup(
            a,
            id,
            0,
            new PositionGroupInput(HOUSEHOLD, "KITCHEN", "Küche", "2", Building.FIRST_BUILDING_ID));
    assertThat(body(sortOrder)).contains("sortOrder").contains("NOT_ALLOWED");

    MvcResult living = addGroup(a, id, 2, room("LIVING_ROOM", "Wohnzimmer"));
    List<String> livingIds =
        JsonPath.read(body(living), "$.positionGroups[?(@.name=='Wohnzimmer')].id");
    String livingId = livingIds.getFirst();
    MvcResult sofa = addPosition(a, id, 3, position(HOUSEHOLD, "Sofa", "900", null));
    String sofaId = (String) read(sofa, "$.positions[0].id");
    assertThat((String) read(sofa, "$.positions[0].groupId")).isEqualTo(FIRST_MISC);

    MvcResult moved =
        a.browser()
            .send(
                put("/api/mandates/" + id + "/positions/" + sofaId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(positionBody(4, position(HOUSEHOLD, "Sofa", "900", livingId))));
    assertThat(moved.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(moved, "$.positions[0].groupId")).isEqualTo(livingId);
    assertThat((String) read(moved, "$.content.insuredSums.householdContents")).isEqualTo("900.00");
  }

  /**
   * The body of a position request.
   *
   * @param version the version
   * @param position the position
   * @return the JSON
   */
  private static String positionBody(long version, PositionInput position) {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("position", JSON.valueToTree(position));
    body.put("confirmDetailsRemoval", false);
    return JSON.writeValueAsString(body);
  }

  /** Räume anlegen, Positionen zuordnen; Summe bleibt die Summe aller Positionen (US1). */
  @Test
  @DisplayName("Räume anlegen und Positionen zuordnen; Summe unverändert, Protokoll")
  void roomsAndAssignment() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult living = addGroup(a, id, 0, room("LIVING_ROOM", "Wohnzimmer"));
    assertThat(living.getResponse().getStatus()).isEqualTo(200);
    String livingId = (String) read(living, "$.positionGroups[0].id");
    assertThat((String) read(living, "$.positionGroups[0].kind")).isEqualTo("LIVING_ROOM");

    MvcResult kids = addGroup(a, id, 1, room("CHILDRENS_ROOM", "Kinderzimmer"));
    assertThat(kids.getResponse().getStatus()).isEqualTo(200);
    // A new room comes last among the rooms, before the standard groups (016 FR-006b).
    assertThat(read(kids, "$.positionGroups[*].name").toString())
        .isEqualTo(
            "[\"Wohnzimmer\",\"Kinderzimmer\",\"Sonstiges häusliches Inventar\","
                + "\"Nicht Hauseigent. o. häusliches Inventar\"]");

    MvcResult sofa = addPosition(a, id, 2, position(HOUSEHOLD, "Sofa", "1500", livingId));
    assertThat(sofa.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(sofa, "$.positions[0].groupId")).isEqualTo(livingId);
    MvcResult loose = addPosition(a, id, 3, position(HOUSEHOLD, "Teppich", "500", null));
    assertThat((String) read(loose, "$.content.insuredSums.householdContents"))
        .isEqualTo("2000.00");

    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(entries.get(0).getList("fields", String.class))
        .contains("groups." + livingId + ".name", "groups." + livingId + ".kind");
    assertThat(entries.get(2).getList("fields", String.class))
        .anyMatch(field -> field.endsWith(".groupId"));
  }

  /** Prüfungen beim Anlegen und Zuordnen (FR-001 bis FR-004, FR-010). */
  @Test
  @DisplayName("Gruppen: Summe, Art, Bezeichnung, Grenze und Zuordnung werden geprüft")
  void rulesAreEnforced() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult stable =
        addGroup(
            a, id, 0, new PositionGroupInput("deadStock", "CATTLE_STABLE", "Rinderstall", null));
    assertThat(stable.getResponse().getStatus()).isEqualTo(200);
    String stableId = (String) read(stable, "$.positionGroups[0].id");

    MvcResult duplicate =
        addGroup(a, id, 1, new PositionGroupInput("deadStock", "GENERAL", "RINDERSTALL", null));
    assertThat(duplicate.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(duplicate)).contains("name").contains("DUPLICATE");

    MvcResult singleValue =
        addGroup(a, id, 1, new PositionGroupInput("precautionaryCover", "GENERAL", "X", null));
    assertThat(body(singleValue)).contains("GROUPS_NOT_ALLOWED");

    MvcResult wrongKind =
        addGroup(a, id, 1, new PositionGroupInput("deadStock", "KITCHEN", "Küche", null));
    assertThat(body(wrongKind)).contains("KIND_NOT_ALLOWED");

    MvcResult free =
        addGroup(a, id, 1, new PositionGroupInput("livestock", "GENERAL", "Milchvieh", null));
    assertThat(free.getResponse().getStatus()).isEqualTo(200);

    MvcResult otherSum = addPosition(a, id, 2, position(HOUSEHOLD, "Sofa", "100", stableId));
    assertThat(otherSum.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(otherSum)).contains("groupId").contains("GROUP_NOT_IN_SUM");

    for (int i = 2; i < 50; i++) {
      MvcResult added =
          addGroup(a, id, i, new PositionGroupInput("deadStock", "GENERAL", "Gruppe " + i, null));
      assertThat(added.getResponse().getStatus()).isEqualTo(200);
    }
    MvcResult tooMany =
        addGroup(a, id, 50, new PositionGroupInput("deadStock", "GENERAL", "Gruppe 50", null));
    assertThat(tooMany.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(tooMany)).contains("TOO_MANY");
  }

  /** Ändern und Löschen; die Positionen der Gruppe werden mitgelöscht (US3, FR-007). */
  @Test
  @DisplayName("Gruppe ändern und löschen; ihre Positionen werden mitgelöscht, Summe neu")
  void changeAndRemove() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult kitchen = addGroup(a, id, 0, room("KITCHEN", "Küche"));
    String kitchenId = (String) read(kitchen, "$.positionGroups[0].id");

    MvcResult renamed = changeGroup(a, id, kitchenId, 1, room("KITCHEN", "Wohnküche"));
    assertThat(renamed.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(renamed, "$.positionGroups[0].name")).isEqualTo("Wohnküche");

    MvcResult moved =
        changeGroup(
            a, id, kitchenId, 2, new PositionGroupInput("deadStock", "GENERAL", "Küche", null));
    assertThat(body(moved)).contains("IMMUTABLE");

    addPosition(a, id, 2, position(HOUSEHOLD, "Herd", "800", kitchenId));
    addPosition(a, id, 3, position(HOUSEHOLD, "Kühlschrank", "700", kitchenId));

    addPosition(a, id, 4, position(HOUSEHOLD, "Sofa", "300", null));

    MvcResult unconfirmed = removeGroup(a, id, kitchenId, 5, false);
    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconfirmed)).contains("CONFIRMATION_REQUIRED");

    MvcResult removed = removeGroup(a, id, kitchenId, 5, true);
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat(read(removed, "$.positionGroups[*].kind").toString())
        .isEqualTo("[\"HOUSEHOLD_MISC\",\"HOUSEHOLD_NON_OWNER\"]");
    assertThat(read(removed, "$.positions[*].title").toString()).isEqualTo("[\"Sofa\"]");
    assertThat((String) read(removed, "$.content.insuredSums.householdContents"))
        .isEqualTo("300.00");

    assertThat(removeGroup(a, id, kitchenId, 6, true).getResponse().getStatus()).isEqualTo(404);
  }

  /** Eine Änderung des Mandats behält die Gruppen; fremde Mandate sind nicht zugänglich. */
  @Test
  @DisplayName("Mandatsänderung behält die Gruppen; fremdes Mandat 404; alte Version 409")
  void groupsSurviveAndAreOwn() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    addGroup(a, id, 0, room("CELLAR", "Keller"));

    updateMandate(a, id, 1, MandateTestData.valid());
    MvcResult read = get(a, "/api/mandates/" + id);
    assertThat((String) read(read, "$.positionGroups[0].name")).isEqualTo("Keller");

    MvcResult stale = addGroup(a, id, 0, room("ATTIC", "Dach"));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);

    TrustedPerson b = loggedIn();
    MvcResult foreign = addGroup(b, id, 2, room("ATTIC", "Dachboden"));
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
  }

  /**
   * Raum unter 4 bzw. Gruppe unter 2a mit den letzten Positionen löschen: die Summe zeigt 0,00
   * (spec 017 US1 Szenario 2, SC-004).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Raum oder Gruppe mit den letzten Positionen gelöscht: Summe 0,00")
  void lastPositionsRemovedWithGroup() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String kitchenId =
        (String) read(addGroup(a, id, 0, room("KITCHEN", "Küche")), "$.positionGroups[0].id");
    MvcResult stable =
        addGroup(
            a, id, 1, new PositionGroupInput("deadStock", "CATTLE_STABLE", "Rinderstall", null));
    List<String> stableIds =
        JsonPath.read(body(stable), "$.positionGroups[?(@.insuredSum=='deadStock')].id");
    String stableId = stableIds.getFirst();
    addPosition(a, id, 2, position(HOUSEHOLD, "Herd", "800", kitchenId));
    MvcResult filled = addPosition(a, id, 3, position("deadStock", "Melkstand", "5000", stableId));
    assertThat((String) read(filled, "$.content.insuredSums.householdContents"))
        .isEqualTo("800.00");
    assertThat((String) read(filled, "$.content.insuredSums.deadStock")).isEqualTo("5000.00");

    MvcResult noKitchen = removeGroup(a, id, kitchenId, 4, true);
    assertThat(noKitchen.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(noKitchen, "$.content.insuredSums.householdContents"))
        .isEqualTo("0.00");

    MvcResult noStable = removeGroup(a, id, stableId, 5, true);
    assertThat(noStable.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(noStable, "$.content.insuredSums.deadStock")).isEqualTo("0.00");
    assertThat((String) read(noStable, "$.totalSumNew")).isEqualTo("3400.00");
  }
}
