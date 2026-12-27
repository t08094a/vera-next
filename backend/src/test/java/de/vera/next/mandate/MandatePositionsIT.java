package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.OrphanPhotoCleanup;
import de.vera.next.mandate.internal.PositionGroup;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.PositionInput;
import de.vera.next.mandate.internal.web.PositionInput.MachineInput;
import de.vera.next.mandate.internal.web.PositionInput.MeasureInput;
import de.vera.next.mandate.internal.web.PositionInput.VehicleInput;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Date;
import java.util.List;
import javax.imageio.ImageIO;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Integration tests of the positions and their photos (spec 010; tasks.md T006 to T009, T017). */
class MandatePositionsIT extends MandateIntegrationTest {

  @Autowired private OrphanPhotoCleanup orphans;

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /**
   * A general position of Totes Inventar.
   *
   * @param title the title
   * @param amount the amount
   * @param quantity the quantity
   * @return the input
   */
  private static PositionInput general(String title, String amount, String quantity) {
    return new PositionInput(
        "GENERAL",
        "deadStock",
        title,
        amount,
        quantity,
        null,
        "Beschreibung",
        "intern",
        "extern",
        null,
        null,
        null,
        null);
  }

  /**
   * A vehicle position of Totes Inventar.
   *
   * @return the input
   */
  private static PositionInput tractor() {
    return new PositionInput(
        "VEHICLE",
        "deadStock",
        "Traktor",
        "45000",
        "1",
        "1",
        null,
        null,
        null,
        new VehicleInput("a-bc 123", "Fendt", "Vario", "TRACTOR", "2019-04-01", null),
        null,
        null,
        null);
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
   * @param confirm the confirmation to remove details
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult change(
      TrustedPerson person,
      String id,
      String positionId,
      long version,
      PositionInput position,
      boolean confirm)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("position", JSON.valueToTree(position));
    body.put("confirmDetailsRemoval", confirm);
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/positions/" + positionId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /**
   * 024: the most positions of a mandate come from the check limits; one more is refused.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("024: Höchstzahl der Positionen aus den Prüfgrenzen")
  void maxPositionsFromSettings() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    mongo
        .getCollection("organisation")
        .insertOne(
            new org.bson.Document("_id", "sum_limits")
                .append("version", 1L)
                .append("clearanceMaxPercent", "15")
                .append("maxPositions", 2));
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "100");
    addGeneralPosition(person, id, versionOf(person, id), "livestock", "200");

    MvcResult third =
        postJson(
            person,
            "/api/mandates/" + id + "/positions",
            "{\"version\":"
                + versionOf(person, id)
                + ",\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":\"livestock\","
                + "\"title\":\"Dritte\",\"amount\":\"300\",\"quantity\":\"1\"}}");

