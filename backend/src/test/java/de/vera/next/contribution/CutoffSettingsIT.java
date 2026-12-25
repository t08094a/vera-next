package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.contribution.internal.ContributionStore;
import de.vera.next.contribution.internal.FiscalYear;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.VersionedTestMandates.TestVersion;
import java.time.LocalDate;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Keeping the cutoffs for reductions in the settings (027 US4; FR-006 to FR-008, FR-023). The test
 * clock stands at 2026-11-29, so 2026 is the current and 2025 the previous fiscal year.
 */
class CutoffSettingsIT extends ContributionTestSupport {

  /** Refusal while a file of the affected year exists. */
  private static final String NOT_CONFIRMED = "CUTOFF_CHANGE_NOT_CONFIRMED";

  @Autowired private ContributionStore settings;

  /**
   * A valid body without any cutoff.
   *
   * @param version the version read before
   * @return the body
   */
  private static ObjectNode withoutCutoffs(long version) {
    ObjectNode body = settingsBody(version, CREDITOR_ID);
    body.putArray("reductionCutoffs");
    // Files of 2025 need a rate that applies on 2025-01-01.
    ((ObjectNode) body.path("premiumRates").get(0)).put("validFrom", "2025-01-01");
    return body;
  }

  /**
   * Sends a change that must be stored.
   *
   * @param admin the administrator
   * @param body the body
   * @return the answer
   * @throws Exception if the request fails or is refused
   */
  private static JsonNode saved(TrustedPerson admin, ObjectNode body) throws Exception {
    MvcResult result = change(admin, body);
    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(200);
    return json(result);
  }

  /**
   * Stores settings with the shipped cutoff and creates a file.
   *
   * @param admin the administrator
   * @param referenceDate the reference day of the file
   * @throws Exception if a request fails
   */
  private void collected(TrustedPerson admin, String referenceDate) throws Exception {
    renew(admin);
    ObjectNode body = withoutCutoffs(0);
    addCutoff(body, 2, null, "2000-01-01", null);
    saved(admin, body);
    TrustedPerson debit = holder();
    confirm(debit);
    contract(loggedIn(), MandateTestData.valid(), new TestVersion("2025-01-01", "150000.00"));
    file(debit, preview(debit, referenceDate));
    assertThat(count("contribution_runs", new Document())).isEqualTo(1);
  }

  /**
   * Checks that a change is refused without confirmation, stores nothing, and is stored with it.
   *
   * @param admin the administrator
   * @param body the change, based on version 1
   * @throws Exception if a request fails
   */
  private void needsConfirmation(TrustedPerson admin, ObjectNode body) throws Exception {
    Document before = mongo.getCollection("contribution_settings").find().first();
    long events = count("security_events", new Document("type", "CONTRIBUTION_SETTINGS_CHANGED"));

    assertThat(conflict(change(admin, body))).isEqualTo(NOT_CONFIRMED);
    assertThat(conflict(change(admin, body.put("confirmCollectedYears", false))))
        .isEqualTo(NOT_CONFIRMED);

    assertThat(mongo.getCollection("contribution_settings").find().first()).isEqualTo(before);
    assertThat(count("contribution_history", new Document())).isEqualTo(1);
    assertThat(count("security_events", new Document("type", "CONTRIBUTION_SETTINGS_CHANGED")))
        .isEqualTo(events);

    assertThat(saved(admin, body.put("confirmCollectedYears", true)).path("version").asLong())
        .isEqualTo(2);
    assertThat(count("contribution_history", new Document())).isEqualTo(2);
  }

