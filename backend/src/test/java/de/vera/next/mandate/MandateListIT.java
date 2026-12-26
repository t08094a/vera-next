package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.AddressInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * List of the own mandates over HTTP (028 US1, US3, US4; FR-001 to FR-018; contracts/api.md;
 * tasks.md T026, T038, T042).
 */
class MandateListIT extends MandateIntegrationTest {

  /**
   * Creates a mandate with a name and a place.
   *
   * @param person the owner
   * @param company the company
   * @param firstName the first name
   * @param lastName the last name
   * @param postalCode the postal code
   * @param city the city
   * @return the ID
   * @throws Exception if the request fails
   */
  private String create(
      TrustedPerson person,
      @Nullable String company,
      @Nullable String firstName,
      @Nullable String lastName,
      String postalCode,
      String city)
      throws Exception {
    MandateInput valid = MandateTestData.valid();
    return createMandate(
        person,
        new MandateInput(
            new PolicyholderInput(company, firstName, lastName, null),
            new AddressInput("Lindenstraße", "7", postalCode, city),
            valid.directDebit(),
            valid.bankAccount(),
            valid.validFrom(),
            valid.memberSince(),
            valid.documentsHandedOverOn(),
            valid.publicNote(),
            valid.internalNote(),
            valid.vatDeductible(),
            valid.insuredSums(),
            valid.commercialOperation()));
  }

  /**
   * Lists and expects success.
   *
   * @param person the trusted person
   * @param json the body
   * @return the body of the answer
   * @throws Exception if the request fails
   */
  private String page(TrustedPerson person, String json) throws Exception {
    MvcResult result = list(person, json);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return body(result);
  }

  /**
   * IDs of an answer.
   *
   * @param page the body of the answer
   * @return the IDs in order
   */
  private static List<String> ids(String page) {
    return JsonPath.read(page, "$.items[*].id");
  }

  /**
   * A number of an answer.
   *
   * @param page the body of the answer
   * @param field the field
   * @return the number
   */
  private static int number(String page, String field) {
    return JsonPath.read(page, "$." + field);
  }

  /** US1: each field finds the mandate; the numbers name matches and all of the status. */
  @Test
  @DisplayName("Begriff über Nummer, Firma, Name, PLZ und Ort; „x von y“")
  void findsByEveryField() throws Exception {
    TrustedPerson person = loggedIn();
    String farm = create(person, "Hofladen Süd GbR", "Änne", "Müller", "91522", "Ansbach");
    create(person, null, "Xaver", "Bauer", "97070", "Würzburg");
    create(person, null, "Anton", "Zeller", "90402", "Nürnberg");
    int number = JsonPath.read(page(person, "{}"), "$.items[0].mandateNumber");

    for (String term :
        List.of("" + number, "hofladen", "aenne", "MUELLER", "9152", "ansbach", "müller ansb")) {
      String found = page(person, "{\"query\":\"" + term + "\"}");
      assertThat(ids(found)).as(term).containsExactly(farm);
      assertThat(number(found, "totalItems")).isEqualTo(1);
      assertThat(number(found, "totalInStatus")).isEqualTo(3);
    }
    String none = page(person, "{\"query\":\"lindenstraße\"}");
    assertThat(ids(none)).as("Straße").isEmpty();
    assertThat(number(none, "totalInStatus")).isEqualTo(3);
  }