    assertThat(third.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(third)).contains("positions").contains("TOO_MANY");
  }

  /**
   * Sends {@code uploadPositionPhoto}.
   *
   * @param person the person
   * @param id the mandate
   * @param positionId the position
   * @param version the version
   * @param bytes the image
   * @param type the content type
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult upload(
      TrustedPerson person,
      String id,
      String positionId,
      long version,
      byte[] bytes,
      MediaType type)
      throws Exception {
    return person
        .browser()
        .send(
            put("/api/mandates/" + id + "/positions/" + positionId + "/photo")
                .param("version", Long.toString(version))
                .contentType(type)
                .content(bytes));
  }

  /**
   * A JPEG.
   *
   * @param width the width
   * @param height the height
   * @return the bytes
   * @throws Exception if writing fails
   */
  private static byte[] jpeg(int width, int height) throws Exception {
    BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    Graphics2D g = image.createGraphics();
    g.setColor(Color.GREEN);
    g.fillRect(0, 0, width, height);
    g.dispose();
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ImageIO.write(image, "jpeg", out);
    return out.toByteArray();
  }

  /**
   * Reads an integer of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if reading fails
   */
  private static long number(MvcResult result, String path) throws Exception {
    return ((Number) JsonPath.read(body(result), path)).longValue();
  }

  /**
   * Reads a text of the answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if reading fails
   */
  private static String text(MvcResult result, String path) throws Exception {
    return JsonPath.read(body(result), path);
  }

  /** Positionen bilden die Summe; Gesamtsummen fortgeschrieben; Reihenfolge nach FR-006. */
  @Test
  @DisplayName("Positionen bilden die Summe; Gesamtsummen fortgeschrieben; Reihenfolge nach FR-006")
  void positionsFormTheSum() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult first = add(a, id, 0, general("Mähwerk", "12500", "2"));
    assertThat(first.getResponse().getStatus()).isEqualTo(200);
    assertThat(number(first, "$.version")).isEqualTo(1);
    assertThat(text(first, "$.content.insuredSums.deadStock")).isEqualTo("25000.00");
    // valid(): 3400.00 in total from the single values 5 to 7, the sums 1 to 4 are 0.00
    assertThat(text(first, "$.totalSumNew")).isEqualTo("28400.00");
    assertThat(text(first, "$.totalSumPrevious")).isEqualTo("3400.00");
    assertThat(text(first, "$.positions[0].value")).isEqualTo("25000.00");

    MvcResult second = add(a, id, 1, tractor());
    assertThat(second.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(second, "$.content.insuredSums.deadStock")).isEqualTo("70000.00");
    // The tractor has sort order 1 and comes first.
    assertThat(text(second, "$.positions[0].title")).isEqualTo("Traktor");
    assertThat(text(second, "$.positions[0].vehicle.registrationPlate")).isEqualTo("A-BC 123");
    assertThat(text(second, "$.positions[1].publicNote")).isEqualTo("extern");

    List<Document> entries =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id).append("action", "UPDATED"))
            .into(new java.util.ArrayList<>());
    assertThat(entries).hasSize(2);
    assertThat(entries.get(1).getList("fields", String.class))
        .anyMatch(field -> field.endsWith(".vehicle.registrationPlate"))
        .contains("insuredSums.deadStock", "totalSumNew", "totalSumPrevious");
  }

  /** Mandatsänderung: abweichende Summe mit Positionen wird abgewiesen, gleiche angenommen. */
  @Test
  @DisplayName(
      "Mandatsänderung: abweichende Summe mit Positionen wird abgewiesen, gleiche angenommen")
  void computedSumCannotBeEntered() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    add(a, id, 0, general("Mähwerk", "100", "1"));

    MandateInput v = MandateTestData.valid();
    MandateInput wrong =
        new MandateInput(
            v.policyholder(),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            v.validFrom(),
            v.memberSince(),
            v.documentsHandedOverOn(),
            "geändert",
            v.internalNote(),
            v.vatDeductible(),
            MandateTestData.sums("0", "1", "0", "0", "0", "0", "2000", "1300.80", "99.20"));
    ObjectNode body = JSON.createObjectNode();
    body.put("version", 1);
    body.set("content", JSON.valueToTree(wrong));
    MvcResult rejected =
        a.browser()
            .send(
                put("/api/mandates/" + id)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(JSON.writeValueAsString(body)));
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(rejected))
        .contains("insuredSums.deadStock")
        .contains("COMPUTED_FROM_POSITIONS");

    MandateInput right =
        new MandateInput(
            v.policyholder(),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            v.validFrom(),
            v.memberSince(),
            v.documentsHandedOverOn(),
            "geändert",
            v.internalNote(),
            v.vatDeductible(),
            MandateTestData.sums("0", "100", "0", "0", "0", "0", "2000", "1300.80", "99.20"));
    updateMandate(a, id, 1, right);
    MvcResult read = get(a, "/api/mandates/" + id);
    assertThat(text(read, "$.content.publicNote")).isEqualTo("geändert");
    assertThat(text(read, "$.positions[0].title")).isEqualTo("Mähwerk");
  }

  /**
   * Letzte Position verschoben oder entfernt: die Summe ohne Positionen zeigt 0,00, die Gesamtsumme
   * neu folgt, alt nach 001 FR-019 (spec 017 US1 Szenarien 1 und 3).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Letzte Position verschoben oder entfernt: Summe 0,00, Gesamtsummen nach FR-019")
  void lastPositionMovedOrRemoved() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MvcResult added = add(a, id, 0, general("Mähwerk", "1000", "2"));
    String positionId = text(added, "$.positions[0].id");
    // valid(): 3400.00 from the single values 5 to 7
    assertThat(text(added, "$.totalSumNew")).isEqualTo("5400.00");

    PositionInput commercial =
        new PositionInput(
            "GENERAL",
            "deadStockCommercial",
            "Mähwerk",
            "1000",
            "2",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
    MvcResult moved = change(a, id, positionId, 1, commercial, false);
    assertThat(moved.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(moved, "$.content.insuredSums.deadStock")).isEqualTo("0.00");
    assertThat(text(moved, "$.content.insuredSums.deadStockCommercial")).isEqualTo("2000.00");
    assertThat(text(moved, "$.totalSumNew")).isEqualTo("5400.00");
    assertThat(text(moved, "$.totalSumPrevious")).isEqualTo("3400.00");

    MvcResult removed =
        a.browser()
            .send(delete("/api/mandates/" + id + "/positions/" + positionId).param("version", "2"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(removed, "$.content.insuredSums.deadStockCommercial")).isEqualTo("0.00");
    assertThat(text(removed, "$.totalSumNew")).isEqualTo("3400.00");
    assertThat(text(removed, "$.totalSumPrevious")).isEqualTo("5400.00");
  }

  /**
   * Artwechsel entfernt Fahrzeugangaben nur mit Bestätigung; Entfernen setzt die Summe auf 0,00.
   */
  @Test
  @DisplayName(
      "Artwechsel entfernt Fahrzeugangaben nur mit Bestätigung; Entfernen setzt die Summe auf 0,00")
  void kindChangeAndRemoval() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String positionId = text(add(a, id, 0, tractor()), "$.positions[0].id");

    PositionInput general = general("Traktor", "45000", "1");
    MvcResult unconfirmed = change(a, id, positionId, 1, general, false);
    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconfirmed)).contains("CONFIRMATION_REQUIRED");

    MvcResult confirmed = change(a, id, positionId, 1, general, true);
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(confirmed, "$.positions[0].kind")).isEqualTo("GENERAL");

    MvcResult removed =
        a.browser()
            .send(delete("/api/mandates/" + id + "/positions/" + positionId).param("version", "2"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat((List<?>) JsonPath.read(body(removed), "$.positions")).isEmpty();
    // Without positions the sum is 0.00 (017 FR-001, replaces 010 US1 scenario 2).
    assertThat(text(removed, "$.content.insuredSums.deadStock")).isEqualTo("0.00");
  }

  /**
   * Maschine mit Menge wird gespeichert und angezeigt; Wechsel zu Kfz entfernt Maschinenangaben und
   * Menge nur mit Bestätigung (011 FR-030).
   */
  @Test
  @DisplayName("Maschine mit Menge; Wechsel zu Kfz nur mit Bestätigung")
  void machineWithMeasure() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    PositionInput barrel =
        new PositionInput(
            "MACHINE",
            "deadStock",
            "Güllefass",
            "12000",
            "1",
            null,
            null,
            null,
            null,
            null,
            new MachineInput("Kotte", "PT 18.500", "k-123", "2015", null, "LOADING_AND_TRANSPORT"),
            new MeasureInput("18.500", "CUBIC_METRE"),
            null);
    MvcResult added = add(a, id, 0, barrel);
    String positionId = text(added, "$.positions[0].id");
    assertThat(text(added, "$.positions[0].kind")).isEqualTo("MACHINE");
    assertThat(text(added, "$.positions[0].machine.manufacturer")).isEqualTo("Kotte");
    assertThat(text(added, "$.positions[0].machine.serialNumber")).isEqualTo("K-123");
    assertThat(text(added, "$.positions[0].machine.yearOfManufacture")).isEqualTo("2015");
    assertThat(text(added, "$.positions[0].measure.value")).isEqualTo("18.5");
    assertThat(text(added, "$.positions[0].measure.unit")).isEqualTo("CUBIC_METRE");
    assertThat(text(added, "$.content.insuredSums.deadStock")).isEqualTo("12000.00");

    MvcResult unconfirmed = change(a, id, positionId, 1, tractor(), false);
    assertThat(unconfirmed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconfirmed)).contains("CONFIRMATION_REQUIRED");
    MvcResult confirmed = change(a, id, positionId, 1, tractor(), true);
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(confirmed, "$.positions[0].kind")).isEqualTo("VEHICLE");
    assertThat(body(confirmed)).doesNotContain("Kotte");
  }

  /**
   * Unter 4 gehört jede Position zu einem Raum oder einer Standardgruppe; ohne Wahl zu „Sonstiges
   * häusliches Inventar“ des ersten Gebäudes (016 FR-004; tasks.md T012).
   */
  @Test
  @DisplayName("Hausrat ohne Raum: Sonstiges häusliches Inventar; Zuordnung zur Standardgruppe")
  void householdPositionsHaveAGroup() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String misc =
        PositionGroup.standardGroupId(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC);
    String nonOwner =
        PositionGroup.standardGroupId(Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_NON_OWNER);

    MvcResult clothes = add(a, id, 0, household("Kleider", null));
    assertThat(clothes.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(clothes, "$.positions[0].groupId")).isEqualTo(misc);

    MvcResult heating = add(a, id, 1, household("Heizung", nonOwner));
    assertThat(heating.getResponse().getStatus()).isEqualTo(200);
    assertThat(
            JsonPath.read(body(heating), "$.positions[?(@.title=='Heizung')].groupId").toString())
        .contains(nonOwner);

    MvcResult deadStock = add(a, id, 2, general("Werkbank", "300", "1"));
    String benchId =
        JsonPath.read(body(deadStock), "$.positions[?(@.title=='Werkbank')].id")
            .toString()
            .replaceAll("[\\[\\]\"]", "");
    MvcResult moved = change(a, id, benchId, 3, household("Werkbank", null), false);
    assertThat(moved.getResponse().getStatus()).isEqualTo(200);
    assertThat(JsonPath.read(body(moved), "$.positions[?(@.title=='Werkbank')].groupId").toString())
        .contains(misc);
    assertThat(text(moved, "$.content.insuredSums.householdContents")).isEqualTo("300.00");
  }

  /**
   * A general position of Häusliches Inventar for 100 €.
   *
   * @param title the title
   * @param groupId the group, or null
   * @return the input
   */
  private static PositionInput household(String title, @Nullable String groupId) {
    return new PositionInput(
        "GENERAL",
        "householdContents",
        title,
        "100",
        "1",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        groupId);
  }

  /**
   * Vorsorge, Feuerwehrkosten sowie Aufräumungs- und Rettungskosten sind Einzelwerte: keine neue
   * Position darunter und kein Zuordnen einer Position zu ihnen (012 FR-005, SC-002).
   */
  @Test
  @DisplayName("Einzelwerte nehmen keine Positionen an")
  void singleValuesTakeNoPositions() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    for (String sum :
        List.of("precautionaryCover", "fireBrigadeCosts", "clearanceAndSalvageCosts")) {
      MvcResult rejected = add(a, id, 0, underSum(sum));
      assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
      assertThat(body(rejected)).contains("insuredSum").contains("SINGLE_VALUE");
    }
    String positionId = text(add(a, id, 0, general("Pflug", "3000", "1")), "$.positions[0].id");
    MvcResult moved = change(a, id, positionId, 1, underSum("fireBrigadeCosts"), false);
    assertThat(moved.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(moved)).contains("SINGLE_VALUE");
    MvcResult removed =
        a.browser()
            .send(delete("/api/mandates/" + id + "/positions/" + positionId).param("version", "1"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
  }

  /**
   * A general position under the given sum.
   *
   * @param sum the field name of the sum
   * @return the input
   */
  private static PositionInput underSum(String sum) {
    return new PositionInput(
        "GENERAL", sum, "Betrag", "1000", "1", null, null, null, null, null, null, null, null);
  }

  /** Veraltete Version, ungültige Eingabe und Summe über dem Höchstbetrag. */
  @Test
  @DisplayName("Veraltete Version, ungültige Eingabe und Summe über dem Höchstbetrag")
  void conflictsAndLimits() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    assertThat(add(a, id, 5, general("X", "1", "1")).getResponse().getStatus()).isEqualTo(409);
    MvcResult invalid = add(a, id, 0, general(" ", "abc", "0"));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    // Under Lebendes Inventar, because in the dead stock the amount would make a single item (019).
    MvcResult tooLarge =
        add(
            a,
            id,
            0,
            new PositionInput(
                "GENERAL",
                "livestock",
                "Riesig",
                "999999999.99",
                "2",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null));
    assertThat(tooLarge.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(tooLarge)).contains("SUM_TOO_LARGE");
  }

  /** Fremde Vertrauensperson sieht weder Position noch Foto und kann nichts ändern. */
  @Test
  @DisplayName("Fremde Vertrauensperson sieht weder Position noch Foto und kann nichts ändern")
  void foreignAccess() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String id = createMandate(a);
    MvcResult added = add(a, id, 0, general("Mähwerk", "1", "1"));
    String positionId = text(added, "$.positions[0].id");
    assertThat(
            upload(a, id, positionId, 1, jpeg(10, 10), MediaType.IMAGE_JPEG)
                .getResponse()
                .getStatus())
        .isEqualTo(200);

    assertThat(add(b, id, 2, general("X", "1", "1")).getResponse().getStatus()).isEqualTo(404);
    assertThat(
            change(b, id, positionId, 2, general("X", "1", "1"), false).getResponse().getStatus())
        .isEqualTo(404);
    assertThat(
            b.browser()
                .send(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/api/mandates/" + id + "/positions/" + positionId + "/photo"))
                .getResponse()
                .getStatus())
        .isEqualTo(404);
    assertThat(
            upload(b, id, positionId, 2, jpeg(10, 10), MediaType.IMAGE_JPEG)
                .getResponse()
                .getStatus())
        .isEqualTo(404);
  }

  /** Foto: hochladen, verkleinert lesen, ersetzen, entfernen; nichts Unbekanntes bleibt. */
  @Test
  @DisplayName("Foto: hochladen, verkleinert lesen, ersetzen, entfernen; nichts Unbekanntes bleibt")
  void photo() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String positionId = text(add(a, id, 0, tractor()), "$.positions[0].id");

    MvcResult uploaded = upload(a, id, positionId, 1, jpeg(3000, 1500), MediaType.IMAGE_JPEG);
    assertThat(uploaded.getResponse().getStatus()).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(uploaded), "$.positions[0].hasPhoto")).isTrue();
    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);

    long reads = count("security_events", new Document("type", "MANDATE_READ"));
    MvcResult full =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                    "/api/mandates/" + id + "/positions/" + positionId + "/photo"));
    // The photo belongs to the opening of the mandate, which is in the log already (032 FR-025).
    assertThat(count("security_events", new Document("type", "MANDATE_READ"))).isEqualTo(reads);
    assertThat(full.getResponse().getStatus()).isEqualTo(200);
    assertThat(full.getResponse().getContentType()).isEqualTo("image/jpeg");
    assertThat(full.getResponse().getHeader("Cache-Control")).isEqualTo("no-store");
    assertThat(full.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    BufferedImage image =
        ImageIO.read(new ByteArrayInputStream(full.getResponse().getContentAsByteArray()));
    assertThat(image.getWidth()).isEqualTo(2000);
    MvcResult thumb =
        a.browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/api/mandates/" + id + "/positions/" + positionId + "/photo")
                    .param("size", "THUMBNAIL"));
    assertThat(
            ImageIO.read(new ByteArrayInputStream(thumb.getResponse().getContentAsByteArray()))
                .getWidth())
        .isEqualTo(320);

    assertThat(
            upload(a, id, positionId, 2, jpeg(100, 100), MediaType.IMAGE_JPEG)
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);

    MvcResult removed =
        a.browser()
            .send(
                delete("/api/mandates/" + id + "/positions/" + positionId + "/photo")
                    .param("version", "3"));
    assertThat(removed.getResponse().getStatus()).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(removed), "$.positions[0].hasPhoto")).isFalse();
    assertThat(count("mandate_photos", new Document("mandateId", id))).isZero();
  }

  /** Foto: kein Bild wird abgewiesen und protokolliert, nichts gespeichert. */
  @Test
  @DisplayName("Foto: kein Bild wird abgewiesen und protokolliert, nichts gespeichert")
  void rejectedPhoto() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String positionId = text(add(a, id, 0, general("Mähwerk", "1", "1")), "$.positions[0].id");
    MvcResult rejected =
        upload(
            a,
            id,
            positionId,
            1,
            "<svg xmlns=\"http://www.w3.org/2000/svg\"/>"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8),
            MediaType.IMAGE_PNG);
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(rejected)).contains("FORMAT");
    assertThat(count("mandate_photos", new Document("mandateId", id))).isZero();
    assertThat(
            count(
                "security_events",
                new Document("type", "INPUT_REJECTED").append("userId", a.id().value())))
        .isPositive();
    MvcResult gif =
        a.browser()
            .send(
                put("/api/mandates/" + id + "/positions/" + positionId + "/photo")
                    .param("version", "1")
                    .contentType(MediaType.IMAGE_GIF)
                    .content(new byte[] {1, 2, 3}));
    assertThat(gif.getResponse().getStatus()).isEqualTo(415);
  }

  /** Löschung als Fehlanlage entfernt die Fotos. */
  @Test
  @DisplayName("Löschung als Fehlanlage entfernt die Fotos")
  void deletionRemovesPhotos() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String positionId = text(add(a, id, 0, general("Mähwerk", "1", "1")), "$.positions[0].id");
    upload(a, id, positionId, 1, jpeg(10, 10), MediaType.IMAGE_JPEG);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(1);
    MvcResult deleted =
        postJson(a, "/api/mandates/" + id + "/deletion", "{\"version\":2,\"confirmed\":true}");
    assertThat(deleted.getResponse().getStatus()).isEqualTo(204);
    assertThat(count("mandate_photos", new Document("mandateId", id))).isZero();
  }

  /** The nightly run removes old photos without position and keeps referenced and new ones. */
  @Test
  @DisplayName("Täglicher Lauf entfernt alte Fotos ohne Position, behält alle anderen")
  void orphanPhotos() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    String positionId = text(add(a, id, 0, general("Mähwerk", "1", "1")), "$.positions[0].id");
    upload(a, id, positionId, 1, jpeg(10, 10), MediaType.IMAGE_JPEG);
    Date old = Date.from(clock.instant().minusSeconds(3 * 3600));
    mongo
        .getCollection("mandate_photos")
        .updateMany(
            new Document("mandateId", id), new Document("$set", new Document("createdAt", old)));
    mongo
        .getCollection("mandate_photos")
        .insertOne(
            new Document("_id", "orphan-old").append("mandateId", id).append("createdAt", old));
    mongo
        .getCollection("mandate_photos")
        .insertOne(
            new Document("_id", "orphan-new")
                .append("mandateId", id)
                .append("createdAt", Date.from(clock.instant())));
    mongo
        .getCollection("mandate_photos")
        .insertOne(
            new Document("_id", "orphan-gone")
                .append("mandateId", "no-such-mandate")
                .append("createdAt", old));

    assertThat(orphans.run()).isEqualTo(2);

    assertThat(count("mandate_photos", new Document("mandateId", id))).isEqualTo(2);
    assertThat(count("mandate_photos", new Document("_id", "orphan-new"))).isEqualTo(1);
    assertThat(count("mandate_photos", new Document("_id", "orphan-old"))).isZero();
    assertThat(count("mandate_photos", new Document("_id", "orphan-gone"))).isZero();
  }

  /**
   * Sends {@code updateMandate} with the valid test data, VAT-deductible and the given sums; the
   * other sums 1 to 4 are 0.00.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param version the version
   * @param deadStock Totes Inventar
   * @param household Häusliches Inventar
   * @param rate the rate for the positions, or {@code null}
   * @return the response
   * @throws Exception if the request fails
   */
  private static MvcResult becomeDeductible(
      TrustedPerson person,
      String id,
      long version,
      String deadStock,
      String household,
      @org.jspecify.annotations.Nullable String rate)
      throws Exception {
    return becomeDeductible(person, id, version, "0", deadStock, household, rate);
  }

  /**
   * Sends {@code updateMandate} with the valid test data, VAT-deductible and the given sums.
   *
   * @param person the trusted person
   * @param id the mandate
   * @param version the version
   * @param harvest Erntewerte
   * @param deadStock Totes Inventar
   * @param household Häusliches Inventar
   * @param rate the rate for the positions, or {@code null}
   * @return the response
   * @throws Exception if the request fails
   */
  @SuppressWarnings("TooManyParameters") // the sums of one test request
  private static MvcResult becomeDeductible(
      TrustedPerson person,
      String id,
      long version,
      String harvest,
      String deadStock,
      String household,
      @org.jspecify.annotations.Nullable String rate)
      throws Exception {
    MandateInput v = MandateTestData.valid();
    MandateInput deductible =
        new MandateInput(
            v.policyholder(),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            v.validFrom(),
            v.memberSince(),
            v.documentsHandedOverOn(),
            v.publicNote(),
            v.internalNote(),
            true,
            MandateTestData.sums(
                harvest, deadStock, "0", "0", "0", household, "2000", "1300.80", "99.20"));
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("content", JSON.valueToTree(deductible));
    if (rate != null) {
      body.put("positionsVatRate", rate);
    }
    return person
        .browser()
        .send(
            put("/api/mandates/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }

  /** Becoming VAT-deductible with the conversion accepted converts the positions (FR-030). */
  @Test
  @DisplayName("Umstellung auf optierend rechnet Positionen um, Häusliches Inventar nie")
  void vatConversionOfPositions() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    add(a, id, 0, general("Mähwerk", "119.00", "2"));
    PositionInput household =
        new PositionInput(
            "GENERAL",
            "householdContents",
            "Küche",
            "119.00",
            "1",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
    add(a, id, 1, household);

    MvcResult notToday = becomeDeductible(a, id, 2, "200.00", "119.00", "18");
    assertThat(notToday.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(notToday)).contains("positionsVatRate").contains("FORMAT");
    MvcResult unconverted = becomeDeductible(a, id, 2, "200.00", "119.00", null);
    assertThat(unconverted.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(unconverted)).contains("COMPUTED_FROM_POSITIONS");

    // A sum without positions stays 0.00 after the conversion (017 FR-002).
    MvcResult harvestEntered = becomeDeductible(a, id, 2, "840.34", "200.00", "119.00", "19");
    assertThat(harvestEntered.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(harvestEntered))
        .contains("insuredSums.harvestValue")
        .contains("COMPUTED_FROM_POSITIONS");

    MvcResult converted = becomeDeductible(a, id, 2, "200.00", "119.00", "19");
    assertThat(converted.getResponse().getStatus()).isEqualTo(200);
    String json = body(converted);
    assertThat(text(converted, "$.content.insuredSums.deadStock")).isEqualTo("200.00");
    assertThat(text(converted, "$.content.insuredSums.householdContents")).isEqualTo("119.00");
    List<String> amounts = JsonPath.read(json, "$.positions[*].amount");
    assertThat(amounts).containsExactlyInAnyOrder("100.00", "119.00");

    MvcResult again = becomeDeductible(a, id, 3, "200.00", "119.00", "19");
    assertThat(again.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(again)).contains("positionsVatRate").contains("NOT_ALLOWED");
  }
}