  /** Speichern: erneute Anmeldung, Verlauf mit altem und neuem Stand, Ereignis, Konflikt. */
  @Test
  @DisplayName(
      "Stichtag speichern: erneute Anmeldung, Verlauf, Ereignis, zwischenzeitliche Änderung")
  void change() throws Exception {
    TrustedPerson admin = administrator();
    JsonNode initial = json(admin.browser().send(MockMvcRequestBuilders.get(SETTINGS)));
    JsonNode shipped = initial.path("reductionCutoffs");
    assertThat(shipped).hasSize(1);
    assertThat(shipped.get(0).propertyNames())
        .containsExactlyInAnyOrder("month", "day", "validFrom", "validUntil", "note");
    assertThat(shipped.get(0).path("month").asInt()).isEqualTo(2);
    assertThat(shipped.get(0).path("day").isNull()).isTrue();
    assertThat(shipped.get(0).path("validFrom").asString()).isEqualTo("2000-01-01");
    assertThat(shipped.get(0).path("validUntil").isNull()).isTrue();
    ObjectNode body = withoutCutoffs(0);
    addCutoff(body, 3, 31, "2028-01-01", null);
    addCutoff(body, 2, null, "2000-01-01", "2027-12-31");
    ((ObjectNode) body.path("reductionCutoffs").get(0)).put("note", "Beschluss 1");

    MvcResult refused = change(admin, body);
    assertThat(refused.getResponse().getStatus()).isEqualTo(403);
    assertThat(json(refused).path("code").asString()).isEqualTo("REAUTHENTICATION_REQUIRED");
    renew(admin);
    JsonNode stored = saved(admin, body).path("reductionCutoffs");

    assertThat(stored.valueStream().map(cutoff -> cutoff.path("month").asInt()))
        .containsExactly(2, 3);
    assertThat(stored.get(1).path("day").asInt()).isEqualTo(31);
    assertThat(stored.get(1).path("note").asString()).isEqualTo("Beschluss 1");
    JsonNode history =
        json(admin.browser().send(MockMvcRequestBuilders.get("/api/admin/contribution/history")));
    JsonNode entry =
        history
            .get(0)
            .path("changes")
            .valueStream()
            .filter(change -> "REDUCTION_CUTOFFS".equals(change.path("field").asString()))
            .findFirst()
            .orElseThrow();
    assertThat(entry.path("before").asString()).isEqualTo("letzter Tag im Februar ab 01.01.2000");
    assertThat(entry.path("after").asString())
        .isEqualTo(
            "letzter Tag im Februar 01.01.2000–31.12.2027; 31.03. ab 01.01.2028 (Beschluss 1)");
    assertThat(count("security_events", new Document("type", "CONTRIBUTION_SETTINGS_CHANGED")))
        .isEqualTo(1);
    assertThat(conflict(change(admin, body))).isEqualTo("STALE_VERSION");
  }

  /** Eine Änderung nur am Vermerk wird gespeichert; fehlende Stichtage werden abgewiesen. */
  @Test
  @DisplayName("Stichtag: geänderter Vermerk wird gespeichert, ohne Stichtag wird abgewiesen")
  void noteOnlyAndMissing() throws Exception {
    TrustedPerson admin = administrator();
    configure(admin);
    ObjectNode body = settingsBody(1, CREDITOR_ID);
    ((ObjectNode) body.path("reductionCutoffs").get(0)).put("note", "Satzung 5");

    assertThat(saved(admin, body).path("version").asLong()).isEqualTo(2);
    assertThat(settings.stored().settings().reductionCutoffs().getFirst().note())
        .isEqualTo("Satzung 5");

    ObjectNode missing = settingsBody(2, CREDITOR_ID);
    missing.remove("reductionCutoffs");
    assertThat(fieldError(change(admin, missing))).isEqualTo("reductionCutoffs REQUIRED");
    assertThat(settings.stored().version()).isEqualTo(2);
  }

  /** Beginn mitten im Wirtschaftsjahr: gilt ab dem nächsten, frühere Beträge bleiben (SC-004). */
  @Test
  @DisplayName("Stichtag mit Beginn mitten im Jahr gilt erst ab dem nächsten Wirtschaftsjahr")
  void startsWithNextYear() throws Exception {
    TrustedPerson admin = administrator();
    configure(admin);
    TrustedPerson debit = holder();
    confirm(debit);
    contract(
        loggedIn(),
        MandateTestData.valid(),
        new TestVersion("2026-01-01", "150000.00"),
        new TestVersion("2026-03-15", "120000.00"));
    JsonNode before = preview(debit, "2026-11-29");
    assertThat(before.path("debitSum").asString()).isEqualTo("90.00");
    ObjectNode body = settingsBody(1, CREDITOR_ID);
    body.putArray("reductionCutoffs");
    addCutoff(body, 2, null, "2000-01-01", "2026-06-30");
    addCutoff(body, 3, 31, "2026-07-01", null);

    saved(admin, body);

    JsonNode after = preview(debit, "2026-11-29");
    assertThat(after.path("reductionCutoff").asString()).isEqualTo("2026-02-28");
    assertThat(after.path("debitSum").asString()).isEqualTo("90.00");
    assertThat(settings.stored().settings().cutoffIn(new FiscalYear(LocalDate.of(2027, 1, 1))))
        .contains(LocalDate.of(2027, 3, 31));
  }

