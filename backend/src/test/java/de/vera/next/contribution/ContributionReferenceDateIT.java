package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.mandate.internal.web.MandateInput;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Collection for a chosen reference day (027 US2; FR-018 to FR-022, SC-007; plan T-B3): in January
 * for the year before, as if it had been created on 31 December.
 */
class ContributionReferenceDateIT extends ContributionTestSupport {

  private static final String YEAR_END = "2026-12-31";

  private static final LocalDateTime IN_JANUARY = LocalDateTime.of(2027, 1, 15, 10, 0);

  /** Am 15.01. mit Bezugstag 31.12. zählen dieselben Mandate und Beträge wie am 31.12. */
  @Test
  @DisplayName("Einzug im Januar für den 31.12. entspricht dem Einzug am 31.12.")
  void sameAsOnTheDay() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2026, 12, 31, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    MandateInput valid = MandateTestData.valid();
    TestVersion start = new TestVersion("2026-01-01", "100000.00");
    String raisedLater = contract(owner, valid, start, new TestVersion("2027-01-01", "900000.00"));
    String terminated = contract(owner, valid, start);
    storeDirectly(terminated, new Document("termination", termination(YEAR_END)));
    String excluded = contract(owner, valid, start);
    storeDirectly(
        excluded,
        new Document("status", "ARCHIVED").append("termination", termination("2027-01-10")));
    String cash = contract(owner, withoutDirectDebit(), start);
    contract(owner, startingIn2027(), new TestVersion("2027-01-01", "100000.00"));
    for (String mark : List.of("restrictedAt", "reducedAt")) {
      storeDirectly(
          contract(owner, valid, start),
          new Document("status", "ARCHIVED")
              .append("termination", termination(YEAR_END))
              .append("retention", new Document(mark, Date.from(clock.instant()))));
    }
    JsonNode onTheDay = preview(debit, YEAR_END);

    clock.setBerlinTime(IN_JANUARY);
    storeDirectly(terminated, new Document("status", "ARCHIVED"));
    TrustedPerson later = logInAgain(debit);
    JsonNode inJanuary = preview(later, YEAR_END);

