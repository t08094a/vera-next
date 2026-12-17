package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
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

/** Integration tests of the position groups (spec 015; tasks.md T008, T017, T020). */
class MandatePositionGroupsIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String HOUSEHOLD = "householdContents";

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
                .param("confirmPositionsUngrouped", Boolean.toString(confirm)));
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

  /** Räume anlegen, Positionen zuordnen; Summe bleibt die Summe aller Positionen (US1). */
  @Test
  @DisplayName("Räume anlegen und Positionen zuordnen; Summe unverändert, Protokoll")
  void roomsAndAssignment() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult living =
        addGroup(a, id, 0, new PositionGroupInput(HOUSEHOLD, "LIVING_ROOM", "Wohnzimmer", null));
    assertThat(living.getResponse().getStatus()).isEqualTo(200);
    String livingId = (String) read(living, "$.positionGroups[0].id");
    assertThat((String) read(living, "$.positionGroups[0].kind")).isEqualTo("LIVING_ROOM");

    MvcResult kids =
        addGroup(
            a, id, 1, new PositionGroupInput(HOUSEHOLD, "CHILDRENS_ROOM", "Kinderzimmer", "1"));
    assertThat(kids.getResponse().getStatus()).isEqualTo(200);
    // Sort order 1 comes first.
    assertThat((String) read(kids, "$.positionGroups[0].name")).isEqualTo("Kinderzimmer");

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

  /** Ändern und Löschen; Positionen bleiben ohne Gruppe erhalten (US3, FR-007, SC-003). */
  @Test
  @DisplayName("Gruppe ändern und löschen; Positionen bleiben ohne Gruppe, Summe gleich")
  void changeAndRemove() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult kitchen =
        addGroup(a, id, 0, new PositionGroupInput(HOUSEHOLD, "KITCHEN", "Küche", null));
    String kitchenId = (String) read(kitchen, "$.positionGroups[0].id");

    MvcResult renamed =
        changeGroup(
            a, id, kitchenId, 1, new PositionGroupInput(HOUSEHOLD, "KITCHEN", "Wohnküche", "2"));
    assertThat(renamed.getResponse().getStatus()).isEqualTo(200);
    assertThat((String) read(renamed, "$.positionGroups[0].name")).isEqualTo("Wohnküche");
    assertThat((String) read(renamed, "$.positionGroups[0].sortOrder")).isEqualTo("2");

    MvcResult moved =
        changeGroup(
            a, id, kitchenId, 2, new PositionGroupInput("deadStock", "GENERAL", "Küche", null));
    assertThat(body(moved)).contains("IMMUTABLE");

    addPosition(a, id, 2, position(HOUSEHOLD, "Herd", "800", kitchenId));
    MvcResult withPositions =
        addPosition(a, id, 3, position(HOUSEHOLD, "Kühlschrank", "700", kitchenId));
    String sum = (String) read(withPositions, "$.content.insuredSums.householdContents");

    MvcResult unconfirmed = removeGroup(a, id, kitchenId, 4, false);
    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconfirmed)).contains("CONFIRMATION_REQUIRED");

    MvcResult removed = removeGroup(a, id, kitchenId, 4, true);
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat((List<?>) read(removed, "$.positionGroups")).isEmpty();
    assertThat((List<?>) read(removed, "$.positions")).hasSize(2);
    assertThat((List<?>) read(removed, "$.positions[*].groupId")).containsOnlyNulls();
    assertThat((String) read(removed, "$.content.insuredSums.householdContents")).isEqualTo(sum);

    assertThat(removeGroup(a, id, kitchenId, 5, true).getResponse().getStatus()).isEqualTo(404);
  }

  /** Eine Änderung des Mandats behält die Gruppen; fremde Mandate sind nicht zugänglich. */
  @Test
  @DisplayName("Mandatsänderung behält die Gruppen; fremdes Mandat 404; alte Version 409")
  void groupsSurviveAndAreOwn() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    addGroup(a, id, 0, new PositionGroupInput(HOUSEHOLD, "CELLAR", "Keller", null));

    updateMandate(a, id, 1, MandateTestData.valid());
    MvcResult read = get(a, "/api/mandates/" + id);
    assertThat((String) read(read, "$.positionGroups[0].name")).isEqualTo("Keller");

    MvcResult stale = addGroup(a, id, 0, new PositionGroupInput(HOUSEHOLD, "ATTIC", "Dach", null));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);

    TrustedPerson b = loggedIn();
    MvcResult foreign =
        addGroup(b, id, 2, new PositionGroupInput(HOUSEHOLD, "ATTIC", "Dachboden", null));
    assertThat(foreign.getResponse().getStatus()).isEqualTo(404);
  }
}