  /** Datei für das laufende Jahr und verschobener Stichtag: nur mit Bestätigung. */
  @Test
  @DisplayName("Datei für 2026 vorhanden: Stichtag 2026 verschieben nur mit Bestätigung")
  void movedForCurrentYear() throws Exception {
    TrustedPerson admin = administrator();
    collected(admin, "2026-11-29");
    ObjectNode body = withoutCutoffs(1);
    addCutoff(body, 3, 31, "2000-01-01", null);

    needsConfirmation(admin, body);
  }

  /** Datei für das laufende Jahr und weggefallener Stichtag: nur mit Bestätigung. */
  @Test
  @DisplayName("Datei für 2026 vorhanden: Stichtag 2026 entfernen nur mit Bestätigung")
  void removedForCurrentYear() throws Exception {
    TrustedPerson admin = administrator();
    collected(admin, "2026-11-29");
    ObjectNode body = withoutCutoffs(1);
    addCutoff(body, 2, null, "2027-01-01", null);

    needsConfirmation(admin, body);
  }

  /** Anderer Beginn des Wirtschaftsjahres: Dateien stehen unter dem bisherigen ersten Tag. */
  @Test
  @DisplayName("Datei für 2026 vorhanden: Wirtschaftsjahr ab 01.07. nur mit Bestätigung")
  void otherFiscalYear() throws Exception {
    TrustedPerson admin = administrator();
    collected(admin, "2026-11-29");
    ObjectNode body = withoutCutoffs(1).put("fiscalYearStart", "07-01");
    addCutoff(body, 2, null, "2000-01-01", null);

    needsConfirmation(admin, body);
  }

  /** Datei nur für das vorige Jahr: Rückfrage nur, wenn dessen Stichtag sich ändert. */
  @Test
  @DisplayName("Datei nur für 2025: Rückfrage für 2025, nicht für 2026")
  void previousYear() throws Exception {
    TrustedPerson admin = administrator();
    collected(admin, "2025-12-31");
    ObjectNode current = withoutCutoffs(1);
    addCutoff(current, 2, null, "2000-01-01", "2025-12-31");
    addCutoff(current, 3, 31, "2026-01-01", null);
    assertThat(saved(admin, current).path("version").asLong()).isEqualTo(2);

    ObjectNode previous = withoutCutoffs(2);
    addCutoff(previous, 3, 31, "2000-01-01", null);
    assertThat(conflict(change(admin, previous))).isEqualTo(NOT_CONFIRMED);
  }

  /** Bleibt der Stichtag beider Jahre gleich, gibt es keine Rückfrage. */
  @Test
  @DisplayName("keine Rückfrage, wenn der Stichtag trotz Datei gleich bleibt")
  void sameDay() throws Exception {
    TrustedPerson admin = administrator();
    collected(admin, "2026-11-29");
    ObjectNode later = withoutCutoffs(1);
    addCutoff(later, 2, 28, "2000-01-01", "2027-12-31");
    addCutoff(later, 3, 31, "2028-01-01", null);
    assertThat(saved(admin, later).path("version").asLong()).isEqualTo(2);
  }

  /** Ohne Datei gibt es keine Rückfrage. */
  @Test
  @DisplayName("keine Rückfrage ohne erzeugte Datei")
  void noFile() throws Exception {
    TrustedPerson admin = administrator();
    configure(admin);
    ObjectNode moved = withoutCutoffs(1);
    addCutoff(moved, 3, 31, "2000-01-01", null);

    assertThat(saved(admin, moved).path("version").asLong()).isEqualTo(2);
  }

  /** Die Rolle Lastschrift allein sieht den Stichtag und kann ihn nicht ändern (FR-008). */
  @Test
  @DisplayName("Rolle Lastschrift liest den Stichtag und kann ihn nicht ändern")
  void readOnlyForDirectDebit() throws Exception {
    TrustedPerson debit = readyHolder();
    renew(debit);

    assertThat(overview(debit).path("fiscalYears").get(0).path("reductionCutoff").asString())
        .isEqualTo("2026-02-28");
    ObjectNode body = withoutCutoffs(1);
    addCutoff(body, 3, 31, "2000-01-01", null);
    assertThat(change(debit, body).getResponse().getStatus()).isEqualTo(403);
    assertThat(settings.stored().version()).isEqualTo(1);
  }
}