  /** FR-009: exactly the values of the list, nothing about bank, contact, street and notes. */
  @Test
  @DisplayName("Eintrag enthält genau die Angaben der Liste")
  void onlyListedValues() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);

    String page = page(person, "{}");

    Map<String, Object> item = JsonPath.read(page, "$.items[0]");
    assertThat(item)
        .containsOnlyKeys(
            "id",
            "mandateNumber",
            "policyholderName",
            "postalCode",
            "city",
            "validFrom",
            "totalSum",
            "draft",
            "updatedAt",
            "status",
            "terminationEndsOn",
            "terminationKind")
        .containsEntry("postalCode", "80331")
        .containsEntry("totalSum", "3400.00")
        .containsEntry("updatedAt", clock.instant().toString());
    assertThat(number(page, "page")).isZero();
    assertThat(number(page, "size")).isEqualTo(50);
    assertThat(number(page, "unreadableItems")).isZero();
  }

  /** FR-010: sum and mark belong to the state of the mandate page. */
  @Test
  @DisplayName("Gesamtsumme und Kennzeichen „Entwurf“ nach dem Stand der Mandatsseite")
  void draft() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String closed = page(person, "{}");
    assertThat((Boolean) JsonPath.read(closed, "$.items[0].draft")).isFalse();

    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "600.00");

    String open = page(person, "{}");
    assertThat((Boolean) JsonPath.read(open, "$.items[0].draft")).isTrue();
    assertThat((String) JsonPath.read(open, "$.items[0].totalSum")).isEqualTo("4000.00");
  }

  /** FR-013: a page behind the end gives the last one; without mandates the first, empty one. */
  @Test
  @DisplayName("Seite hinter dem Ende ergibt die letzte vorhandene, ohne Mandate eine leere")
  void pageBehindTheEnd() throws Exception {
    TrustedPerson person = loggedIn();
    String empty = page(person, "{\"page\":7}");
    assertThat(ids(empty)).isEmpty();
    assertThat(number(empty, "page")).isZero();
    assertThat(number(empty, "totalInStatus")).isZero();
    createMandate(person);
    createMandate(person);
    String third = createMandate(person);

    String last = page(person, "{\"page\":100000,\"size\":2}");

    assertThat(ids(last)).containsExactly(third);
    assertThat(number(last, "page")).isEqualTo(1);
    assertThat(number(last, "totalItems")).isEqualTo(3);
  }

  /** FR-014: an unreadable mandate is missing in the list, but counted. */
  @Test
  @DisplayName("nicht lesbares Mandat fehlt in der Liste und wird gezählt")
  void unreadableMandate() throws Exception {
    TrustedPerson person = loggedIn();
    String broken = createMandate(person);
    String readable = createMandate(person);
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));

    String page = page(person, "{\"query\":\"muster\"}");

    assertThat(ids(page)).containsExactly(readable);
    assertThat(number(page, "totalItems")).isEqualTo(1);
    assertThat(number(page, "totalInStatus")).isEqualTo(2);
    assertThat(number(page, "unreadableItems")).isEqualTo(1);
    assertThat(page).doesNotContain(broken);
  }

  /**
   * US3: the status is chosen, term and status work together.
   *
   * @param status the status
   * @param expected the matching last names
   */
  @ParameterizedTest
  @CsvSource({
    "RUNNING, 'Huber A;Huber B'",
    "TERMINATED, Huber B",
    "ARCHIVED, Huber C",
    "ALL, 'Huber A;Huber B;Huber C'"
  })
  @DisplayName("Status und Begriff wirken zusammen")
  void statusAndTerm(String status, String expected) throws Exception {
    TrustedPerson person = loggedIn();
    create(person, null, null, "Huber A", "91522", "Ansbach");
    storeDirectly(
        create(person, null, null, "Huber B", "91522", "Ansbach"),
        new Document(
            "termination", new Document("kind", "ORDINARY").append("endsOn", "2026-12-31")));
    storeDirectly(
        create(person, null, null, "Huber C", "91522", "Ansbach"),
        new Document("status", "ARCHIVED"));
    create(person, null, null, "Zeller", "91522", "Ansbach");

    String page = page(person, "{\"query\":\"huber\",\"status\":\"" + status + "\"}");

    List<String> names = JsonPath.read(page, "$.items[*].policyholderName");
    assertThat(names).containsExactly(expected.split(";"));
  }

  /** US4 scenario 3: the order holds for all mandates, not only for one page. */
  @Test
  @DisplayName("Sortierung gilt über die Seiten hinweg")
  void sortsAcrossPages() throws Exception {
    TrustedPerson person = loggedIn();
    String zeller = create(person, null, "Anton", "Zeller", "90402", "Nürnberg");
    String farm = create(person, "Ähren GbR", null, null, "97070", "Würzburg");
    String bauer = create(person, null, "Xaver", "Bauer", "91522", "Ansbach");
    String sort = "{\"sort\":\"POLICYHOLDER\",\"size\":2,\"direction\":\"";

    assertThat(ids(page(person, sort + "ASC\"}"))).containsExactly(farm, bauer);
    assertThat(ids(page(person, sort + "ASC\",\"page\":1}"))).containsExactly(zeller);
    assertThat(ids(page(person, sort + "DESC\"}"))).containsExactly(zeller, bauer);
  }

  /** FR-016: the read names the IDs of the page and whether a term was set, never the term. */
  @Test
  @DisplayName("Lesezugriff mit Kennungen der Seite, mit Begriff zusätzlich scope=FILTERED")
  void recordsRead() throws Exception {
    TrustedPerson person = loggedIn();
    String first = createMandate(person);
    createMandate(person);

    page(person, "{\"size\":1}");
    page(person, "{\"size\":1,\"query\":\"mustermann\"}");

    List<Document> reads =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "MANDATE_LIST_READ"))
            .into(new java.util.ArrayList<>());
    assertThat(reads).hasSize(2);
    assertThat(reads)
        .allSatisfy(
            read -> assertThat(read.getList("subjectIds", String.class)).containsExactly(first));
    assertThat(reads.get(0).toJson()).doesNotContain("FILTERED");
    assertThat(reads.get(1).toJson()).contains("FILTERED").doesNotContainIgnoringCase("muster");
  }

  /**
   * Values that are not allowed are named by field, without repeating them.
   *
   * @param json the body
   * @param field the field
   * @param code the code
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "{\"query\":\"x\"}|query|TOO_SHORT",
        "{\"query\":\"-+-\"}|query|INVALID_CHARACTERS",
        "{\"page\":-1}|page|OUT_OF_RANGE",
        "{\"page\":100001}|page|OUT_OF_RANGE",
        "{\"size\":0}|size|OUT_OF_RANGE",
        "{\"size\":101}|size|OUT_OF_RANGE"
      })
  @DisplayName("unzulässige Werte → 422 mit Feld, ohne den Begriff")
  void refusesValues(String json, String field, String code) throws Exception {
    MvcResult result = list(loggedIn(), json);

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(result)).contains(field, code).doesNotContain("-+-");
  }

  /**
   * Bodies that do not fit the contract are refused.
   *
   * @param json the body
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "[]",
        "null",
        "{\"owner\":\"x\"}",
        "{\"status\":\"DELETED\"}",
        "{\"status\":0}",
        "{\"sort\":1}",
        "{\"direction\":1}",
        "{\"sort\":\"iban\"}",
        "{\"direction\":\"$ne\"}",
        "{\"query\":{\"$ne\":null}}",
        "{\"page\":\"1\"}",
        "{\"query\":\"ab\",\"query\":\"cd\"}"
      })
  @DisplayName("unbekannte Felder, Werte und falsche Typen → 400")
  void refusesMalformed(String json) throws Exception {
    assertThat(list(loggedIn(), json).getResponse().getStatus()).isEqualTo(400);
  }

  /** FR-018: 300 lists in 10 minutes; refused and unreadable ones count, opening does not. */
  @Test
  @DisplayName("301. Liste in 10 Minuten → 429, abgewiesene zählen, Öffnen bleibt möglich")
  void limitsLists() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    List<String> bodies = List.of("{}", "{\"query\":\"x\"}", "{\"owner\":1}", "");
    for (int i = 0; i < 300; i++) {
      assertThat(list(person, bodies.get(i % 4)).getResponse().getStatus()).isNotEqualTo(429);
    }

    MvcResult refused = list(person);

    assertThat(refused.getResponse().getStatus()).isEqualTo(429);
    assertThat(body(refused)).contains("USAGE_LIMIT_EXCEEDED");
    assertThat(get(person, "/api/mandates/" + id).getResponse().getStatus()).isEqualTo(200);
    clock.advance(Duration.ofMinutes(10));
    page(person, "{}");
  }

  /** The former address of the list is gone. */
  @Test
  @DisplayName("GET /api/mandates gibt es nicht mehr")
  void formerEndpoint() throws Exception {
    MvcResult result = get(loggedIn(), "/api/mandates");

    assertThat(result.getResponse().getStatus()).isEqualTo(405);
  }

  /** A contract that ends today is running until midnight and archived afterwards (FR-005). */
  @Test
  @DisplayName("Kündigung zum Jahresende wechselt an Neujahr von „gekündigt“ zu „archiviert“")
  void endedContractMovesToArchived() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    storeDirectly(
        id,
        new Document(
            "termination", new Document("kind", "ORDINARY").append("endsOn", "2026-12-31")));

    clock.setBerlinTime(LocalDateTime.of(2026, 12, 31, 23, 59));
    TrustedPerson before = logInAgain(person);
    assertThat(ids(page(before, "{\"status\":\"RUNNING\"}"))).containsExactly(id);
    assertThat(ids(page(before, "{\"status\":\"TERMINATED\"}"))).containsExactly(id);
    assertThat(ids(page(before, "{\"status\":\"ARCHIVED\"}"))).isEmpty();

    clock.advance(Duration.ofMinutes(1));
    assertThat(ids(page(before, "{\"status\":\"RUNNING\"}"))).isEmpty();
    assertThat(ids(page(before, "{\"status\":\"TERMINATED\"}"))).isEmpty();
    String archived = page(before, "{\"status\":\"ARCHIVED\"}");
    assertThat(ids(archived)).containsExactly(id);
    assertThat((String) JsonPath.read(archived, "$.items[0].status")).isEqualTo("ARCHIVED");
    assertThat((String) JsonPath.read(archived, "$.items[0].terminationEndsOn"))
        .isEqualTo("2026-12-31");
  }
}
