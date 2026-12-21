package de.vera.next.mandate.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.HarvestInput;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.WrappedDataKey;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Integration tests of harvest value positions (spec 014 US1; tasks.md T010; research R1, R2). */
class MandateHarvestIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private DataProtector protector;

  /**
   * A harvest value position.
   *
   * @param insuredSum the sum
   * @param harvest the harvest inputs
   * @return the input
   */
  private static PositionInput harvest(String insuredSum, HarvestInput harvest) {
    return new PositionInput(
        "HARVEST", insuredSum, null, null, null, null, null, null, null, null, null, null, harvest);
  }

  /**
   * Grain inputs.
   *
   * @param area the area in ha
   * @param yieldPerHectare the yield in dt per ha
   * @param price the price in € per dt
   * @return the inputs
   */
  private static HarvestInput grain(String area, String yieldPerHectare, String price) {
    return new HarvestInput("GRAIN", area, yieldPerHectare, null, null, price);
  }

  /**
   * A general position.
   *
   * @param insuredSum the sum
   * @param title the title
   * @return the input
   */
  private static PositionInput general(String insuredSum, String title) {
    return new PositionInput(
        "GENERAL", insuredSum, title, "500", "1", null, null, null, null, null, null, null, null);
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
  private static MvcResult add(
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
   * Sends {@code updatePosition}.
   *
   * @param person the person
   * @param id the mandate
   * @param positionId the position
   * @param version the version
   * @param position the position
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult change(
      TrustedPerson person, String id, String positionId, long version, PositionInput position)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("position", JSON.valueToTree(position));
    body.put("confirmDetailsRemoval", true);
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/positions/" + positionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * Reads a text of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if reading fails
   */
  private static @Nullable String text(MvcResult result, String path) throws Exception {
    return JsonPath.read(body(result), path);
  }

  /**
   * The valid input, optionally for an optierendes mandate.
   *
   * @param vatDeductible whether the mandate is optierend
   * @return the input
   */
  private static MandateInput input(@Nullable Boolean vatDeductible) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        vatDeductible,
        v.insuredSums());
  }

  /**
   * Stores positions directly, as legacy data that the API no longer accepts would be.
   *
   * @param id the mandate
   * @param positions the positions
   */
  private void storeLegacy(String id, List<Position> positions) {
    Document stored = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(stored).isNotNull();
    ContentProtection protection = new ContentProtection(protector);
    StoredContent current = protection.decrypt(MandateDocument.fromBson(stored));
    MandateContent content = current.content().withPositions(positions);
    byte[] ciphertext =
        protection.encrypt(
            new StoredContent(content, current.totals()),
            WrappedDataKey.of(stored.get("dataKey", Binary.class).getData()),
            id);
    storeDirectly(id, new Document("content", new Binary(ciphertext)));
  }

  /** Anlegen und Ändern berechnen den Betrag; Summe 1 folgt; Änderungsprotokoll mit Angaben. */
  @Test
  @DisplayName("Anlegen und Ändern berechnen den Betrag; Summe 1 folgt; Protokoll mit Angaben")
  void createAndChange() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult created = add(a, id, 0, harvest("harvestValue", grain("12.5", "70", "18.4")));
    assertThat(created.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(created, "$.content.insuredSums.harvestValue")).isEqualTo("16100.00");
    assertThat(text(created, "$.positions[0].title")).isEqualTo("Getreide");
    assertThat(text(created, "$.positions[0].amount")).isEqualTo("16100.00");
    assertThat(text(created, "$.positions[0].harvest.cropType")).isEqualTo("GRAIN");
    assertThat(text(created, "$.positions[0].harvest.unroundedAmount")).isNull();
    String positionId = text(created, "$.positions[0].id");

    MvcResult changed =
        change(a, id, positionId, 1, harvest("harvestValue", grain("10", "70", "18.4")));
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(changed, "$.content.insuredSums.harvestValue")).isEqualTo("12880.00");

    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new ArrayList<>());
    assertThat(entries).hasSize(2);
    assertThat(entries.get(0).getList("fields", String.class))
        .contains(
            "positions." + positionId + ".harvest.cropType",
            "positions." + positionId + ".harvest.price");
    assertThat(entries.get(1).getList("fields", String.class))
        .contains("positions." + positionId + ".harvest.area", "insuredSums.harvestValue");
  }

  /** Erntewert nur unter Summe 1, unter Summe 1 nur Erntewert. */
  @Test
  @DisplayName("Erntewert nur unter Summe 1; unter Summe 1 nur Erntewert")
  void kindPerSum() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult general = add(a, id, 0, general("harvestValue", "Weizen"));
    assertThat(general.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(general)).contains("\"kind\"").contains("KIND_NOT_ALLOWED");

    MvcResult elsewhere = add(a, id, 0, harvest("deadStock", grain("1", "1", "1")));
    assertThat(elsewhere.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(elsewhere)).contains("insuredSum").contains("KIND_NOT_ALLOWED");
  }

  /** Bestehende allgemeine und Maschinen-Positionen unter Summe 1 bleiben bearbeitbar. */
  @Test
  @DisplayName(
      "Bestehende Positionen anderer Art unter Summe 1 bleiben änder-, verschieb- und löschbar")
  void legacyPositionsStayEditable() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    Instant now = Instant.parse("2026-12-01T10:00:00Z");
    String generalId = UUID.randomUUID().toString();
    String machineId = UUID.randomUUID().toString();
    storeLegacy(
        id,
        List.of(
            new Position(
                generalId,
                PositionKind.GENERAL,
                "harvestValue",
                "Weizen",
                new BigDecimal("8000"),
                1,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                now),
            new Position(
                machineId,
                PositionKind.MACHINE,
                "harvestValue",
                "Mähdrescher",
                new BigDecimal("90000"),
                1,
                null,
                null,
                null,
                null,
                null,
                null,
                new MachineDetails("Claas", null, null, null, null, null),
                null,
                null,
                now)));

    MvcResult renamed = change(a, id, generalId, 0, general("harvestValue", "Weizen alt"));
    assertThat(renamed.getResponse().getStatus()).isEqualTo(200);

    PositionInput machine =
        new PositionInput(
            "MACHINE",
            "deadStock",
            "Mähdrescher",
            // Below the value limit of single items (019), so no single item details are needed.
            "45000",
            "1",
            null,
            null,
            null,
            null,
            null,
            new PositionInput.MachineInput("Claas", null, null, null, null, null),
            null,
            null);
    MvcResult moved = change(a, id, machineId, 1, machine);
    assertThat(moved.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(moved, "$.content.insuredSums.harvestValue")).isEqualTo("500.00");

    MvcResult backAgain =
        change(
            a,
            id,
            machineId,
            2,
            new PositionInput(
                "MACHINE",
                "harvestValue",
                "Mähdrescher",
                "90000",
                "1",
                null,
                null,
                null,
                null,
                null,
                new PositionInput.MachineInput("Claas", null, null, null, null, null),
                null,
                null));
    assertThat(backAgain.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(backAgain)).contains("KIND_NOT_ALLOWED");

    MvcResult removed =
        a.browser()
            .send(delete("/api/mandates/" + id + "/positions/" + generalId).param("version", "2"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
  }

  /** Optierendes Mandat: auf volle 50 € aufgerundet, ungerundeter Wert in der Antwort. */
  @Test
  @DisplayName("Optierendes Mandat rundet auf 50 € auf und zeigt den ungerundeten Wert")
  void vatDeductibleRoundsToFifty() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, input(Boolean.TRUE));

    MvcResult created = add(a, id, 0, harvest("harvestValue", grain("12.5", "70", "18.41")));
    assertThat(created.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(created, "$.positions[0].amount")).isEqualTo("16150.00");
    assertThat(text(created, "$.positions[0].harvest.unroundedAmount")).isEqualTo("16108.75");
    assertThat(text(created, "$.content.insuredSums.harvestValue")).isEqualTo("16150.00");
  }

  /** Zu großer Betrag wird abgewiesen. */
  @Test
  @DisplayName("Zu großer Betrag wird mit TOO_LARGE abgewiesen")
  void tooLarge() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult result =
        add(a, id, 0, harvest("harvestValue", grain("99999999.99", "99999999.99", "2")));
    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(result)).contains("TOO_LARGE");
  }
}
