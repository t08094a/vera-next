package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SlowConcurrentWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.node.ObjectNode;

/**
 * Integration tests of the creation of mandates (tasks.md T060; US2; FR-011, FR-012, FR-018 to
 * FR-021, FR-030, FR-033, FR-045, FR-056; SC-007).
 */
class CreateMandateIT extends MandateIntegrationTest {

  /**
   * Sends {@code createMandate}.
   *
   * @param browser the browser
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult create(LoginBrowser browser, String body) throws Exception {
    return browser.send(
        post("/api/mandates").contentType(MediaType.APPLICATION_JSON).content(body));
  }

  /**
   * Sends {@code createMandate} with a new form ID.
   *
   * @param browser the browser
   * @param input the content
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult create(LoginBrowser browser, MandateInput input) throws Exception {
    return create(
        browser, MandateTestData.json(MandateTestData.createBody(UUID.randomUUID(), input)));
  }

  /**
   * Reads a value of the JSON answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if the body cannot be read
   */
  private static Object value(MvcResult result, String path) throws Exception {
    return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
  }

  /**
   * Reads a text of the JSON answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the text
   * @throws Exception if the body cannot be read
   */
  private static String text(MvcResult result, String path) throws Exception {
    return (String) value(result, path);
  }

  /**
   * Reads a number of the JSON answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the number
   * @throws Exception if the body cannot be read
   */
  private static Integer integer(MvcResult result, String path) throws Exception {
    return (Integer) value(result, path);
  }

  /**
   * Reads a truth value of the JSON answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the value
   * @throws Exception if the body cannot be read
   */
  private static Boolean bool(MvcResult result, String path) throws Exception {
    return (Boolean) value(result, path);
  }

  /**
   * Reads a list of texts of the JSON answer.
   *
   * @param result the result
   * @param path the JSON path
   * @return the texts
   * @throws Exception if the body cannot be read
   */
  @SuppressWarnings("unchecked") // JsonPath returns a list for an indefinite path
  private static List<String> texts(MvcResult result, String path) throws Exception {
    return (List<String>) value(result, path);
  }

  /**
   * Finds the stored mandate.
   *
   * @param id the public ID
   * @return the document
   */
  private Document stored(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate;
  }

  /** Scenario 1 and 3: created, owned by the creator, number and totals set by the system. */
  @Test
  @DisplayName("Anlage: zuständig ist die anlegende Person, Nummer und Summen vom System")
  void createsOwnedMandate() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult result = create(person.browser(), MandateTestData.valid());

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    String id = text(result, "$.id");
    assertThat(id).matches("[A-Za-z0-9_-]{22}");
    assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/mandates/" + id);
    assertThat(integer(result, "$.mandateNumber")).isEqualTo(30000);
    assertThat(text(result, "$.status")).isEqualTo("ACTIVE");
    assertThat(integer(result, "$.version")).isZero();
    assertThat(text(result, "$.totalSumNew")).isEqualTo("3400.00");
    assertThat(text(result, "$.totalSumPrevious")).isEqualTo("0.00");
    assertThat(text(result, "$.content.policyholder.lastName")).isEqualTo(MandateTestData.NAME);
    assertThat(text(result, "$.content.insuredSums.harvestValue")).isEqualTo("0.00");
    assertThat(text(result, "$.content.insuredSums.precautionaryCover")).isEqualTo("2000.00");
    assertThat(text(result, "$.deletableUntil")).isEqualTo("2026-12-19T09:00:00Z");

