package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.mongodb.client.MongoClient;
import de.vera.next.contribution.internal.ContributionStore;
import de.vera.next.contribution.internal.DatedPeriod;
import de.vera.next.contribution.internal.ReductionCutoff;
import de.vera.next.identity.AccountRole;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.MongoTestSupport;
import java.io.ByteArrayInputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Settings, notice, preview and file of the contribution collection (009 US1 to US5; FR-001 to
 * FR-022; plan T-C1 to T-C8). The test clock stands at 2026-11-29 (Sunday), so the earliest due
 * date is 2026-12-01 and only pain.008.001.08 is valid with the shipped settings.
 */
class ContributionIT extends ContributionTestSupport {

  @Autowired private ContributionStore settings;

  /** nur die Rolle Lastschrift erreicht Übersicht, Vorschau und Datei; Admin allein nicht. */
  @Test
  @DisplayName(
      "nur die Rolle Lastschrift erreicht Übersicht, Vorschau und Datei; Admin allein nicht")
  void onlyRole() throws Exception {
    TrustedPerson trusted = loggedIn();
    TrustedPerson admin = administrator();
    TrustedPerson debit = holder();

    assertThat(
            trusted.browser().send(MockMvcRequestBuilders.get(OVERVIEW)).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(admin.browser().send(MockMvcRequestBuilders.get(OVERVIEW)).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(
            admin
                .browser()
                .sendJson(post(OVERVIEW + "/preview"), today())
                .getResponse()
                .getStatus())
        .isEqualTo(403);
    assertThat(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)).getResponse().getStatus())
        .isEqualTo(200);
    assertThat(debit.browser().send(MockMvcRequestBuilders.get(SETTINGS)).getResponse().getStatus())
        .isEqualTo(403);
    assertThat(
            mvc.perform(MockMvcRequestBuilders.get(OVERVIEW)).andReturn().getResponse().getStatus())
        .isEqualTo(401);
  }

