package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.json.JsonMapper;

/**
 * Single items above the value limit with their depreciation plan over HTTP (019 US1, US2; FR-005
 * to FR-013, FR-016, FR-019).
 */
class MandateSingleItemIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** The first depreciation of the examples of issue #92. */
  private static final String FIRST = "2022-01-01";

  /** Example 1 on 29.11.2026: written off from 2022 to 2026, 5 × 14,000 €. */
  @Test
  @DisplayName("Beispiel 1: Plan in der Antwort, Werte heute, Gesamtsumme unverändert")
  void planAndValuesToday() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(true));

    String body = body(addItem(a, id, 0, "140000", "1", item(false, false, FIRST)));

    assertThat((String) JsonPath.read(body, "$.positions[0].singleItem.firstDepreciationOn"))
        .isEqualTo(FIRST);
    assertThat((Boolean) JsonPath.read(body, "$.content.commercialOperation")).isTrue();
    List<String> sums = JsonPath.read(body, "$.depreciation.plans[0].rows[*].insuredSum");
    assertThat(sums)
        .containsExactly(
            "126000.00", "112000.00", "98000.00", "84000.00", "70000.00", "56000.00", "50000.00");
    assertThat((Boolean) JsonPath.read(body, "$.depreciation.plans[0].rows[6].capped")).isTrue();
    assertThat((String) JsonPath.read(body, "$.depreciation.plans[0].rules.depreciationPercent"))
        .isEqualTo("10");
    assertThat((String) JsonPath.read(body, "$.depreciation.today.date")).isEqualTo("2026-11-29");
    assertThat((String) JsonPath.read(body, "$.depreciation.today.deadStockSingleItems"))
        .isEqualTo("70000.00");
    assertThat((String) JsonPath.read(body, "$.depreciation.today.precautionaryCover"))
        .isEqualTo("72000.00");
    // Stored sums and total stay as entered (FR-012): 140,000 + 2,000 + 1,300.80 + 99.20.
    assertThat((String) JsonPath.read(body, "$.content.insuredSums.deadStockSingleItems"))
        .isEqualTo("140000.00");
    assertThat((String) JsonPath.read(body, "$.content.insuredSums.precautionaryCover"))
        .isEqualTo("2000.00");
    assertThat((String) JsonPath.read(body, "$.totalSumNew")).isEqualTo("143400.00");
  }

  /** A new 1st of January changes the values of today, but nothing stored (FR-012, SC-003). */
  @Test
  @DisplayName("Stichtag ändert nur die Werte heute: kein Protokolleintrag, keine neue Version")
  void dayChangesNothingStored() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2026, 12, 31, 23, 40));
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(true));
    String before = body(addItem(a, id, 0, "140000", "1", item(false, false, FIRST)));
    assertThat((String) JsonPath.read(before, "$.depreciation.today.deadStockSingleItems"))
        .isEqualTo("70000.00");
    long logBefore = count("change_log", new Document("subjectId", id));

    clock.advance(Duration.ofMinutes(30));
    String body = body(get(a, "/api/mandates/" + id));

    assertThat((String) JsonPath.read(body, "$.depreciation.today.date")).isEqualTo("2027-01-01");
    assertThat((String) JsonPath.read(body, "$.depreciation.today.deadStockSingleItems"))
        .isEqualTo("56000.00");
    assertThat((Integer) JsonPath.read(body, "$.version")).isEqualTo(1);
    assertThat(count("change_log", new Document("subjectId", id))).isEqualTo(logBefore);
  }

  /** Without a condition, outside 2c or after removal there is no plan (FR-006, FR-019). */
  @Test
  @DisplayName("Kein Plan ohne Bedingung, in 2a oder nach dem Entfernen")
  void noPlan() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(false));
    String withoutCondition = body(addItem(a, id, 0, "140000", "1", item(false, false, FIRST)));
    assertThat(withoutCondition).doesNotContain("\"depreciation\"");

    String inDeadStock =
        body(addItem(a, id, 1, "70000", "2", item(true, false, null), "deadStock"));
    assertThat(inDeadStock).doesNotContain("\"depreciation\"");

    String withCondition = body(addItem(a, id, 2, "60000", "1", item(false, true, FIRST)));
    List<String> plans = JsonPath.read(withCondition, "$.depreciation.plans[*].positionId");
    assertThat(plans).hasSize(1);
    removePosition(a, id, plans.getFirst(), 3);
    String removed = body(get(a, "/api/mandates/" + id));
    assertThat(removed).doesNotContain("\"depreciation\"");
  }

  /** The plan keeps the version valid on its first depreciation (FR-011). */
  @Test
  @DisplayName("Spätere Fassung der Regeln ändert einen laufenden Plan nicht")
  void versionOfFirstDepreciation() throws Exception {
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "single_item_rules")
                .append("version", 1L)
                .append(
                    "periods",
                    List.of(
                        period("1900-01-01", "2023-12-31", "10"),
                        period("2024-01-01", null, "5"))));
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(true));
    addItem(a, id, 0, "140000", "1", item(false, false, FIRST));
    String body = body(addItem(a, id, 1, "140000", "1", item(false, false, "2024-01-01")));

    List<String> rates = JsonPath.read(body, "$.depreciation.plans[*].rules.depreciationPercent");
    assertThat(rates).containsExactly("10", "5");
    List<String> firstAmounts = JsonPath.read(body, "$.depreciation.plans[*].rows[0].amount");
    assertThat(firstAmounts).containsExactly("14000.00", "7000.00");
  }

  /** Errors of the single item come back per field; the change log names the new fields. */
  @Test
  @DisplayName("Feldfehler über die API; Änderungsprotokoll nennt singleItem und gewerblich")
  void fieldErrorsAndChangeLog() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(true));

    MvcResult missing = addItem(a, id, 0, "140000", "1", null);
    assertThat(missing.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(missing)).contains("singleItem").contains("REQUIRED");
    MvcResult two = addItem(a, id, 0, "140000", "2", item(false, false, FIRST));
    assertThat(body(two)).contains("SINGLE_ITEM_QUANTITY");

    addItem(a, id, 0, "140000", "1", item(true, false, FIRST));
    List<Document> logs =
        mongo
            .getCollection("change_log")
            .find(new Document("subjectId", id))
            .into(new java.util.ArrayList<>());
    List<String> fields =
        logs.stream().flatMap(log -> log.getList("fields", String.class).stream()).toList();
    assertThat(fields)
        .contains("commercialOperation")
        .anyMatch(field -> field.endsWith(".singleItem.firstDepreciationOn"))
        .anyMatch(field -> field.endsWith(".singleItem.mostlyUsedOutside"));
  }

  /** „Nein“ wird wie keine Angabe gespeichert; unverändertes Speichern protokolliert nichts. */
  @Test
  @DisplayName("gewerblich Nein = keine Angabe: unverändertes Speichern ohne Protokolleintrag")
  void commercialNoIsNull() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a, commercial(false));
    long before = count("change_log", new Document("subjectId", id));

    updateMandate(a, id, 0, commercial(false));
    updateMandate(a, id, 0, MandateTestData.valid());

    assertThat(count("change_log", new Document("subjectId", id))).isEqualTo(before);
    String body = body(get(a, "/api/mandates/" + id));
    assertThat((Integer) JsonPath.read(body, "$.version")).isZero();
  }

  /**
   * A period of the rules as stored.
   *
   * @param from the first day
   * @param until the last day, or null
   * @param rate the depreciation per year
   * @return the document
   */
  private static Document period(String from, @Nullable String until, String rate) {
    Document period =
        new Document("validFrom", from)
            .append("valueLimit", "50000")
            .append("outsideSharePercent", "50")
            .append("depreciationPercent", rate)
            .append("floor", "50000");
    return until == null ? period : period.append("validUntil", until);
  }

  /**
   * The valid mandate with or without commercial farm.
   *
   * @param commercial whether the farm is commercial
   * @return the input
   */
  private static MandateInput commercial(boolean commercial) {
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
        v.vatDeductible(),
        v.insuredSums(),
        commercial);
  }

  /**
   * Single item details.
   *
   * @param outside used mostly outside
   * @param community contracting co-ownership
   * @param first the first depreciation, or null
   * @return the details as JSON object
   */
  private static Map<String, Object> item(
      boolean outside, boolean community, @Nullable String first) {
    Map<String, Object> item = new java.util.LinkedHashMap<>();
    item.put("mostlyUsedOutside", outside);
    item.put("contractingCommunity", community);
    if (first != null) {
      item.put("firstDepreciationOn", first);
    }
    return item;
  }

  /**
   * Adds a general position under 2c.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version
   * @param amount the amount
   * @param quantity the quantity
   * @param singleItem the single item details, or null
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult addItem(
      TrustedPerson person,
      String id,
      long version,
      String amount,
      String quantity,
      @Nullable Map<String, Object> singleItem)
      throws Exception {
    return addItem(person, id, version, amount, quantity, singleItem, "deadStockSingleItems");
  }

  /**
   * Adds a general position.
   *
   * @param person the owner
   * @param id the mandate
   * @param version the version
   * @param amount the amount
   * @param quantity the quantity
   * @param singleItem the single item details, or null
   * @param sum the insured sum
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult addItem(
      TrustedPerson person,
      String id,
      long version,
      String amount,
      String quantity,
      @Nullable Map<String, Object> singleItem,
      String sum)
      throws Exception {
    Map<String, Object> position = new java.util.LinkedHashMap<>();
    position.put("kind", "GENERAL");
    position.put("insuredSum", sum);
    position.put("title", "Mähdrescher");
    position.put("amount", amount);
    position.put("quantity", quantity);
    if (singleItem != null) {
      position.put("singleItem", singleItem);
    }
    String json = JSON.writeValueAsString(Map.of("version", version, "position", position));
    return postJson(person, "/api/mandates/" + id + "/positions", json);
  }
}