    Document mandate = stored(id);
    assertThat(mandate.get("ownerId")).isEqualTo(person.id().value());
    assertThat(mandate.get("dataKey")).isInstanceOf(Binary.class);
    byte[] content = mandate.get("content", Binary.class).getData();
    assertThat(new String(content, StandardCharsets.ISO_8859_1))
        .doesNotContain("Mustermann")
        .doesNotContain(MandateTestData.IBAN);
  }

  /** 033 FR-002: the interface needs no insured sums either; all of them are 0.00 afterwards. */
  @Test
  @DisplayName("Anlage ohne insuredSums: alle Summen 0,00 (033)")
  void createsWithoutSums() throws Exception {
    TrustedPerson person = loggedIn();
    String complete =
        MandateTestData.json(
            MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
    String body = JsonPath.parse(complete).delete("$.content.insuredSums").jsonString();
    assertThat(body).doesNotContain("insuredSums");

    MvcResult result = create(person.browser(), body);

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    assertThat(texts(result, "$.content.insuredSums.*")).hasSize(9).containsOnly("0.00");
    assertThat(text(result, "$.totalSumNew")).isEqualTo("0.00");
    assertThat(text(result, "$.totalSumPrevious")).isEqualTo("0.00");
  }

  /**
   * A new mandate has no positions, so each of the sums 1 to 4 must be 0.00; any other value is
   * rejected with one field error per sum, before the cap of the clearance costs and without any
   * amount in the answer (spec 017 FR-002, US1 scenario 4, research R4).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName(
      "Anlage: Summen 1 bis 4 ungleich 0,00 abgewiesen, je Summe ein Feldfehler, vor ABOVE_LIMIT")
  void positionSumsMustBeZero() throws Exception {
    TrustedPerson person = loggedIn();

    MvcResult household =
        create(
            person.browser(),
            withSums(
                MandateTestData.sums("0", "0", "0", "0", "0", "1.00", "2000", "1300.80", "99.20")));
    assertThat(household.getResponse().getStatus()).isEqualTo(422);
    assertThat(texts(household, "$.errors[*].field"))
        .containsExactly("insuredSums.householdContents");
    assertThat(texts(household, "$.errors[*].code")).containsExactly("COMPUTED_FROM_POSITIONS");
    assertThat(household.getResponse().getContentAsString()).doesNotContain("1.00");

    MvcResult several =
        create(
            person.browser(),
            withSums(MandateTestData.sums("5", "6", "0", "0", "7", "0", "0", "0", "999999")));
    assertThat(several.getResponse().getStatus()).isEqualTo(422);
    assertThat(texts(several, "$.errors[*].field"))
        .containsExactlyInAnyOrder(
            "insuredSums.harvestValue", "insuredSums.deadStock", "insuredSums.livestock");
    assertThat(texts(several, "$.errors[*].code")).containsOnly("COMPUTED_FROM_POSITIONS");

    MvcResult zero =
        create(
            person.browser(),
            withSums(
                MandateTestData.sums("0.00", "0", "0", "0", "0", "0", "2000", "1300.80", "99.20")));
    assertThat(zero.getResponse().getStatus()).isEqualTo(201);
  }

  /**
   * The valid input with other sums.
   *
   * @param sums the sums
   * @return the input
   */
  private static MandateInput withSums(MandateInput.InsuredSumsInput sums) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        sums);
  }

  /** Scenario 1: the creation is logged with user, time and all values, and the read too. */
  @Test
  @DisplayName("Anlage protokolliert mit Benutzer, Zeitpunkt und allen Werten; Lesezugriff vorab")
  void logsCreation() throws Exception {
    TrustedPerson person = loggedIn();

    String id = text(create(person.browser(), MandateTestData.valid()), "$.id");

    Document entry = mongo.getCollection("change_log").find(new Document("subjectId", id)).first();
    assertThat(entry).isNotNull();
    assertThat(entry.getString("action")).isEqualTo("CREATED");
    assertThat(entry.get("actorId")).isEqualTo(person.id().value());
    assertThat(entry.getDate("occurredAt").toInstant()).isEqualTo(clock.instant());
    assertThat(entry.getList("fields", String.class))
        .contains(
            "mandateNumber",
            "ownerId",
            "policyholder.lastName",
            "bankAccount.iban",
            "insuredSums.clearanceAndSalvageCosts",
            "totalSumNew",
            "totalSumPrevious");
    assertThat(entry.get("changes")).isInstanceOf(Binary.class);
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_READ")
                    .append("userId", person.id().value())
                    .append("subjectIds", id)))
        .isEqualTo(1);
  }

  /** Scenario 2: an incomplete form creates nothing and names every field. */
  @Test
  @DisplayName("unvollständiges Formular: nichts angelegt, Felder benannt, Sicherheitsereignis")
  void rejectsIncompleteForm() throws Exception {
    TrustedPerson person = loggedIn();
    MandateInput incomplete =
        new MandateInput(null, null, true, null, "2026-13-01", null, null, null, null, null, null);

    MvcResult result = create(person.browser(), incomplete);

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(text(result, "$.code")).isEqualTo("VALIDATION_FAILED");
    List<String> fields = texts(result, "$.errors[*].field");
    assertThat(fields)
        .contains("policyholder.lastName", "address.postalCode", "bankAccount.iban", "validFrom")
        // Sums are entered in the draft (033 FR-002).
        .noneMatch(field -> field.startsWith("insuredSums"));
    assertThat(count("mandates", new Document())).isZero();
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED"))).isEqualTo(1);
    assertThat(count("usage_limits", new Document())).isZero();
  }

  /**
   * Scenario 4: owner, number or totals in the input are rejected and recorded.
   *
   * @param field the field of the case
   */
  @ParameterizedTest
  @ValueSource(strings = {"ownerId", "mandateNumber", "totalSumNew", "totalSumPrevious", "id"})
  @DisplayName("manipulierte Eingabe von Zuständigkeit, Nummer oder Summen wird abgewiesen")
  void rejectsSystemFields(String field) throws Exception {
    TrustedPerson person = loggedIn();
    ObjectNode body = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    ObjectNode content = (ObjectNode) body.get("content");
    content.put(field, "4711");
    ObjectNode topLevel = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    topLevel.put(field, "4711");

    MvcResult inContent = create(person.browser(), MandateTestData.json(body));
    MvcResult atTop = create(person.browser(), MandateTestData.json(topLevel));

    assertThat(inContent.getResponse().getStatus()).isEqualTo(400);
    assertThat(atTop.getResponse().getStatus()).isEqualTo(400);
    assertThat(count("mandates", new Document())).isZero();
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED"))).isEqualTo(2);
  }

  /** Amounts as JSON numbers are not accepted; only exact decimal texts (research R10). */
  @Test
  @DisplayName("Beträge als Zahl statt Text werden abgewiesen")
  void rejectsNumericAmounts() throws Exception {
    TrustedPerson person = loggedIn();
    ObjectNode body = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    ((ObjectNode) body.get("content").get("insuredSums")).put("harvestValue", 0.1);

    assertThat(create(person.browser(), MandateTestData.json(body)).getResponse().getStatus())
        .isEqualTo(400);
  }

  /** Scenario 5: without direct debit no bank account is needed; with one it is required. */
  @Test
  @DisplayName("ohne Einzugsermächtigung ohne Bankverbindung angelegt, mit wird sie verlangt")
  void directDebit() throws Exception {
    TrustedPerson person = loggedIn();
    MandateInput v = MandateTestData.valid();
    MandateInput withoutDebit =
        new MandateInput(
            v.policyholder(),
            v.address(),
            false,
            null,
            v.validFrom(),
            null,
            null,
            null,
            false,
            v.insuredSums());
    MandateInput debitWithoutBank =
        new MandateInput(
            v.policyholder(),
            v.address(),
            true,
            null,
            v.validFrom(),
            null,
            null,
            null,
            null,
            v.insuredSums());

    MvcResult created = create(person.browser(), withoutDebit);
    MvcResult rejected = create(person.browser(), debitWithoutBank);

    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    Object bankAccount = value(created, "$.content.bankAccount");
    assertThat(bankAccount).isNull();
    assertThat(bool(created, "$.content.vatDeductible")).isFalse();
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    List<String> fields = texts(rejected, "$.errors[*].field");
    assertThat(fields).containsExactlyInAnyOrder("bankAccount.accountHolder", "bankAccount.iban");
  }

  /** FR-021: the same form sent twice creates one mandate. */
  @Test
  @DisplayName("doppeltes Absenden desselben Formulars ergibt ein Mandat")
  void repeatedSubmission() throws Exception {
    TrustedPerson person = loggedIn();
    String body =
        MandateTestData.json(
            MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));

    MvcResult first = create(person.browser(), body);
    MvcResult second = create(person.browser(), body);

    assertThat(first.getResponse().getStatus()).isEqualTo(201);
    assertThat(second.getResponse().getStatus()).isEqualTo(200);
    assertThat(text(second, "$.id")).isEqualTo(text(first, "$.id"));
    assertThat(count("mandates", new Document())).isEqualTo(1);
    assertThat(count("change_log", new Document())).isEqualTo(1);
    assertThat(count("security_events", new Document("type", "MANDATE_READ"))).isEqualTo(2);
  }

  /** 028 FR-022, FR-023: the three fields are stored one by one, the list shows them as one. */
  @Test
  @DisplayName("028: Firma, Vorname und Nachname einzeln gespeichert, in der Liste als Anzeige")
  void companyAndPerson() throws Exception {
    TrustedPerson person = loggedIn();
    ObjectNode body = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    ((ObjectNode) body.get("content").get("policyholder"))
        .put("company", "Huber GbR")
        .put("firstName", "Hans")
        .put("lastName", "Huber");

    MvcResult result = create(person.browser(), MandateTestData.json(body));

    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    assertThat(text(result, "$.content.policyholder.company")).isEqualTo("Huber GbR");
    assertThat(text(result, "$.content.policyholder.firstName")).isEqualTo("Hans");
    assertThat(text(result, "$.content.policyholder.lastName")).isEqualTo("Huber");
    assertThat(body(list(person))).contains("\"Huber GbR, Hans Huber\"");
  }

  /** 028: the former field {@code name} is unknown and refused, also next to valid fields. */
  @Test
  @DisplayName("028: früheres Feld „name“ → 400, nichts gespeichert")
  void formerNameIsUnknown() throws Exception {
    TrustedPerson person = loggedIn();
    ObjectNode body = MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid());
    ((ObjectNode) body.get("content").get("policyholder")).put("name", "Hof Alt");

    MvcResult result = create(person.browser(), MandateTestData.json(body));

    assertThat(result.getResponse().getStatus()).isEqualTo(400);
    assertThat(count("mandates", new Document())).isZero();
  }

  /** FR-021: the same form with other content is a conflict naming the existing mandate. */
  @Test
  @DisplayName("gleiches Formular mit anderem Inhalt → ALREADY_CREATED mit mandateId")
  void repeatedWithOtherContent() throws Exception {
    TrustedPerson person = loggedIn();
    UUID form = UUID.randomUUID();
    MandateInput v = MandateTestData.valid();
    MandateInput other =
        new MandateInput(
            v.policyholder(),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            "2026-02-01",
            v.memberSince(),
            v.publicNote(),
            v.internalNote(),
            null,
            v.insuredSums());

    MvcResult first =
        create(person.browser(), MandateTestData.json(MandateTestData.createBody(form, v)));
    MvcResult second =
        create(person.browser(), MandateTestData.json(MandateTestData.createBody(form, other)));

    assertThat(second.getResponse().getStatus()).isEqualTo(409);
    assertThat(text(second, "$.code")).isEqualTo("ALREADY_CREATED");
    assertThat(text(second, "$.mandateId")).isEqualTo(text(first, "$.id"));
    assertThat(count("mandates", new Document())).isEqualTo(1);
  }

  /** FR-021 under concurrency: the same form sent in parallel still creates one mandate. */
  @Test
  @DisplayName("paralleles doppeltes Absenden ergibt ein Mandat")
  void concurrentRepeatedSubmission() throws Exception {
    TrustedPerson person = loggedIn();
    String body =
        MandateTestData.json(
            MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
    person.browser().state();

    List<Integer> statuses =
        parallel(
            List.of(
                () -> status(person, body),
                () -> status(person, body),
                () -> status(person, body)));

    assertThat(statuses).containsOnly(200, 201).contains(201);
    assertThat(count("mandates", new Document())).isEqualTo(1);
  }

  /** FR-020: numbers are unique also for concurrent creations of different persons. */
  @Test
  @DisplayName("eindeutige Nummern bei gleichzeitigen Anlagen")
  void uniqueNumbersUnderConcurrency() throws Exception {
    List<TrustedPerson> persons = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      persons.add(loggedIn());
    }
    List<Callable<Integer>> creations = new ArrayList<>();
    for (TrustedPerson person : persons) {
      String body =
          MandateTestData.json(
              MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
      creations.add(() -> status(person, body));
      String second =
          MandateTestData.json(
              MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
      creations.add(() -> status(person, second));
    }

    List<Integer> statuses = parallel(creations);

    assertThat(statuses).containsOnly(201);
    Set<Integer> numbers = new HashSet<>();
    mongo
        .getCollection("mandates")
        .find()
        .forEach(mandate -> numbers.add(mandate.getInteger("mandateNumber")));
    assertThat(numbers).hasSize(12).allMatch(n -> n >= 10000 && n <= 99999);
  }

  /**
   * A creation that meets another storing which takes longer waits for it, instead of ending with
   * 500, and uses up only one mandate number however often it is repeated.
   */
  @Test
  @DisplayName("langsames gleichzeitiges Speichern: Anlage wartet und verbraucht nur eine Nummer")
  void waitsForSlowConcurrentSave() throws Exception {
    TrustedPerson person = loggedIn();
    createMandate(person);
    String body =
        MandateTestData.json(
            MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));

    int status =
        SlowConcurrentWriter.during(
            "usage_limits", new Document("kind", "MANDATE_CREATE"), () -> status(person, body));

    assertThat(status).isEqualTo(201);
    List<Integer> numbers = new ArrayList<>();
    mongo
        .getCollection("mandates")
        .find()
        .sort(new Document("mandateNumber", 1))
        .forEach(mandate -> numbers.add(mandate.getInteger("mandateNumber")));
    assertThat(numbers).hasSize(2);
    assertThat(numbers.get(1)).isEqualTo(numbers.get(0) + 1);
  }

  /**
   * 024: new numbers start at the number of the check limits (30000 by default); a counter above it
   * stays, so no number is handed out twice.
   */
  @Test
  @DisplayName("024: neue Nummern ab der eingestellten ersten Mandatsnummer")
  void firstNumberFromSettings() throws Exception {
    TrustedPerson person = loggedIn();
    mongo
        .getCollection("organisation")
        .insertOne(
            new Document("_id", "sum_limits")
                .append("version", 1L)
                .append("clearanceMaxPercent", "15")
                .append("firstMandateNumber", 40000));

    MvcResult first = create(person.browser(), MandateTestData.valid());
    mongo
        .getCollection("organisation")
        .updateOne(
            new Document("_id", "sum_limits"),
            new Document("$set", new Document("firstMandateNumber", 35000)));
    MvcResult second = create(person.browser(), MandateTestData.valid());

    assertThat(integer(first, "$.mandateNumber")).isEqualTo(40000);
    assertThat(integer(second, "$.mandateNumber")).isEqualTo(40001);
  }

  /** FR-020: after 99999 no number is handed out again. */
  @Test
  @DisplayName("nach 99999 keine Nummer mehr: MANDATE_NUMBERS_EXHAUSTED")
  void numbersExhausted() throws Exception {
    TrustedPerson person = loggedIn();
    mongo
        .getCollection("sequences")
        .insertOne(new Document("_id", "mandateNumber").append("next", 99999));

    MvcResult last = create(person.browser(), MandateTestData.valid());
    MvcResult exhausted = create(person.browser(), MandateTestData.valid());

    assertThat(integer(last, "$.mandateNumber")).isEqualTo(99999);
    assertThat(exhausted.getResponse().getStatus()).isEqualTo(409);
    assertThat(text(exhausted, "$.code")).isEqualTo("MANDATE_NUMBERS_EXHAUSTED");
    assertThat(count("mandates", new Document())).isEqualTo(1);
  }

  /** FR-056: the 11th creation of the day is rejected and uses up no number. */
  @Test
  @DisplayName("11. Anlage am Tag → 429, ohne Nummer zu verbrauchen")
  void limitsCreationsPerDay() throws Exception {
    TrustedPerson person = loggedIn();
    for (int i = 0; i < 10; i++) {
      assertThat(create(person.browser(), MandateTestData.valid()).getResponse().getStatus())
          .isEqualTo(201);
    }

    MvcResult eleventh = create(person.browser(), MandateTestData.valid());

    assertThat(eleventh.getResponse().getStatus()).isEqualTo(429);
    assertThat(count("mandates", new Document())).isEqualTo(10);
    Document counter = mongo.getCollection("sequences").find().first();
    assertThat(counter).isNotNull();
    assertThat(counter.getInteger("next")).isEqualTo(30010);
    assertThat(count("security_events", new Document("type", "USAGE_LIMIT_EXCEEDED"))).isEqualTo(1);
  }

  /** FR-001: the password alone allows no creation. */
  @Test
  @DisplayName("nur mit Passwort keine Anlage")
  void requiresBothFactors() throws Exception {
    TrustedPerson person = loggedIn();
    LoginBrowser passwordOnly = person.browser().sameDeviceNewSession();
    assertThat(passwordOnly.login(person.username(), IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(200);

    assertThat(create(passwordOnly, MandateTestData.valid()).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(count("mandates", new Document())).isZero();
  }

  /**
   * Sends a body and returns the status.
   *
   * @param person the person
   * @param body the body
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  private static int status(TrustedPerson person, String body) throws Exception {
    return create(person.browser(), body).getResponse().getStatus();
  }

  /**
   * Runs tasks at the same time.
   *
   * @param tasks the tasks
   * @return their results in order
   * @throws Exception if a task fails
   */
  private static List<Integer> parallel(List<Callable<Integer>> tasks) throws Exception {
    try (ExecutorService pool = Executors.newFixedThreadPool(tasks.size())) {
      List<Integer> results = new ArrayList<>();
      for (Future<Integer> future : pool.invokeAll(tasks)) {
        results.add(future.get());
      }
      return results;
    }
  }
}