    for (String field :
        List.of(
            "fiscalYear",
            "premiumRate",
            "debitCount",
            "debitSum",
            "listCount",
            "listSum",
            "list")) {
      assertThat(inJanuary.path(field)).as(field).isEqualTo(onTheDay.path(field));
    }
    assertThat(inJanuary.path("fiscalYear").path("label").asString()).isEqualTo("2026");
    assertThat(inJanuary.path("referenceDate").asString()).isEqualTo(YEAR_END);
    assertThat(inJanuary.path("reductionCutoff").asString()).isEqualTo("2026-02-28");
    assertThat(inJanuary.path("archivedCount").asInt()).isEqualTo(2);
    assertThat(inJanuary.path("list")).hasSize(1);
    assertThat(inJanuary.path("list").get(0).path("mandateNumber").asInt()).isEqualTo(number(cash));
    assertThat(amounts(file(later, inJanuary)))
        .isEqualTo(
            Map.of(
                number(raisedLater),
                "60.00",
                number(terminated),
                "60.00",
                number(excluded),
                "60.00"));
    assertEvent("CONTRIBUTION_FILE_CREATED");
    assertEvent("CONTRIBUTION_PREVIEWED");
  }

  /**
   * The last event of a type names days and counts of the collection, no numbers of mandates and no
   * amounts (FR-012).
   *
   * @param type the type
   */
  private void assertEvent(String type) {
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", type))
            .sort(new Document("occurredAt", -1))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class))
        .containsEntry("referenceDate", "20261231")
        .containsEntry("cutoffDate", "20260228")
        .containsEntry("raisedCount", "0")
        .containsEntry("archivedCount", "2");
    assertThat(event.toJson()).doesNotContain("60.00", "180.00", "100000", MandateTestData.NAME);
  }

  /** Eine nach dem Bezugstag widerrufene Einzugsermächtigung macht das Mandat zum Barzahler. */
  @Test
  @DisplayName("nach dem Bezugstag widerrufene Ermächtigung: nur auf der Liste, nie in der Datei")
  void revokedAfterwards() throws Exception {
    clock.setBerlinTime(IN_JANUARY);
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    TestVersion start = new TestVersion("2026-01-01", "100000.00");
    String kept = contract(owner, MandateTestData.valid(), start);
    String revoked = contract(owner, MandateTestData.valid(), start);
    updateMandate(owner, revoked, versionOf(owner, revoked), withoutDirectDebit());

    JsonNode preview = preview(debit, YEAR_END);

    assertThat(preview.path("list")).hasSize(1);
    assertThat(preview.path("list").get(0).path("mandateNumber").asInt())
        .isEqualTo(number(revoked));
    assertThat(preview.path("list").get(0).path("contribution").asString()).isEqualTo("60.00");
    assertThat(amounts(file(debit, preview))).isEqualTo(Map.of(number(kept), "60.00"));
  }

  /** Auch ein archiviertes Mandat lässt sich auf Barzahler umstellen (FR-020, FR-024). */
  @Test
  @DisplayName("nach der Archivierung widerrufen: nur auf der Liste, nie in der Datei")
  void revokedAfterArchiving() throws Exception {
    clock.setBerlinTime(IN_JANUARY);
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    String revoked =
        contract(owner, MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));
    storeDirectly(
        revoked, new Document("status", "ARCHIVED").append("termination", termination(YEAR_END)));
    JsonNode before = preview(debit, YEAR_END);
    assertThat(before.path("debitCount").asInt()).isEqualTo(1);

    MvcResult revocation =
        owner
            .browser()
            .sendJson(
                post("/api/mandates/" + revoked + "/direct-debit/revocation"),
                "{\"version\":" + versionOf(owner, revoked) + ",\"confirmed\":true}");

    assertThat(revocation.getResponse().getStatus()).isEqualTo(200);
    renew(debit);
    assertThat(conflict(send(debit, "/file", fileChoice(before, false))))
        .isEqualTo("PREVIEW_OUTDATED");
    JsonNode after = preview(debit, YEAR_END);
    assertThat(after.path("debitCount").asInt()).isZero();
    assertThat(after.path("list").get(0).path("mandateNumber").asInt()).isEqualTo(number(revoked));
    assertThat(after.path("list").get(0).path("contribution").asString()).isEqualTo("60.00");
  }

  /** Zulässig sind die Tage vom ersten Tag des vorigen Jahres bis heute in Europe/Berlin. */
  @Test
  @DisplayName("Grenzen des Bezugstags; nur Tage außerhalb werden protokolliert")
  void limits() throws Exception {
    // 2027-01-14 in UTC, already 2027-01-15 in Berlin.
    clock.setBerlinTime(LocalDateTime.of(2027, 1, 15, 0, 30));
    TrustedPerson debit = readyHolder();
    JsonNode overview = overview(debit);
    assertThat(overview.path("today").asString()).isEqualTo("2027-01-15");
    assertThat(overview.path("earliestReferenceDate").asString()).isEqualTo("2026-01-01");
    assertThat(overview.path("suggestedReferenceDate").asString()).isEqualTo(YEAR_END);
    assertThat(overview.path("fiscalYears").get(0).path("reductionCutoff").asString())
        .isEqualTo("2027-02-28");
    assertThat(overview.path("fiscalYears").get(1).path("reductionCutoff").asString())
        .isEqualTo("2026-02-28");

    assertThat(preview(debit, "2026-01-01").path("fiscalYear").path("label").asString())
        .isEqualTo("2026");
    assertThat(preview(debit, "2027-01-15").path("fiscalYear").path("label").asString())
        .isEqualTo("2027");
    long before = events("CONTRIBUTION_REJECTED");
    assertThat(refusedDay(debit, "")).isEqualTo("referenceDate REQUIRED");
    assertThat(refusedDay(debit, "31.12.2026")).isEqualTo("referenceDate INVALID");
    assertThat(refusedDay(debit, "2026-02-30")).isEqualTo("referenceDate INVALID");
    assertThat(events("CONTRIBUTION_REJECTED")).isEqualTo(before);
    assertThat(refusedDay(debit, "2027-01-16")).isEqualTo("referenceDate OUT_OF_RANGE");
    assertThat(refusedDay(debit, "2025-12-31")).isEqualTo("referenceDate OUT_OF_RANGE");
    assertThat(rejected("REFERENCE_DATE_NOT_ALLOWED")).isEqualTo(2);
    ObjectNode missing = choice(debit, YEAR_END);
    missing.remove("referenceDate");
    assertThat(fieldError(send(debit, "/preview", missing))).isEqualTo("referenceDate REQUIRED");
  }

  /** Beginnt das Wirtschaftsjahr am 01.07., kann der Stichtag nach dem Bezugstag liegen. */
  @Test
  @DisplayName("Wirtschaftsjahr ab 01.07.; Stichtag nach dem Bezugstag zählt nicht")
  void fiscalYearFromJuly() throws Exception {
    TrustedPerson admin = administrator();
    renew(admin);
    ObjectNode settings = settingsBody(0, CREDITOR_ID).put("fiscalYearStart", "07-01");
    ((ObjectNode) settings.path("premiumRates").get(0)).put("validFrom", "2025-01-01");
    assertThat(change(admin, settings).getResponse().getStatus()).isEqualTo(200);
    TrustedPerson debit = holder();
    confirm(debit);
    contract(
        loggedIn(),
        MandateTestData.valid(),
        new TestVersion("2026-01-01", "150000.00"),
        new TestVersion("2026-05-01", "100000.00"));

    JsonNode overview = overview(debit);
    assertThat(overview.path("earliestReferenceDate").asString()).isEqualTo("2025-07-01");
    assertThat(overview.path("suggestedReferenceDate").asString()).isEqualTo("2026-06-30");

    JsonNode previous = preview(debit, "2026-06-30");
    assertThat(previous.path("fiscalYear").path("label").asString()).isEqualTo("2025/26");
    assertThat(previous.path("reductionCutoff").asString()).isEqualTo("2026-02-28");
    assertThat(previous.path("debitSum").asString()).isEqualTo("90.00");

    JsonNode running = preview(debit, "2026-11-29");
    assertThat(running.path("fiscalYear").path("label").asString()).isEqualTo("2026/27");
    assertThat(running.path("reductionCutoff").asString()).isEqualTo("2027-02-28");
    assertThat(running.path("debitSum").asString()).isEqualTo("60.00");
  }

  /** Die Warnung hängt am Wirtschaftsjahr: ein anderer Tag umgeht sie nicht (plan T-B3). */
  @Test
  @DisplayName("Warnung vor einer weiteren Datei auch bei anderem Tag desselben Jahres")
  void warnsPerFiscalYear() throws Exception {
    clock.setBerlinTime(IN_JANUARY);
    TrustedPerson debit = readyHolder();
    contract(loggedIn(), MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));
    file(debit, preview(debit, YEAR_END));

    JsonNode otherDay = preview(debit, "2026-12-30");

    assertThat(otherDay.path("previousRuns")).hasSize(1);
    assertThat(otherDay.path("previousRuns").get(0).path("referenceDate").asString())
        .isEqualTo(YEAR_END);
    assertThat(conflict(send(debit, "/file", fileChoice(otherDay, false))))
        .isEqualTo("REPEAT_NOT_CONFIRMED");
    JsonNode nextYear = preview(debit, "2027-01-15");
    assertThat(nextYear.path("previousRuns")).isEmpty();
    assertThat(send(debit, "/file", fileChoice(nextYear, false)).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * Nach der Umstellung auf den 01.07. zählt die Datei für 2026 für beide Jahre, die sie berührt.
   */
  @Test
  @DisplayName("Warnung vor einer weiteren Datei auch nach Umstellung des Wirtschaftsjahres (#132)")
  void warnsAfterChangeOfFiscalYear() throws Exception {
    TrustedPerson admin = administrator();
    renew(admin);
    assertThat(change(admin, longRate(0)).getResponse().getStatus()).isEqualTo(200);
    TrustedPerson debit = holder();
    confirm(debit);
    contract(loggedIn(), MandateTestData.valid(), new TestVersion("2025-01-01", "100000.00"));
    file(debit, preview(debit, "2026-11-29"));
    ObjectNode july =
        longRate(1).put("fiscalYearStart", "07-01").put("confirmCollectedYears", true);
    assertThat(change(admin, july).getResponse().getStatus()).isEqualTo(200);

    JsonNode running = preview(debit, "2026-11-29");
    assertThat(running.path("fiscalYear").path("label").asString()).isEqualTo("2026/27");
    assertThat(running.path("previousRuns")).hasSize(1);
    for (JsonNode year : overview(debit).path("fiscalYears")) {
      assertThat(year.path("runs")).isEmpty();
    }
    assertThat(conflict(send(debit, "/file", fileChoice(running, false))))
        .isEqualTo("REPEAT_NOT_CONFIRMED");
    JsonNode previous = preview(debit, "2026-06-30");
    assertThat(previous.path("fiscalYear").path("label").asString()).isEqualTo("2025/26");
    assertThat(previous.path("previousRuns")).hasSize(1);
    assertThat(conflict(send(debit, "/file", fileChoice(previous, false))))
        .isEqualTo("REPEAT_NOT_CONFIRMED");

    assertThat(rejected("REPEAT_NOT_CONFIRMED")).isEqualTo(2);
    assertThat(send(debit, "/file", fileChoice(running, true)).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(
            count(
                "security_events",
                new Document("type", "CONTRIBUTION_FILE_CREATED")
                    .append("details.action", "REPEAT_CONFIRMED")))
        .isEqualTo(1);
  }

  /** Gewarnt wird nur vor Dateien, deren Wirtschaftsjahr mindestens einen Tag gemeinsam hat. */
  @Test
  @DisplayName("Warnung ab einem gemeinsamen Tag, nicht bei angrenzendem Wirtschaftsjahr")
  void warnsOnlyForOverlappingYears() throws Exception {
    TrustedPerson debit = readyHolder();
    contract(loggedIn(), MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));
    file(debit, preview(debit, "2026-11-29"));
    Document stored = mongo.getCollection("contribution_runs").find().first();
    assertThat(stored).isNotNull();
    List<String> starts =
        List.of("2025-01-01", "2025-01-02", "2025-07-01", "2026-12-31", "2027-01-01");
    for (String start : starts) {
      mongo
          .getCollection("contribution_runs")
          .insertOne(
              new Document(stored)
                  .append("_id", start)
                  .append("fiscalYearStart", start)
                  .append("createdByName", start));
    }

    assertThat(preview(debit, "2026-11-29").path("previousRuns"))
        .extracting(run -> run.path("createdBy").asString())
        .containsExactlyInAnyOrder(debit.username(), "2025-01-02", "2025-07-01", "2026-12-31");
  }

  /**
   * Valid settings whose premium rate also covers the fiscal year 2025/26.
   *
   * @param version the version read before
   * @return the body
   */
  private static ObjectNode longRate(long version) {
    ObjectNode body = settingsBody(version, CREDITOR_ID);
    ((ObjectNode) body.path("premiumRates").get(0)).put("validFrom", "2025-01-01");
    return body;
  }

  /** Fälligkeitstag und Formatversion richten sich nach dem Tag der Erzeugung. */
  @Test
  @DisplayName("Fälligkeitstag und Formatversion gelten für heute, nicht für den Bezugstag")
  void checksAgainstToday() throws Exception {
    TrustedPerson debit = readyHolder();

    assertThat(
            conflict(
                send(
                    debit,
                    "/preview",
                    choice(debit, "2026-11-01").put("formatVersion", "pain.008.001.02"))))
        .isEqualTo("FORMAT_VERSION_NOT_ALLOWED");
    assertThat(
            conflict(
                send(debit, "/preview", choice(debit, "2026-11-01").put("dueDate", "2026-11-04"))))
        .isEqualTo("DUE_DATE_NOT_ALLOWED");
  }

  /** Geänderte Mandate oder Einstellungen verlangen eine neue Vorschau (FR-021). */
  @Test
  @DisplayName(
      "nach geänderter Ermächtigung, Version oder Prämiensatz keine Datei ohne neue Vorschau")
  void outdatedPreview() throws Exception {
    TrustedPerson admin = administrator();
    configure(admin);
    TrustedPerson debit = holder();
    confirm(debit);
    TrustedPerson owner = loggedIn();
    TestVersion start = new TestVersion("2026-01-01", "100000.00");
    contract(owner, MandateTestData.valid(), start);
    String changed = contract(owner, MandateTestData.valid(), start);
    renew(debit);

    JsonNode beforeRevocation = preview(debit, "2026-11-29");
    updateMandate(owner, changed, versionOf(owner, changed), withoutDirectDebit());
    assertThat(conflict(send(debit, "/file", fileChoice(beforeRevocation, false))))
        .isEqualTo("PREVIEW_OUTDATED");

    JsonNode beforeVersion = preview(debit, "2026-11-29");
    contract(owner, MandateTestData.valid(), start);
    assertThat(conflict(send(debit, "/file", fileChoice(beforeVersion, false))))
        .isEqualTo("PREVIEW_OUTDATED");

    JsonNode beforeRate = preview(debit, "2026-11-29");
    ObjectNode settings = settingsBody(1, CREDITOR_ID);
    ((ObjectNode) settings.path("premiumRates").get(0)).put("perMille", "0.7");
    assertThat(change(admin, settings).getResponse().getStatus()).isEqualTo(200);
    assertThat(conflict(send(debit, "/file", fileChoice(beforeRate, false))))
        .isEqualTo("PREVIEW_OUTDATED");

    assertThat(rejected("PREVIEW_OUTDATED")).isEqualTo(3);
    assertThat(count("contribution_runs", new Document())).isZero();
    assertThat(events("CONTRIBUTION_FILE_CREATED")).isZero();
    assertThat(
            send(debit, "/file", fileChoice(preview(debit, "2026-11-29"), false))
                .getResponse()
                .getStatus())
        .isEqualTo(200);
  }

  /** Ohne lesbare Zahlen der Vorschau entsteht keine Datei. */
  @Test
  @DisplayName("Zahlen der Vorschau fehlen oder sind unlesbar: Fehler am Feld")
  void expectedIsRequired() throws Exception {
    TrustedPerson debit = readyHolder();
    createClosedMandate(loggedIn());
    JsonNode preview = preview(debit, "2026-11-29");
    renew(debit);

    ObjectNode missing = fileChoice(preview, false);
    missing.remove("expected");
    assertThat(fieldError(send(debit, "/file", missing))).isEqualTo("expected REQUIRED");
    for (String sum : List.of("", "2,40", "2.4", "-2.40", "1e3", "99999999999999999999.00")) {
      ObjectNode unreadable = fileChoice(preview, false);
      ((ObjectNode) unreadable.path("expected")).put("debitSum", sum);
      assertThat(fieldError(send(debit, "/file", unreadable)))
          .as(sum)
          .isEqualTo("expected INVALID");
    }
    ObjectNode negative = fileChoice(preview, false);
    ((ObjectNode) negative.path("expected")).put("listCount", -1);
    assertThat(fieldError(send(debit, "/file", negative))).isEqualTo("expected INVALID");
    ObjectNode incomplete = fileChoice(preview, false);
    ((ObjectNode) incomplete.path("expected")).remove("listSum");
    assertThat(fieldError(send(debit, "/file", incomplete))).isEqualTo("expected INVALID");
    assertThat(count("contribution_runs", new Document())).isZero();
  }

  /** Ein nicht lesbares Mandat bricht Vorschau und Datei ab (FR-022). */
  @Test
  @DisplayName("nicht lesbares Mandat: weder Vorschau noch Datei noch Eintrag")
  void unreadableMandate() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    createClosedMandate(owner);
    String broken = createClosedMandate(owner);
    JsonNode preview = preview(debit, "2026-11-29");
    storeDirectly(broken, new Document("content", new Binary(new byte[64])));
    renew(debit);

    MvcResult again = send(debit, "/preview", choice(debit, "2026-11-29"));
    MvcResult file = send(debit, "/file", fileChoice(preview, false));

    assertThat(again.getResponse().getStatus()).isEqualTo(500);
    assertThat(file.getResponse().getStatus()).isEqualTo(500);
    assertThat(file.getResponse().getHeader("Content-Disposition")).isNull();
    assertThat(count("contribution_runs", new Document())).isZero();
  }

  /**
   * Sends a preview for a refused day.
   *
   * @param person the holder
   * @param day the day
   * @return field and code
   * @throws Exception if the request fails
   */
  private static String refusedDay(TrustedPerson person, String day) throws Exception {
    return fieldError(send(person, "/preview", choice(person, day)));
  }
}
