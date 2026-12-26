package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.jayway.jsonpath.JsonPath;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.mandate.internal.web.MandateInput.InsuredSumsInput;
import de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput;
import de.vera.next.protection.DataProtector;
import de.vera.next.protection.ProtectionContext;
import de.vera.next.protection.WrappedDataKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Map;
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

/**
 * Integration tests of changing mandates (tasks.md T077; US4; FR-025, FR-026, FR-028, FR-033,
 * FR-056, FR-070, FR-071; SC-009).
 */
class UpdateMandateIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired private DataProtector protector;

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
    return send(person, id, MandateTestData.json(body));
  }

  /**
   * Sends a raw body to {@code updateMandate}.
   *
   * @param person the person
   * @param id the mandate
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult send(TrustedPerson person, String id, String body) throws Exception {
    return person
        .browser()
        .send(put("/api/mandates/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  /**
   * The valid input with another name and city.
   *
   * @param name the name
   * @return the input
   */
  private static MandateInput renamed(String name) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        new PolicyholderInput(null, null, name, v.policyholder().contact()),
        new MandateInput.AddressInput("Musterweg", "12a", "80331", "Augsburg"),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * The valid input with other sums, bank account and handover date.
   *
   * @param directDebit the direct debit choice
   * @param handover the handover date
   * @param sums the sums
   * @return the input
   */
  private static MandateInput with(
      boolean directDebit, @Nullable String handover, InsuredSumsInput sums) {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        directDebit,
        directDebit ? v.bankAccount() : null,
        v.validFrom(),
        v.memberSince(),
        handover,
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        sums);
  }

  /**
   * Creates a mandate with the given content.
   *
   * @param person the person
   * @param input the content
   * @return the public ID
   * @throws Exception if the request fails
   */
  private String create(TrustedPerson person, MandateInput input) throws Exception {
    MvcResult result =
        person
            .browser()
            .send(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                        "/api/mandates")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        MandateTestData.json(
                            MandateTestData.createBody(UUID.randomUUID(), input))));
    assertThat(result.getResponse().getStatus()).isEqualTo(201);
    return JsonPath.read(body(result), "$.id");
  }

  /**
   * Change log entries of a mandate with an action.
   *
   * @param id the mandate
   * @param action the action
   * @return the entries
   */
  private List<Document> log(String id, String action) {
    return mongo
        .getCollection("change_log")
        .find(new Document("subjectId", id).append("action", action))
        .into(new java.util.ArrayList<>());
  }

  /**
   * Decrypts the values of a change log entry.
   *
   * @param id the mandate
   * @param entry the entry
   * @return field to old and new value
   */
  @SuppressWarnings("unchecked")
  private Map<String, List<@Nullable String>> values(String id, Document entry) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    byte[] plaintext =
        protector.decrypt(
            entry.get("changes", Binary.class).getData(),
            WrappedDataKey.of(mandate.get("dataKey", Binary.class).getData()),
            new ProtectionContext("change_log", entry.get("_id").toString()));
    List<Map<String, @Nullable String>> changes =
        JSON.readValue(new String(plaintext, StandardCharsets.UTF_8), List.class);
    Map<String, List<@Nullable String>> byField = new java.util.LinkedHashMap<>();
    for (Map<String, @Nullable String> change : changes) {
      byField.put(
          String.valueOf(change.get("field")),
          java.util.Arrays.asList(change.get("oldValue"), change.get("newValue")));
    }
    return byField;
  }

  /** Scenario 1: valid changes are stored and logged with changed fields, old and new values. */
  @Test
  @DisplayName("gültige Änderung übernommen, Protokoll mit geänderten Feldern alt und neu")
  void updatesAndLogs() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = update(a, id, 0, renamed("Erika Musterfrau"));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat((Integer) JsonPath.read(body(result), "$.version")).isEqualTo(1);
    assertThat((String) JsonPath.read(body(result), "$.content.policyholder.lastName"))
        .isEqualTo("Erika Musterfrau");
    List<Document> entries = log(id, "UPDATED");
    assertThat(entries).hasSize(1);
    Document entry = entries.get(0);
    assertThat(entry.get("actorId")).isEqualTo(a.id().value());
    assertThat(entry.getList("fields", String.class))
        .containsExactly("policyholder.lastName", "address.city");
    assertThat(values(id, entry))
        .containsEntry("policyholder.lastName", List.of(MandateTestData.NAME, "Erika Musterfrau"))
        .containsEntry("address.city", List.of("München", "Augsburg"));
  }

  /** Scenario 2: an invalid change is rejected completely; the stored state stays. */
  @Test
  @DisplayName("ungültige Änderung vollständig abgewiesen, gespeicherter Stand bleibt")
  void rejectsInvalidChange() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    MandateInput v = renamed("");

    MvcResult result = update(a, id, 0, v);

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    String stored = body(get(a, "/api/mandates/" + id));
    assertThat((String) JsonPath.read(stored, "$.content.policyholder.lastName"))
        .isEqualTo(MandateTestData.NAME);
    assertThat((String) JsonPath.read(stored, "$.content.address.city")).isEqualTo("München");
    assertThat((Integer) JsonPath.read(stored, "$.version")).isZero();
    assertThat(log(id, "UPDATED")).isEmpty();
  }

  /** Scenario 3 and FR-026: a change based on an old version is rejected. */
  @Test
  @DisplayName("Speichern auf veraltetem Stand → STALE_VERSION")
  void rejectsStaleVersion() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    assertThat(update(a, id, 0, renamed("Erste Fassung")).getResponse().getStatus()).isEqualTo(200);

    MvcResult stale = update(a, id, 0, renamed("Zweite Fassung"));

    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat((String) JsonPath.read(body(stale), "$.code")).isEqualTo("STALE_VERSION");
    assertThat(
            (String)
                JsonPath.read(
                    body(get(a, "/api/mandates/" + id)), "$.content.policyholder.lastName"))
        .isEqualTo("Erste Fassung");
  }

  /** Scenario 4: a change of a foreign mandate changes nothing and looks like a missing one. */
  @Test
  @DisplayName("fremdes Mandat: nichts geändert, Antwort wie nicht vorhanden, protokolliert")
  void foreignLikeUnknown() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    String foreign = createMandate(b);

    MvcResult foreignAnswer = update(a, foreign, 0, renamed("Übernommen"));
    MvcResult unknownAnswer = update(a, "AAAAAAAAAAAAAAAAAAAAAA", 0, renamed("Übernommen"));

    assertThat(foreignAnswer.getResponse().getStatus()).isEqualTo(404);
    assertThat(unknownAnswer.getResponse().getStatus()).isEqualTo(404);
    assertThat((String) JsonPath.read(body(foreignAnswer), "$.code"))
        .isEqualTo(JsonPath.read(body(unknownAnswer), "$.code"));
    assertThat(
            count(
                "security_events",
                new Document("type", "MANDATE_NOT_ACCESSIBLE").append("userId", a.id().value())))
        .isEqualTo(2);
    assertThat(
            (String)
                JsonPath.read(
                    body(get(b, "/api/mandates/" + foreign)), "$.content.policyholder.lastName"))
        .isEqualTo(MandateTestData.NAME);
  }

  /**
   * Scenario 5: raising a sum by 5,000 moves the total from 100,000 to 105,000; changed through the
   * single values, because the sums 1 to 4 follow the positions (017 FR-002).
   */
  @Test
  @DisplayName("Summe 100.000 € um 5.000 € erhöht: neu 105.000, alt 100.000")
  void totalsAfterRaise() throws Exception {
    TrustedPerson a = loggedIn();
    String id =
        create(
            a,
            with(
                true,
                null,
                MandateTestData.sums("0", "0", "0", "0", "0", "0", "100000", "0", "0")));

    MvcResult result =
        update(
            a,
            id,
            0,
            with(
                true,
                null,
                MandateTestData.sums("0", "0", "0", "0", "0", "0", "100000", "5000", "0")));

    assertThat((String) JsonPath.read(body(result), "$.totalSumNew")).isEqualTo("105000.00");
    assertThat((String) JsonPath.read(body(result), "$.totalSumPrevious")).isEqualTo("100000.00");
    assertThat(log(id, "UPDATED").get(0).getList("fields", String.class))
        .containsExactly("insuredSums.fireBrigadeCosts", "totalSumNew", "totalSumPrevious");
  }

  /** Scenario 6: a change that keeps the total leaves both totals unchanged. */
  @Test
  @DisplayName("Änderung ohne neue Gesamtsumme: neu und alt unverändert")
  void totalsUnchanged() throws Exception {
    TrustedPerson a = loggedIn();
    String id =
        create(
            a,
            with(
                true,
                null,
                MandateTestData.sums("0", "0", "0", "0", "0", "0", "100000", "0", "0")));

    MvcResult result =
        update(
            a,
            id,
            0,
            with(
                true,
                null,
                MandateTestData.sums("0", "0", "0", "0", "0", "0", "95000", "5000", "0")));

    assertThat((String) JsonPath.read(body(result), "$.totalSumNew")).isEqualTo("100000.00");
    assertThat((String) JsonPath.read(body(result), "$.totalSumPrevious")).isEqualTo("0.00");
    assertThat(log(id, "UPDATED").get(0).getList("fields", String.class))
        .containsExactly("insuredSums.precautionaryCover", "insuredSums.fireBrigadeCosts");
  }

  /**
   * A sum 1 to 4 without positions can no longer be entered: any value other than 0.00 is rejected,
   * nothing is stored; a stale version is reported first (spec 017 FR-002, US1 scenario 4, plan
   * T-S2).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Summe ohne Positionen ungleich 0,00 abgewiesen; veraltete Version zuerst")
  void sumWithoutPositionsCannotBeEntered() throws Exception {
    TrustedPerson a = loggedIn();
    String id = create(a, MandateTestData.valid());
    MandateInput entered =
        with(
            true,
            null,
            MandateTestData.sums("0", "5000", "0", "0", "0", "0", "2000", "1300.80", "99.20"));

    MvcResult rejected = update(a, id, 0, entered);
    assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
    List<String> fields = JsonPath.read(body(rejected), "$.errors[*].field");
    List<String> codes = JsonPath.read(body(rejected), "$.errors[*].code");
    assertThat(fields).containsExactly("insuredSums.deadStock");
    assertThat(codes).containsExactly("COMPUTED_FROM_POSITIONS");
    assertThat(body(rejected)).doesNotContain("5000");
    assertThat(log(id, "UPDATED")).isEmpty();

    MvcResult stale = update(a, id, 3, entered);
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
    assertThat(body(stale)).contains("STALE_VERSION");
  }

  /** Saving without change creates no version, no log entry and counts nothing. */
  @Test
  @DisplayName("ohne inhaltliche Änderung keine neue Version und kein Eintrag")
  void noChangeNoVersion() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = update(a, id, 0, MandateTestData.valid());

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    assertThat((Integer) JsonPath.read(body(result), "$.version")).isZero();
    assertThat(log(id, "UPDATED")).isEmpty();
    assertThat(count("usage_limits", new Document("kind", "MANDATE_CHANGE"))).isZero();
  }

  /** FR-070: switching off the direct debit removes the bank account; the log keeps the old one. */
  @Test
  @DisplayName("Einzugsermächtigung auf Nein entfernt die Bankverbindung")
  void removesBankAccount() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);

    MvcResult result = update(a, id, 0, with(false, null, MandateTestData.valid().insuredSums()));

    assertThat(result.getResponse().getStatus()).isEqualTo(200);
    Object bank = JsonPath.read(body(get(a, "/api/mandates/" + id)), "$.content.bankAccount");
    assertThat(bank).isNull();
    Document entry = log(id, "UPDATED").get(0);
    assertThat(values(id, entry))
        .containsEntry("directDebit", List.of("true", "false"))
        .containsEntry("bankAccount.iban", java.util.Arrays.asList(MandateTestData.IBAN, null));
  }

  /** FR-071: the handover date is set once within 480 hours and can then not be changed. */
  @Test
  @DisplayName("Unterlagen ausgehändigt am: einmal setzbar, danach unveränderlich")
  void handoverOnce() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    InsuredSumsInput sums = MandateTestData.valid().insuredSums();

    MvcResult set = update(a, id, 0, with(true, "2026-11-28", sums));
    MvcResult changed = update(a, id, 1, with(true, "2026-11-27", sums));
    MvcResult removed = update(a, id, 1, with(true, null, sums));

    assertThat(set.getResponse().getStatus()).isEqualTo(200);
    assertThat((Boolean) JsonPath.read(body(set), "$.documentsHandoverEditable")).isFalse();
    assertThat((String) JsonPath.read(body(set), "$.objectionPossibleUntil"))
        .isEqualTo("2026-12-18");
    for (MvcResult rejected : List.of(changed, removed)) {
      assertThat(rejected.getResponse().getStatus()).isEqualTo(422);
      assertThat((String) JsonPath.read(body(rejected), "$.errors[0].field"))
          .isEqualTo("documentsHandedOverOn");
      assertThat((String) JsonPath.read(body(rejected), "$.errors[0].code"))
          .isEqualTo("NOT_CHANGEABLE");
    }
  }

  /** FR-071: after 480 hours the handover date can no longer be recorded. */
  @Test
  @DisplayName("nach 480 Stunden ist das Aushändigungsdatum nicht mehr erfassbar")
  void handoverPeriodOver() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    storeDirectly(
        id, new Document("createdAt", Date.from(clock.instant().minus(Duration.ofDays(20)))));

    MvcResult result =
        update(a, id, 0, with(true, "2026-11-20", MandateTestData.valid().insuredSums()));

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat((String) JsonPath.read(body(result), "$.errors[0].code"))
        .isEqualTo("NOT_CHANGEABLE");
  }

  /** FR-028: archived mandates, also by effective status, cannot be changed. */
  @Test
  @DisplayName("archiviert → ARCHIVED und ARCHIVED_CHANGE_REJECTED")
  void rejectsArchived() throws Exception {
    TrustedPerson a = loggedIn();
    String archived = createMandate(a);
    String endedLastYear = createMandate(a);
    storeDirectly(archived, new Document("status", "ARCHIVED"));
    storeDirectly(
        endedLastYear,
        new Document(
            "termination",
            new Document("kind", "ORDINARY")
                .append("endsOn", "2025-12-31")
                .append("receivedOn", "2025-03-01")));

    for (String id : List.of(archived, endedLastYear)) {
      MvcResult result = update(a, id, 0, renamed("Geändert"));
      assertThat(result.getResponse().getStatus()).isEqualTo(409);
      assertThat((String) JsonPath.read(body(result), "$.code")).isEqualTo("ARCHIVED");
    }
    assertThat(count("security_events", new Document("type", "ARCHIVED_CHANGE_REJECTED")))
        .isEqualTo(2);
    assertThat(count("change_log", new Document("action", "UPDATED"))).isZero();
  }

  /** FR-056: the 21st change of the day is rejected. */
  @Test
  @DisplayName("21. Änderung am Tag → 429")
  void limitsChanges() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    mongo
        .getCollection("usage_limits")
        .insertOne(
            new Document("_id", a.id() + ":MANDATE_CHANGE:2026-11-29")
                .append("count", 20)
                .append("userId", a.id().value())
                .append("kind", "MANDATE_CHANGE")
                .append("expireAt", Date.from(clock.instant().plus(Duration.ofDays(2)))));

    MvcResult result = update(a, id, 0, renamed("Zu viel"));

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat((Integer) JsonPath.read(body(get(a, "/api/mandates/" + id)), "$.version")).isZero();
  }

  /** FR-025: owner, number, totals and status cannot be passed in. */
  @Test
  @DisplayName("vom System geführte Werte in der Eingabe → 400")
  void rejectsSystemFields() throws Exception {
    TrustedPerson a = loggedIn();
    String id = createMandate(a);
    ObjectNode body = JSON.createObjectNode();
    body.put("version", 0);
    ObjectNode content = JSON.valueToTree(MandateTestData.valid());
    content.put("totalSumNew", "1.00");
    body.set("content", content);
    ObjectNode withStatus = body.deepCopy();
    ((ObjectNode) withStatus.get("content")).remove("totalSumNew");
    withStatus.put("status", "ARCHIVED");

    assertThat(send(a, id, MandateTestData.json(body)).getResponse().getStatus()).isEqualTo(400);
    assertThat(send(a, id, MandateTestData.json(withStatus)).getResponse().getStatus())
        .isEqualTo(400);
    assertThat((Integer) JsonPath.read(body(get(a, "/api/mandates/" + id)), "$.version")).isZero();
  }
}
