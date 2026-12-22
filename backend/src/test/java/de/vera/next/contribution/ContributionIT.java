package de.vera.next.contribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import de.vera.next.identity.AccountRole;
import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.mandate.internal.web.MandateInput;
import de.vera.next.support.IdentityTestSupport;
import java.io.ByteArrayInputStream;
import java.util.Date;
import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Settings, notice, preview and file of the contribution collection (009 US1 to US5; FR-001 to
 * FR-022; plan T-C1 to T-C8). The test clock stands at 2026-11-29 (Sunday), so the earliest due
 * date is 2026-12-01 and only pain.008.001.08 is valid with the shipped settings.
 */
class ContributionIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final String SETTINGS = "/api/admin/contribution/settings";

  private static final String OVERVIEW = "/api/contribution";

  private static final String CREDITOR_ID = "DE98ZZZ09999999999";

  private static final String CLUB_IBAN = "DE02120300000000202051";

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
                .sendJson(post(OVERVIEW + "/preview"), choice(false))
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

  /** Vier Augen: geänderte Gläubigerdaten sperren die Datei, bis eine andere Person bestätigt. */
  @Test
  @DisplayName("Vier Augen: geänderte Gläubigerdaten sperren, bis eine andere Person bestätigt")
  void creditorNotice() throws Exception {
    TrustedPerson admin = administrator();
    provisioning.grantRole(admin.username(), AccountRole.DIRECT_DEBIT);
    TrustedPerson debit = holder();
    configure(admin);

    MvcResult own = admin.browser().sendJson(post(OVERVIEW + "/preview"), choice(false));
    assertThat(own.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(own).path("code").asString()).isEqualTo("CREDITOR_NOT_CHECKED");

    JsonNode overview = json(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)));
    JsonNode notice = overview.path("creditorNotice");
    assertThat(notice.path("after").path("iban").asString()).endsWith("20 51").startsWith("••••");
    assertThat(overview.toString()).doesNotContain(CLUB_IBAN);
    MvcResult blocked = debit.browser().sendJson(post(OVERVIEW + "/preview"), choice(false));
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
                .sendJson(post(OVERVIEW + "/preview"), choice(false))
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    assertThat(
            admin
                .browser()
                .sendJson(post(OVERVIEW + "/preview"), choice(false))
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

    MvcResult previewed = debit.browser().sendJson(post(OVERVIEW + "/preview"), choice(false));
    assertThat(previewed.getResponse().getStatus()).isEqualTo(200);
    JsonNode preview = json(previewed);
    assertThat(preview.path("debitCount").asInt()).isEqualTo(2);
    assertThat(preview.path("debitSum").asString()).isEqualTo("4.80");
    assertThat(preview.path("listCount").asInt()).isEqualTo(1);
    JsonNode entry = preview.path("list").get(0);
    assertThat(entry.path("reason").asString()).isEqualTo("NO_DIRECT_DEBIT");
    assertThat(entry.path("contribution").asString()).isEqualTo("2.40");
    assertThat(entry.path("policyholder").asString()).isEqualTo(MandateTestData.NAME);
    assertThat(preview.toString()).doesNotContain(MandateTestData.IBAN);
    assertThat(events("CONTRIBUTION_PREVIEWED")).isEqualTo(1);

    MvcResult withoutLogin = debit.browser().sendJson(post(OVERVIEW + "/file"), choice(false));
    assertThat(withoutLogin.getResponse().getStatus()).isEqualTo(403);

    renew(debit);
    MvcResult file = debit.browser().sendJson(post(OVERVIEW + "/file"), choice(false));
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
    assertThat(event.toJson()).doesNotContain(MandateTestData.IBAN).doesNotContain("Mustermann");
    assertThat(count("contribution_runs", new Document())).isEqualTo(1);

    MvcResult repeat = debit.browser().sendJson(post(OVERVIEW + "/file"), choice(false));
    assertThat(repeat.getResponse().getStatus()).isEqualTo(409);
    assertThat(json(repeat).path("code").asString()).isEqualTo("REPEAT_NOT_CONFIRMED");
    JsonNode runs =
        json(debit.browser().send(MockMvcRequestBuilders.get(OVERVIEW)))
            .path("fiscalYears")
            .get(0)
            .path("runs");
    assertThat(runs).hasSize(1);
    assertThat(runs.get(0).path("createdBy").asString()).isEqualTo(debit.username());

    MvcResult confirmed = debit.browser().sendJson(post(OVERVIEW + "/file"), choice(true));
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

    assertThat(code(debit, "2024-01-01", "pain.008.001.08", "2026-12-01"))
        .isEqualTo("FISCAL_YEAR_NOT_ALLOWED");
    assertThat(code(debit, "2026-01-01", "pain.008.001.02", "2026-12-01"))
        .isEqualTo("FORMAT_VERSION_NOT_ALLOWED");
    assertThat(code(debit, "2026-01-01", "pain.008.001.08", "2026-11-30"))
        .isEqualTo("DUE_DATE_NOT_ALLOWED");
    assertThat(code(debit, "2026-01-01", "pain.008.001.08", "2026-12-25"))
        .isEqualTo("DUE_DATE_NOT_ALLOWED");
    assertThat(code(debit, "2025-01-01", "pain.008.001.08", "2026-12-01"))
        .isEqualTo("NO_PREMIUM_RATE");
    assertThat(events("CONTRIBUTION_REJECTED")).isGreaterThanOrEqualTo(5);
  }

  /**
   * Sends a preview and returns the problem code.
   *
   * @param person the holder
   * @param year first day of the fiscal year
   * @param version the format version
   * @param due the due date
   * @return the code
   * @throws Exception if the request fails
   */
  private static String code(TrustedPerson person, String year, String version, String due)
      throws Exception {
    MvcResult result =
        person
            .browser()
            .sendJson(
                post(OVERVIEW + "/preview"),
                JSON.writeValueAsString(
                    JSON.createObjectNode()
                        .put("fiscalYear", year)
                        .put("formatVersion", version)
                        .put("dueDate", due)));
    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    return json(result).path("code").asString();
  }

  /**
   * A logged in administrator.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  private TrustedPerson administrator() throws Exception {
    TrustedPerson person = loggedIn();
    provisioning.grantRole(person.username(), AccountRole.ADMINISTRATOR);
    return person;
  }

  /**
   * A logged in holder of the role „Lastschrift“.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  private TrustedPerson holder() throws Exception {
    TrustedPerson person = loggedIn();
    provisioning.grantRole(person.username(), AccountRole.DIRECT_DEBIT);
    return person;
  }

  /**
   * Stores valid settings as administrator.
   *
   * @param admin the administrator
   * @throws Exception if a request fails
   */
  private void configure(TrustedPerson admin) throws Exception {
    renew(admin);
    assertThat(change(admin, settingsBody(0, CREDITOR_ID)).getResponse().getStatus())
        .isEqualTo(200);
  }

  /**
   * Confirms the creditor notice as holder.
   *
   * @param person the holder
   * @throws Exception if a request fails
   */
  private static void confirm(TrustedPerson person) throws Exception {
    long version =
        json(person.browser().send(MockMvcRequestBuilders.get(OVERVIEW)))
            .path("creditorNotice")
            .path("creditorVersion")
            .asLong();
    assertThat(
            person
                .browser()
                .sendJson(
                    post(OVERVIEW + "/creditor-review"), "{\"creditorVersion\":" + version + "}")
                .getResponse()
                .getStatus())
        .isEqualTo(204);
  }

  /**
   * Renews the login with both factors.
   *
   * @param person the person
   * @throws Exception if a request fails
   */
  private static void renew(TrustedPerson person) throws Exception {
    person.browser().reauthenticate(IdentityTestSupport.OWN_PASSWORD, person.passkey());
  }

  /**
   * Changes the settings.
   *
   * @param admin the administrator
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private static MvcResult change(TrustedPerson admin, ObjectNode body) throws Exception {
    return admin.browser().sendJson(put(SETTINGS), JSON.writeValueAsString(body));
  }

  /**
   * A valid body of the settings: creditor, fiscal year from 1 January, 0.6 ‰ from 2026, shipped
   * validity of the versions.
   *
   * @param version the version read before
   * @param creditorId the creditor identifier
   * @return the body
   */
  private static ObjectNode settingsBody(long version, String creditorId) {
    ObjectNode body = JSON.createObjectNode().put("version", version);
    body.putObject("creditor")
        .put("id", creditorId)
        .put("name", "Brandversicherung Musterdorf")
        .put("iban", CLUB_IBAN);
    body.put("fiscalYearStart", "01-01");
    body.put("remittance", "Beitrag {Wirtschaftsjahr} Mandat {Mandatsnummer}");
    body.putArray("premiumRates")
        .addObject()
        .put("perMille", "0.6")
        .put("validFrom", "2026-01-01")
        .put("note", "Beschluss der Vorstandschaft");
    var formats = body.putArray("formatVersions");
    formats
        .addObject()
        .put("code", "pain.008.001.02")
        .put("validFrom", "2014-02-01")
        .put("validUntil", "2026-11-14");
    formats.addObject().put("code", "pain.008.001.08").put("validFrom", "2023-11-17");
    return body;
  }

  /**
   * The body of a choice for 2026 with pain.008.001.08 due on 2026-12-01.
   *
   * @param confirmRepeat whether the warning is confirmed
   * @return the JSON
   */
  private static String choice(boolean confirmRepeat) {
    return JSON.writeValueAsString(
        JSON.createObjectNode()
            .put("fiscalYear", "2026-01-01")
            .put("formatVersion", "pain.008.001.08")
            .put("dueDate", "2026-12-01")
            .put("confirmRepeat", confirmRepeat));
  }

  /**
   * An ordinary termination.
   *
   * @param endsOn the last day of the mandate
   * @return the stored termination
   */
  private static Document termination(String endsOn) {
    return new Document("kind", "ORDINARY")
        .append("endsOn", endsOn)
        .append("receivedOn", "2026-03-01");
  }

  /**
   * The valid mandate without direct debit.
   *
   * @return the input
   */
  private static MandateInput withoutDirectDebit() {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        false,
        null,
        v.validFrom(),
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * The valid mandate starting on 2027-01-01.
   *
   * @return the input
   */
  private static MandateInput startingIn2027() {
    MandateInput v = MandateTestData.valid();
    return new MandateInput(
        v.policyholder(),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        "2027-01-01",
        v.memberSince(),
        v.documentsHandedOverOn(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        v.insuredSums());
  }

  /**
   * Counts the security events of a type.
   *
   * @param type the type
   * @return the number
   */
  private long events(String type) {
    return count("security_events", new Document("type", type));
  }

  /**
   * Reads an answer as JSON.
   *
   * @param result the result
   * @return the tree
   * @throws Exception if the body is no JSON
   */
  private static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(body(result));
  }
}
