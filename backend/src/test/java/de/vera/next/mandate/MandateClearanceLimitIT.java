package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.PositionInput;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** The server enforces the cap of the clearance costs (013 FR-012, research R5, plan T-P1). */
class MandateClearanceLimitIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** genau am Höchstbetrag angelegt; einen Cent darüber abgewiesen, beim Anlegen und Ändern. */
  @Test
  @DisplayName("genau am Höchstbetrag angelegt; darüber abgewiesen beim Anlegen und Ändern")
  void capOnCreateAndUpdate() throws Exception {
    TrustedPerson a = loggedIn();

    MvcResult above = create(a, input("0", "150000.01"));
    assertThat(above.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(above))
        .contains("insuredSums.clearanceAndSalvageCosts")
        .contains("ABOVE_LIMIT");

    String id = createMandate(a, input("0", "150000"));
    MvcResult changed = update(a, id, 0, input("0", "200000"));
    assertThat(changed.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(changed)).contains("ABOVE_LIMIT");
  }

  /** gesenkter Anteil gilt sofort; Positionen bleiben änderbar; Ändern erst nach Absenken. */
  @Test
  @DisplayName("gesenkter Anteil gilt sofort; Positionen bleiben änderbar")
  void loweredShare() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, input("0", "150000"));
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "sum_limits")
                .append("clearanceMaxPercent", "12")
                .append("version", 1L));

    assertThat(update(a, id, 0, input("0", "150000")).getResponse().getStatus()).isEqualTo(422);

    MvcResult position = addPosition(a, id, 0);
    assertThat(position.getResponse().getStatus()).isEqualTo(200);

    // others 850,100 € at 12 %: 850100 × 12 ÷ 88 = 115922.727… → 115922.72
    assertThat(update(a, id, 1, input("100", "115922.73")).getResponse().getStatus())
        .isEqualTo(422);
    assertThat(update(a, id, 1, input("100", "115922.72")).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * The valid input with sums of 850,000 € besides Totes Inventar and the clearance costs, carried
   * by the single values because the sums 1 to 4 follow the positions (017 FR-002).
   *
   * @param deadStock Totes Inventar
   * @param clearance the clearance costs
   * @return the input
   */
  private static MandateInput input(String deadStock, String clearance) {
    MandateInput v = MandateTestData.valid();
    InsuredSumsInput sums =
        MandateTestData.sums("0", deadStock, "0", "0", "0", "0", "845000", "5000", clearance);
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
        v.vatDeductible(),
        sums);
  }

  /**
   * Sends {@code createMandate}.
   *
   * @param person the person
   * @param input the content
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult create(TrustedPerson person, MandateInput input) throws Exception {
    return person
        .browser()
        .send(
            post("/api/mandates")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    MandateTestData.json(MandateTestData.createBody(UUID.randomUUID(), input))));
  }

  /**
   * Sends {@code updateMandate}.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @param input the content
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult update(TrustedPerson person, String id, long version, MandateInput input)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set("content", JSON.valueToTree(input));
    return person
        .browser()
        .send(
            put("/api/mandates/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(MandateTestData.json(body)));
  }

  /**
   * Adds a general position of 100 € to Totes Inventar.
   *
   * @param person the person
   * @param id the mandate
   * @param version the version
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult addPosition(TrustedPerson person, String id, long version)
      throws Exception {
    ObjectNode body = JSON.createObjectNode();
    body.put("version", version);
    body.set(
        "position",
        JSON.valueToTree(
            new PositionInput(
                "GENERAL",
                "deadStock",
                "Werkzeug",
                "100",
                "1",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null)));
    return person
        .browser()
        .send(
            post("/api/mandates/" + id + "/positions")
                .contentType(MediaType.APPLICATION_JSON)
                .content(JSON.writeValueAsString(body)));
  }
}