  /** Einstellungen: erneute Anmeldung, Prüfung je Feld, Verlauf und Ereignis ohne Werte. */
  @Test
  @DisplayName("Einstellungen: erneute Anmeldung, Prüfung je Feld, Verlauf und Ereignis ohne Werte")
  void settings() throws Exception {
    TrustedPerson admin = administrator();

    JsonNode initial = json(admin.browser().send(MockMvcRequestBuilders.get(SETTINGS)));
    assertThat(initial.path("version").asLong()).isZero();
    assertThat(initial.path("fiscalYearStart").asString()).isEqualTo("01-01");
    assertThat(initial.path("formatVersions")).hasSize(2);

    MvcResult refused = change(admin, settingsBody(0, CREDITOR_ID));
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");

    renew(admin);
    MvcResult invalid = change(admin, settingsBody(0, "DE97ZZZ09999999999"));
    assertThat(invalid.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(invalid)).contains("creditor.id");

    ObjectNode overlap = settingsBody(0, CREDITOR_ID);
    overlap
        .withArray("premiumRates")
        .addObject()
        .put("perMille", "0.7")
        .put("validFrom", "2026-06-01");
    MvcResult overlapping = change(admin, overlap);
    assertThat(overlapping.getResponse().getStatus()).isEqualTo(422);
    assertThat(body(overlapping)).contains("premiumRates[1].validFrom").contains("OVERLAP");

    MvcResult changed = change(admin, settingsBody(0, CREDITOR_ID));
    assertThat(changed.getResponse().getStatus()).isEqualTo(200);
    assertThat(json(changed).path("version").asLong()).isEqualTo(1);
    assertThat(json(changed).path("creditor").path("iban").asString()).isEqualTo(CLUB_IBAN);
    assertThat(count("contribution_history", new Document())).isEqualTo(1);
    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "CONTRIBUTION_SETTINGS_CHANGED"))
            .first();
    assertThat(event).isNotNull();
    assertThat(event.get("details", Document.class).getString("kind")).isEqualTo("CREDITOR");
    assertThat(event.toJson()).doesNotContain(CLUB_IBAN).doesNotContain(CREDITOR_ID);

    MvcResult stale = change(admin, settingsBody(0, CREDITOR_ID));
    assertThat(stale.getResponse().getStatus()).isEqualTo(409);
  }

  /** Auch ein allein geänderter Vermerk eines Prämiensatzes wird gespeichert (009 FR-006). */
  @Test
  @DisplayName("Prämiensatz: nur der Vermerk geändert wird gespeichert und steht im Verlauf")
  void noteOfRateOnly() throws Exception {
    TrustedPerson admin = administrator();
    configure(admin);
    ObjectNode body = settingsBody(1, CREDITOR_ID);
    ((ObjectNode) body.path("premiumRates").get(0)).put("note", "Beschluss 2");
    // The history is sorted by time, so the change must be later than the first configuration.
    clock.advance(Duration.ofSeconds(1));

    JsonNode saved = json(change(admin, body));

    assertThat(saved.path("version").asLong()).isEqualTo(2);
    assertThat(saved.path("premiumRates").get(0).path("note").asString()).isEqualTo("Beschluss 2");
    JsonNode history =
        json(admin.browser().send(MockMvcRequestBuilders.get("/api/admin/contribution/history")));
    JsonNode entry = history.get(0).path("changes").get(0);
    assertThat(entry.path("field").asString()).isEqualTo("PREMIUM_RATES");
    assertThat(entry.path("before").asString())
        .isEqualTo("0,6 ‰ ab 01.01.2026 (Beschluss der Vorstandschaft)");
    assertThat(entry.path("after").asString()).isEqualTo("0,6 ‰ ab 01.01.2026 (Beschluss 2)");
  }

  /** Stichtag: ohne gespeicherten Eintrag gilt Ende Februar, gespeicherte bleiben unverändert. */
  @Test
  @DisplayName("027: ohne gespeicherten Stichtag gilt Ende Februar, gespeicherte bleiben erhalten")
  void storedCutoffs() throws Exception {
    configure(administrator());
    ReductionCutoff shipped =
        new ReductionCutoff(2, null, new DatedPeriod(LocalDate.of(2000, 1, 1), null), null);
    assertThat(settings.stored().settings().reductionCutoffs()).containsExactly(shipped);

    setCutoffs(null);
    assertThat(settings.stored().settings().reductionCutoffs()).containsExactly(shipped);

    setCutoffs(
        List.of(
            new Document("month", 2)
                .append("validFrom", "2000-01-01")
                .append("validUntil", "2027-12-31"),
            new Document("month", 3)
                .append("day", 31)
                .append("validFrom", "2028-01-01")
                .append("note", "Beschluss 1")));
    assertThat(settings.stored().settings().reductionCutoffs())
        .containsExactly(
            new ReductionCutoff(
                2,
                null,
                new DatedPeriod(LocalDate.of(2000, 1, 1), LocalDate.of(2027, 12, 31)),
                null),
            new ReductionCutoff(
                3, 31, new DatedPeriod(LocalDate.of(2028, 1, 1), null), "Beschluss 1"));
  }

  /** Vier Augen: geänderte Gläubigerdaten sperren die Datei, bis eine andere Person bestätigt. */
  @Test
  @DisplayName("Vier Augen: geänderte Gläubigerdaten sperren, bis eine andere Person bestätigt")
  void creditorNotice() throws Exception {
    TrustedPerson admin = administrator();
    provisioning.grantRole(admin.username(), AccountRole.DIRECT_DEBIT);
    TrustedPerson debit = holder();
    configure(admin);

    MvcResult own = admin.browser().sendJson(post(OVERVIEW + "/preview"), today());
    assertThat(own.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(own).path("code").asString()).isEqualTo("CREDITOR_NOT_CHECKED");

    JsonNode overview = json(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)));
    JsonNode notice = overview.path("creditorNotice");
    assertThat(notice.path("after").path("iban").asString()).endsWith("20 51").startsWith("••••");
    assertThat(overview.toString()).doesNotContain(CLUB_IBAN);
    MvcResult blocked = debit.browser().sendJson(post(OVERVIEW + "/preview"), today());
    assertThat(json(blocked).path("code").asString()).isEqualTo("CREDITOR_NOT_CHECKED");

    MvcResult confirmed =
        debit
            .browser()
            .sendJson(
                post(OVERVIEW + "/creditor-review"),
                "{\"creditorVersion\":" + notice.path("creditorVersion").asLong() + "}");
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(204);
    assertThat(
            json(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)))
                .path("creditorNotice")
                .isNull())
        .isTrue();
    assertThat(
            debit
                .browser()
                .sendJson(post(OVERVIEW + "/preview"), today())
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(
            admin
                .browser()
                .sendJson(post(OVERVIEW + "/preview"), today())
                .getResponse()
                .getStatus())
        .isEqualTo(200);
  }

  /**
   * Vorschau, Liste und Datei: Beträge, Schema, keine Speicherung, Ereignis, Warnung bei
   * Wiederholung.
   */
  @Test
  @DisplayName("Vorschau, Liste, Datei: Beträge, Schema, Ereignis, Warnung bei Wiederholung")
  void previewAndFile() throws Exception {
    TrustedPerson admin = administrator();
    TrustedPerson debit = holder();
    configure(admin);
    confirm(debit);
    TrustedPerson owner = loggedIn();
    String withRemovedPosition = createMandate(owner);
    // The contribution follows the computed total: after removing the last position the sum is 0.00
    // again (017 FR-007).
    removePosition(
        owner,
        withRemovedPosition,
        addGeneralPosition(owner, withRemovedPosition, 0, "livestock", "100000"),
        1);
    // Only closed versions count for the contribution (020 FR-018).
    closeVersion(owner, withRemovedPosition);
    createClosedMandate(owner, withoutDirectDebit());
    String restricted = createClosedMandate(owner);
    storeDirectly(
        restricted,
        new Document("retention", new Document("restrictedAt", Date.from(clock.instant()))));
    createClosedMandate(owner, startingIn2027());
    String endingThisYear = createClosedMandate(owner);
    // A mandate whose version 1 is still open is no existing contract (020 FR-018).
    createMandate(owner);
    storeDirectly(endingThisYear, new Document("termination", termination("2026-12-31")));
    String ended = createClosedMandate(owner);
    storeDirectly(ended, new Document("termination", termination("2026-06-30")));

    JsonNode preview = preview(debit, "2026-11-29");
    assertThat(preview.path("debitCount").asInt()).isEqualTo(2);
    assertThat(preview.path("debitSum").asString()).isEqualTo("4.80");
    assertThat(preview.path("listCount").asInt()).isEqualTo(1);
    JsonNode entry = preview.path("list").get(0);
    assertThat(entry.path("reason").asString()).isEqualTo("NO_DIRECT_DEBIT");
    assertThat(entry.path("contribution").asString()).isEqualTo("2.40");
    assertThat(entry.path("policyholder").asString()).isEqualTo(MandateTestData.NAME);
    assertThat(preview.toString()).doesNotContain(MandateTestData.IBAN);
    assertThat(events("CONTRIBUTION_PREVIEWED")).isEqualTo(1);

    MvcResult withoutLogin = send(debit, "/file", fileChoice(preview, false));
    assertThat(withoutLogin.getResponse().getStatus()).isEqualTo(403);

    renew(debit);
    MvcResult file = send(debit, "/file", fileChoice(preview, false));
    assertThat(file.getResponse().getStatus()).isEqualTo(200);
    assertThat(file.getResponse().getHeader("Cache-Control")).contains("no-store");
    assertThat(file.getResponse().getHeader("Content-Disposition"))
        .contains("lastschrift-2026-pain.008.001.08-20261201.xml");
    byte[] xml = file.getResponse().getContentAsByteArray();
    SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI)
        .newSchema(getClass().getResource("/sepa/pain.008.001.08.xsd"))
        .newValidator()
        .validate(new StreamSource(new ByteArrayInputStream(xml)));
    String text = new String(xml, java.nio.charset.StandardCharsets.UTF_8);
    assertThat(text)
        .contains("<NbOfTxs>2</NbOfTxs><CtrlSum>4.80</CtrlSum>")
        .contains("<DtOfSgntr>2026-01-01</DtOfSgntr>")
        .contains("<IBAN>" + MandateTestData.IBAN + "</IBAN>")
        .contains("<Ustrd>Beitrag 2026 Mandat ");

    Document event =
        mongo
            .getCollection("security_events")
            .find(new Document("type", "CONTRIBUTION_FILE_CREATED"))
            .first();
    assertThat(event).isNotNull();
    Document details = event.get("details", Document.class);
    assertThat(details.getString("count")).isEqualTo("2");
    assertThat(details.getString("version")).isEqualTo("8");
    assertThat(details.getString("sha256")).hasSize(64);
    // 027 FR-012: days and counts only.
    assertThat(details)
        .containsEntry("referenceDate", "20261129")
        .containsEntry("cutoffDate", "20260228")
        .containsEntry("raisedCount", "0")
        .containsEntry("archivedCount", "0");
    assertThat(event.toJson()).doesNotContain(MandateTestData.IBAN).doesNotContain("Mustermann");
    assertThat(count("contribution_runs", new Document())).isEqualTo(1);

    MvcResult repeat = send(debit, "/file", fileChoice(preview, false));
    assertThat(repeat.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(repeat).path("code").asString()).isEqualTo("REPEAT_NOT_CONFIRMED");
    JsonNode runs =
        json(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)))
            .path("fiscalYears")
            .get(0)
            .path("runs");
    assertThat(runs).hasSize(1);
    assertThat(runs.get(0).path("createdBy").asString()).isEqualTo(debit.username());
    assertThat(runs.get(0).path("referenceDate").asString()).isEqualTo("2026-11-29");
    assertThat(runs.get(0).path("reductionCutoff").asString()).isEqualTo("2026-02-28");
    assertThat(runs.get(0).path("raisedCount").asInt()).isZero();
    assertThat(runs.get(0).path("archivedCount").asInt()).isZero();

    MvcResult confirmed = send(debit, "/file", fileChoice(preview, true));
    assertThat(confirmed.getResponse().getStatus()).isEqualTo(200);
    assertThat(count("contribution_runs", new Document("repeatConfirmed", true))).isEqualTo(1);
  }

  /** ungültige Auswahl wird mit Grund abgewiesen und protokolliert. */
  @Test
  @DisplayName("ungültige Auswahl wird mit Grund abgewiesen und protokolliert")
  void refusedChoices() throws Exception {
    TrustedPerson admin = administrator();
    TrustedPerson debit = holder();
    configure(admin);
    confirm(debit);

    assertThat(code(debit, "2026-11-29", "pain.008.001.02", "2026-12-01"))
        .isEqualTo("FORMAT_VERSION_NOT_ALLOWED");
    assertThat(code(debit, "2026-11-29", "pain.008.001.08", "2026-11-30"))
        .isEqualTo("DUE_DATE_NOT_ALLOWED");
    assertThat(code(debit, "2026-11-29", "pain.008.001.08", "2026-12-25"))
        .isEqualTo("DUE_DATE_NOT_ALLOWED");
    assertThat(code(debit, "2025-06-30", "pain.008.001.08", "2026-12-01"))
        .isEqualTo("NO_PREMIUM_RATE");
    assertThat(events("CONTRIBUTION_REJECTED")).isEqualTo(4);
  }

  /** Beispiele A bis D: beitragsrelevante Summe und Beitrag wie in der Spec (027 SC-001). */
  @Test
  @DisplayName("027: Beispiele A bis D ergeben 96, 90, 150 und 72 €, ohne Summen in der Datei")
  void examples() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    TestVersion start = new TestVersion("2026-01-01", "200000.00");
    TestVersion february = new TestVersion("2026-02-15", "150000.00");
    TestVersion april = new TestVersion("2026-04-10", "180000.00");
    MandateInput valid = MandateTestData.valid();
    String a =
        contract(owner, valid, start, february, april, new TestVersion("2026-10-01", "160000.00"));
    String b =
        contract(owner, valid, start, february, april, new TestVersion("2026-10-01", "120000.00"));
    String c =
        contract(
            owner,
            valid,
            new TestVersion("2026-01-01", "100000.00"),
            new TestVersion("2026-11-01", "250000.00"));
    String d =
        contract(
            owner,
            valid,
            new TestVersion("2026-04-01", "200000.00"),
            new TestVersion("2026-10-01", "120000.00"));

    JsonNode preview = preview(debit, "2026-11-29");
    assertThat(preview.path("debitCount").asInt()).isEqualTo(4);
    assertThat(preview.path("debitSum").asString()).isEqualTo("408.00");
    assertThat(preview.path("reductionCutoff").asString()).isEqualTo("2026-02-28");

    String xml = file(debit, preview);
    assertThat(amounts(xml))
        .isEqualTo(
            Map.of(
                number(a), "96.00", number(b), "90.00", number(c), "150.00", number(d), "72.00"));
    assertThat(xml)
        .doesNotContain("160000", "120000", "150000", "250000")
        .doesNotContain("160.000", "120.000", "150.000", "250.000");
    Document run = mongo.getCollection("contribution_runs").find().first();
    assertThat(run).isNotNull();
    assertThat(run.getInteger("raisedCount")).isEqualTo(1);
  }

  /** Genau die abweichenden Mandate stehen mit beiden Summen auf der Liste (FR-009, SC-003). */
  @Test
  @DisplayName("027: Liste der höheren beitragsrelevanten Summen, je Art der Zahlung, sortiert")
  void raisedList() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    TestVersion start = new TestVersion("2026-01-01", "150000.00");
    TestVersion reduced = new TestVersion("2026-10-01", "120000.00");
    MandateInput valid = MandateTestData.valid();
    String byDebit = contract(owner, valid, start, reduced);
    contract(owner, valid, start);
    String cash = contract(owner, withoutDirectDebit(), start, reduced);
    contract(owner, withoutDirectDebit(), start, new TestVersion("2026-10-01", "180000.00"));
    String invalid = contract(owner, valid, start, reduced);
    VersionedTestMandates.storeIban(mongo, protector, invalid, "GB82WEST1234569876543");

    JsonNode preview = preview(debit, "2026-11-29");

    JsonNode raised = preview.path("raised");
    assertThat(raised.valueStream().map(entry -> entry.path("mandateNumber").asInt()))
        .containsExactly(number(byDebit), number(cash), number(invalid));
    assertThat(raised.valueStream().map(entry -> entry.path("payment").asString()))
        .containsExactly("DIRECT_DEBIT", "CASH", "INVALID_BANK_ACCOUNT");
    for (JsonNode entry : raised) {
      // Nothing else: no IBAN, no address, no contact, no notes (FR-015).
      assertThat(entry.propertyNames())
          .containsExactlyInAnyOrder(
              "mandateNumber",
              "policyholder",
              "totalInsuredSum",
              "contributionBasis",
              "contribution",
              "payment");
      assertThat(entry.path("policyholder").asString()).isEqualTo(MandateTestData.NAME);
      assertThat(entry.path("totalInsuredSum").asString()).isEqualTo("120000.00");
      assertThat(entry.path("contributionBasis").asString()).isEqualTo("150000.00");
      assertThat(entry.path("contribution").asString()).isEqualTo("90.00");
    }
    assertThat(preview.path("list").valueStream().map(e -> e.path("totalInsuredSum").asString()))
        .containsExactly("120000.00", "180000.00", "120000.00");
    assertThat(preview.path("list").valueStream().map(e -> e.path("contributionBasis").asString()))
        .containsExactly("150000.00", "180000.00", "150000.00");
  }

  /** Ohne Abweichung ist die Liste leer. */
  @Test
  @DisplayName("027: keine höhere beitragsrelevante Summe: leere Liste")
  void nothingRaised() throws Exception {
    TrustedPerson debit = readyHolder();
    contract(loggedIn(), MandateTestData.valid(), new TestVersion("2026-01-01", "100000.00"));

    JsonNode raised = preview(debit, "2026-11-29").path("raised");

    assertThat(raised.isArray()).isTrue();
    assertThat(raised).isEmpty();
  }

  /** Am Stichtag senkt eine Reduzierung den Beitrag noch, am Tag danach nicht mehr. */
  @Test
  @DisplayName("027: „gültig ab“ am Stichtag senkt, am Tag danach nicht; im Schaltjahr der 29.02.")
  void boundariesOfTheCutoff() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2028, 12, 1, 10, 0));
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    MandateInput valid = MandateTestData.valid();
    TestVersion before = new TestVersion("2026-01-01", "150000.00");
    String onCutoff = contract(owner, valid, before, new TestVersion("2028-02-29", "100000.00"));
    String dayAfter = contract(owner, valid, before, new TestVersion("2028-03-01", "100000.00"));

    JsonNode preview = preview(debit, "2028-12-01");

    assertThat(preview.path("reductionCutoff").asString()).isEqualTo("2028-02-29");
    assertThat(amounts(file(debit, preview)))
        .isEqualTo(Map.of(number(onCutoff), "60.00", number(dayAfter), "90.00"));
  }

  /** Es zählt „gültig ab“, nicht der Abschluss; eine offene Version zählt nie. */
  @Test
  @DisplayName(
      "027: am 20.02. abgeschlossen, gültig ab 01.03. senkt nicht; offene Version zählt nie")
  void closingDayDoesNotCount() throws Exception {
    clock.setBerlinTime(LocalDateTime.of(2026, 2, 20, 10, 0));
    TrustedPerson owner = loggedIn();
    String id = createMandate(owner);
    String position = addGeneralPosition(owner, id, 0, "livestock", "100000");
    closeVersion(owner, id);
    openVersion(owner, id);
    removePosition(owner, id, position, versionOf(owner, id));
    MvcResult closed =
        postJson(
            owner,
            "/api/mandates/" + id + "/versions/open/close",
            "{\"version\":" + versionOf(owner, id) + ",\"validFrom\":\"2026-03-01\"}");
    assertThat(closed.getResponse().getStatus()).as(body(closed)).isEqualTo(200);
    openVersion(owner, id);
    addGeneralPosition(owner, id, versionOf(owner, id), "livestock", "500000");

    clock.setBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
    TrustedPerson debit = readyHolder();

    // 103,400 € at the cutoff, 3,400 € since 1 March, 503,400 € in the open version.
    assertThat(amounts(file(debit, preview(debit, "2026-11-29"))))
        .isEqualTo(Map.of(number(id), "62.40"));
  }

  /** Ein auf 0,00 € reduziertes, noch laufendes Mandat zahlt nach dem Stand am Stichtag. */
  @Test
  @DisplayName(
      "027: auf 0,00 € reduziert: Beitrag aus dem Stand am Stichtag, sonst Liste mit 0,00 €")
  void reducedToZero() throws Exception {
    TrustedPerson debit = readyHolder();
    TrustedPerson owner = loggedIn();
    MandateInput valid = MandateTestData.valid();
    TestVersion before = new TestVersion("2026-01-01", "150000.00");
    TestVersion zero = new TestVersion("2026-05-01", "0.00");
    String withDebit = contract(owner, valid, before, zero);
    String cash = contract(owner, withoutDirectDebit(), before, zero);
    String always = contract(owner, valid, new TestVersion("2026-01-01", "0.00"));

    JsonNode preview = preview(debit, "2026-11-29");

    JsonNode list = preview.path("list");
    assertThat(list).hasSize(2);
    assertThat(list.get(0).path("mandateNumber").asInt()).isEqualTo(number(cash));
    assertThat(list.get(0).path("contribution").asString()).isEqualTo("90.00");
    assertThat(list.get(0).path("reason").asString()).isEqualTo("NO_DIRECT_DEBIT");
    assertThat(list.get(1).path("mandateNumber").asInt()).isEqualTo(number(always));
    assertThat(list.get(1).path("reason").asString()).isEqualTo("ZERO_AMOUNT");
    assertThat(amounts(file(debit, preview))).isEqualTo(Map.of(number(withDebit), "90.00"));
  }

  /** Ohne Stichtag für das Jahr entsteht nichts, der Versuch wird protokolliert. */
  @Test
  @DisplayName("027: kein Stichtag für das Jahr: abgewiesen, protokolliert, keine Datei")
  void noCutoff() throws Exception {
    TrustedPerson debit = readyHolder();
    createClosedMandate(loggedIn());
    JsonNode before = preview(debit, "2026-11-29");
    setCutoffs(List.of(new Document("month", 2).append("validFrom", "2027-01-01")));

    MvcResult preview = send(debit, "/preview", choice(debit, "2026-11-29"));
    assertThat(conflict(preview)).isEqualTo("NO_REDUCTION_CUTOFF");
    renew(debit);
    assertThat(conflict(send(debit, "/file", fileChoice(before, false))))
        .isEqualTo("NO_REDUCTION_CUTOFF");

    assertThat(rejected("NO_REDUCTION_CUTOFF")).isEqualTo(2);
    assertThat(count("contribution_runs", new Document())).isZero();
    assertThat(overview(debit).path("fiscalYears").get(0).path("reductionCutoff").isNull())
        .isTrue();
  }

  /** Einträge aus der Zeit vor 027 bleiben lesbar (FR-012). */
  @Test
  @DisplayName("027: frühere Einträge ohne Bezugstag, Stichtag und Zahlen bleiben lesbar")
  void earlierRunsStayReadable() throws Exception {
    TrustedPerson debit = readyHolder();
    createClosedMandate(loggedIn());
    file(debit, preview(debit, "2026-11-29"));
    try (MongoClient client = MongoTestSupport.openAdministratorClient()) {
      client
          .getDatabase(MongoTestSupport.DATABASE)
          .getCollection("contribution_runs")
          .updateMany(
              new Document(),
              new Document(
                  "$unset",
                  new Document("referenceDate", "")
                      .append("cutoffDate", "")
                      .append("raisedCount", "")
                      .append("archivedCount", "")));
    }

    JsonNode run = overview(debit).path("fiscalYears").get(0).path("runs").get(0);

    assertThat(run.path("debitCount").asInt()).isEqualTo(1);
    for (String field :
        List.of("referenceDate", "reductionCutoff", "raisedCount", "archivedCount")) {
      assertThat(run.has(field)).as(field).isTrue();
      assertThat(run.path(field).isNull()).as(field).isTrue();
    }
  }

  /**
   * Sends a preview and returns the problem code.
   *
   * @param person the holder
   * @param day the reference day
   * @param version the format version
   * @param due the due date
   * @return the code
   * @throws Exception if the request fails
   */
  private static String code(TrustedPerson person, String day, String version, String due)
      throws Exception {
    MvcResult result =
        person
            .browser()
            .sendJson(
                post(OVERVIEW + "/preview"),
                JSON.writeValueAsString(
                    JSON.createObjectNode()
                        .put("referenceDate", day)
                        .put("formatVersion", version)
                        .put("dueDate", due)));
    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    return json(result).path("code").asString();
  }

  /**
   * The body of a choice for today with pain.008.001.08 due on 2026-12-01.
   *
   * @return the JSON
   */
  private static String today() {
    return JSON.writeValueAsString(
        JSON.createObjectNode()
            .put("referenceDate", "2026-11-29")
            .put("formatVersion", "pain.008.001.08")
            .put("dueDate", "2026-12-01"));
  }
}
