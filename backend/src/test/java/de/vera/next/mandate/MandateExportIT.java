package de.vera.next.mandate;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.internal.Building;
import de.vera.next.mandate.internal.GroupKind;
import de.vera.next.mandate.internal.PositionGroup;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Reading of mandates for an export (005 tasks.md T025; FR-003 to FR-005, FR-007; research R7):
 * fields of the kind only, exclusions, scopes and their boundaries.
 */
class MandateExportIT extends MandateIntegrationTest {

  @Autowired private MandateExport export;

  /** Fields without retention duty and the owner never leave for a tax audit. */
  @Test
  @DisplayName("Finanzbehörde: nur pflichtige Felder, ohne Zuständigkeit")
  void taxAuditFieldsOnly() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    storeDirectly(id, new Document("documentsHandedOverOn", "2026-02-01"));

    ExportedMandate mandate = exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst();

    assertThat(mandate.values())
        .containsEntry("policyholder.lastName", MandateTestData.NAME)
        .containsEntry("bankAccount.iban", MandateTestData.IBAN)
        .containsEntry("directDebit", "true")
        .containsEntry("validFrom", "2026-01-01")
        .containsEntry("insuredSums.harvestValue", "0.00")
        .containsEntry("insuredSums.precautionaryCover", "2000.00")
        .containsKey("insuredSums.total")
        .containsKeys("address.street", "address.city", "bankAccount.accountHolder")
        .containsEntry("buildings." + Building.FIRST_BUILDING_ID + ".name", "Wohnhaus")
        .containsEntry(
            "groups."
                + PositionGroup.standardGroupId(
                    Building.FIRST_BUILDING_ID, GroupKind.HOUSEHOLD_MISC)
                + ".buildingId",
            Building.FIRST_BUILDING_ID)
        .doesNotContainKeys(
            "policyholder.contact.phone",
            "policyholder.contact.email",
            "memberSince",
            "publicNote",
            "internalNote",
            "documentsHandedOverOn");
    assertThat(mandate.owner()).isNull();
    assertThat(mandate.status()).isEqualTo("ACTIVE");
    assertThat(mandate.toString()).doesNotContain(MandateTestData.NAME);
  }

  /** 025 FR-017: a draft never reaches an export; the saved values are exported. */
  @Test
  @DisplayName("025: Entwürfe kommen nicht in den Export")
  void draftsNotExported() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    DraftServiceIT.idOf(
        DraftServiceIT.save(
            person,
            DraftServiceIT.editDraft(
                id, versionOf(person, id), "{\"lastName\":\"Entwurfsname\"}")));

    ExportedMandate mandate = exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst();

    assertThat(mandate.values()).containsEntry("policyholder.lastName", MandateTestData.NAME);
    assertThat(mandate.values().values()).doesNotContain("Entwurfsname");
  }

  /**
   * Archived, restricted, reduced and held mandates are exported; completely deleted, erroneous and
   * objected ones never; order by mandate number.
   */
  @Test
  @DisplayName("archiviert, eingeschränkt, reduziert, gesperrt ja; gelöscht und Fehlanlagen nie")
  void inclusionsAndExclusions() throws Exception {
    TrustedPerson person = loggedIn();
    String archived = createClosedMandate(person);
    String restricted = createClosedMandate(person);
    String reduced = createClosedMandate(person);
    String held = createClosedMandate(person);
    String erroneous = createClosedMandate(person);
    String tombstone = createClosedMandate(person);
    String terminated = createClosedMandate(person);
    Document ended = termination("2025-12-31");
    storeDirectly(archived, new Document("status", "ARCHIVED").append("termination", ended));
    storeDirectly(
        restricted,
        new Document("status", "ARCHIVED")
            .append("termination", ended)
            .append("retention", new Document("restrictedAt", now())));
    storeDirectly(
        reduced,
        new Document("status", "ARCHIVED")
            .append("termination", ended)
            .append("retention", new Document("reducedAt", now())));
    storeDirectly(erroneous, new Document("status", "DELETED").append("deletedAt", now()));
    storeDirectly(tombstone, new Document("status", "DELETED").append("erased", true));
    storeDirectly(terminated, new Document("termination", termination("2026-12-31")));
    int heldNumber = number(held);
    mongo
        .getCollection("deletion_holds")
        .insertOne(new Document("_id", "M-" + heldNumber).append("mandateNumber", heldNumber));

    List<ExportedMandate> mandates = exported(ExportScope.all(), ExportKind.TAX_AUDIT);

    assertThat(mandates)
        .extracting(ExportedMandate::mandateNumber)
        .containsExactly(
            number(archived), number(restricted), number(reduced), heldNumber, number(terminated));
    assertThat(byNumber(mandates, number(archived)).status()).isEqualTo("ARCHIVED");
    assertThat(byNumber(mandates, number(restricted)).restricted()).isTrue();
    assertThat(byNumber(mandates, number(restricted)).status()).isEqualTo("ARCHIVED");
    assertThat(byNumber(mandates, number(reduced)).reduced()).isTrue();
    ExportedMandate ending = byNumber(mandates, number(terminated));
    assertThat(ending.status()).isEqualTo("TERMINATED");
    assertThat(ending.values())
        .containsEntry("termination.kind", "ORDINARY")
        .containsEntry("termination.endsOn", "2026-12-31")
        .containsEntry("termination.receivedOn", "2026-03-01");
  }

  /** The scope of one trusted person contains her current mandates only. */
  @Test
  @DisplayName("Umfang Vertrauensperson: nur ihre Mandate; ohne Mandate leer")
  void trustedPersonScope() throws Exception {
    TrustedPerson a = loggedIn();
    TrustedPerson b = loggedIn();
    TrustedPerson none = loggedIn();
    String own = createClosedMandate(a);
    createClosedMandate(b);

    assertThat(exported(ExportScope.trustedPerson(a.id()), ExportKind.TAX_AUDIT))
        .extracting(ExportedMandate::mandateNumber)
        .containsExactly(number(own));
    assertThat(exported(ExportScope.trustedPerson(none.id()), ExportKind.TAX_AUDIT)).isEmpty();
  }

  /** A period contains the mandates valid on at least one of its days, boundaries included. */
  @Test
  @DisplayName("Umfang Zeitraum: an mindestens einem Tag gültig, Grenztage eingeschlossen")
  void periodScope() throws Exception {
    TrustedPerson person = loggedIn();
    String open = createClosedMandate(person);
    String ended = createClosedMandate(person);
    storeDirectly(ended, new Document("termination", termination("2026-03-31")));

    assertThat(numbers(period("2026-04-01", "2026-06-30"))).containsExactly(number(open));
    assertThat(numbers(period("2026-03-31", "2026-03-31")))
        .containsExactly(number(open), number(ended));
    assertThat(numbers(period("2025-06-01", "2026-01-01")))
        .containsExactly(number(open), number(ended));
    assertThat(numbers(period("2025-01-01", "2025-12-31"))).isEmpty();
  }

  /**
   * The export names the computed sums: after removing the last position of a sum it is 0.00 and
   * the total follows (spec 017 FR-007, plan T-S5).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Export nennt berechnete Summen: nach Entfernen der letzten Position 0,00")
  void computedSums() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String positionId = addGeneralPosition(person, id, 0, "deadStock", "5000");
    closeVersion(person, id);
    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().values())
        .containsEntry("insuredSums.deadStock", "5000.00")
        .containsEntry("insuredSums.total", "8400.00");

    openVersion(person, id);
    removePosition(person, id, positionId, versionOf(person, id));
    closeVersion(person, id);

    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().values())
        .containsEntry("insuredSums.deadStock", "0.00")
        .containsEntry("insuredSums.total", "3400.00");
  }

  /** Einzelstück-Angaben gehen an die Finanzbehörde, der Plan nicht (019 FR-016). */
  @Test
  @DisplayName("Finanzbehörde: Einzelstück-Angaben ja, Abschreibungsplan und Werte heute nein")
  void singleItems() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    String json =
        "{\"version\":0,\"position\":{\"kind\":\"GENERAL\",\"insuredSum\":"
            + "\"deadStockSingleItems\",\"title\":\"Mähdrescher\",\"amount\":\"140000\","
            + "\"quantity\":\"1\",\"singleItem\":{\"mostlyUsedOutside\":true,"
            + "\"contractingCommunity\":false,\"firstDepreciationOn\":\"2022-01-01\"}}}";
    assertThat(
            postJson(person, "/api/mandates/" + id + "/positions", json).getResponse().getStatus())
        .isEqualTo(200);
    closeVersion(person, id);

    ExportedMandate mandate = exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst();

    assertThat(mandate.values().keySet())
        .anyMatch(key -> key.endsWith(".singleItem.firstDepreciationOn"))
        .anyMatch(key -> key.endsWith(".singleItem.mostlyUsedOutside"))
        .noneMatch(key -> key.contains("depreciation."));
    assertThat(mandate.values()).containsEntry("insuredSums.deadStockSingleItems", "140000.00");
  }

  /**
   * The history holds the changes of mandatory fields only, with action, field and values; a period
   * ends with its last day (FR-006, FR-007).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Verlauf nur pflichtiger Felder, Zeitraum bis Ende von bis")
  void history() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    clock.advance(java.time.Duration.ofDays(1));
    person = logInAgain(person);
    updateMandate(person, id, 0, changed("+49 89 999999", "1100.00"));
    clock.advance(java.time.Duration.ofDays(1));
    person = logInAgain(person);
    updateMandate(person, id, 1, changed("+49 89 999999", "1200.00"));
    closeVersion(person, id);

    List<ExportedChange> history =
        exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().history();

    assertThat(history)
        .extracting(ExportedChange::field)
        .doesNotContain("policyholder.contact.phone");
    assertThat(history).allMatch(change -> !change.field().startsWith("policyholder.contact"));
    List<ExportedChange> precaution =
        history.stream().filter(c -> c.field().equals("insuredSums.precautionaryCover")).toList();
    assertThat(precaution)
        .extracting(ExportedChange::action)
        .containsExactly("CREATED", "UPDATED", "UPDATED");
    assertThat(precaution.get(1).oldValue()).isEqualTo("2000.00");
    assertThat(precaution.get(1).newValue()).isEqualTo("1100.00");
    assertThat(precaution.get(2).newValue()).isEqualTo("1200.00");
    assertThat(history)
        .isSortedAccordingTo(java.util.Comparator.comparing(ExportedChange::occurredAt));

    List<ExportedChange> untilCreation =
        exported(period("2026-01-01", "2026-11-29"), ExportKind.TAX_AUDIT).getFirst().history();
    assertThat(untilCreation).extracting(ExportedChange::action).containsOnly("CREATED");
    List<ExportedChange> full = exported(ExportScope.all(), ExportKind.FULL).getFirst().history();
    assertThat(full).extracting(ExportedChange::field).contains("policyholder.contact.phone");
  }

  /** 030 FR-032: the receipt of a revocation has retention duty and is part of the history. */
  @Test
  @DisplayName("030: Verlauf für die Finanzbehörde nennt den Termin der Rücknahme")
  void revocationInHistory() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    closeVersion(person, id);
    postJson(
        person,
        "/api/mandates/" + id + "/termination",
        "{\"version\":1,\"confirmed\":true,\"archivesImmediately\":false,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-10\"}");
    postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation",
        "{\"version\":2,\"receivedOn\":\"2026-04-02\"}");

    List<ExportedChange> history =
        exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().history();

    assertThat(history)
        .filteredOn(change -> change.field().equals("termination.revokedOn"))
        .singleElement()
        .satisfies(change -> {
          assertThat(change.action()).isEqualTo("TERMINATION_REVOKED");
          assertThat(change.newValue()).isEqualTo("2026-04-02");
        });
  }

  /** 039 FR-013: a correction is part of the full export, with its reason, never of the other. */
  @Test
  @DisplayName("039: Berichtigung der Aushändigung im Vollexport, nicht für die Finanzbehörde")
  void correctionInFullHistoryOnly() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createHandedOver(person, "2026-11-20");
    org.springframework.test.web.servlet.MvcResult corrected =
        postJson(
            person,
            "/api/mandates/" + id + "/handover/correction",
            "{\"version\":1,\"confirmed\":true,\"documentsHandedOverOn\":\"2026-11-21\","
                + "\"reason\":\"Tippfehler\"}");
    assertThat(corrected.getResponse().getStatus()).isEqualTo(200);

    List<ExportedChange> full =
        exported(ExportScope.all(), ExportKind.FULL).getFirst().history().stream()
            .filter(change -> change.action().equals("HANDOVER_CORRECTED"))
            .toList();

    assertThat(full)
        .extracting(ExportedChange::field, ExportedChange::oldValue, ExportedChange::newValue)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "documentsHandedOverOn", "2026-11-20", "2026-11-21"),
            org.assertj.core.groups.Tuple.tuple("documentsHandoverReason", null, "Tippfehler"));
    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().history())
        .extracting(ExportedChange::action)
        .doesNotContain("HANDOVER_CORRECTED");
  }

  /** 040 FR-015: a review is part of the full export, with its note, never of the other. */
  @Test
  @DisplayName("040: Überprüfung der Summen im Vollexport, nicht für die Finanzbehörde")
  void reviewInFullHistoryOnly() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    closedAt(id, "2020-01-01T09:00:00Z");
    org.springframework.test.web.servlet.MvcResult reviewed =
        postJson(
            person,
            "/api/mandates/" + id + "/review",
            "{\"version\":1,\"confirmed\":true,\"note\":\"besprochen\"}");
    assertThat(reviewed.getResponse().getStatus()).isEqualTo(200);

    ExportedMandate full = exported(ExportScope.all(), ExportKind.FULL).getFirst();
    ExportedMandate audit = exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst();

    assertThat(full.values()).containsEntry("sumsReviewedOn", "2026-11-29");
    assertThat(full.history())
        .filteredOn(change -> change.action().equals("SUMS_REVIEWED"))
        .extracting(ExportedChange::field, ExportedChange::oldValue, ExportedChange::newValue)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("sumsReviewedOn", null, "2026-11-29"),
            org.assertj.core.groups.Tuple.tuple("sumsReviewNote", null, "besprochen"));
    assertThat(audit.values()).doesNotContainKey("sumsReviewedOn");
    assertThat(audit.history()).extracting(ExportedChange::action).doesNotContain("SUMS_REVIEWED");
  }

  /**
   * The valid input with another phone and precautionary cover; the sums 1 to 4 have no positions
   * and so stay 0.00 (017 FR-002).
   *
   * @param phone the phone number
   * @param precaution the precautionary cover
   * @return the input
   */
  private static de.vera.next.mandate.internal.web.MandateInput changed(
      String phone, String precaution) {
    var v = MandateTestData.valid();
    var policyholder = java.util.Objects.requireNonNull(v.policyholder());
    var contact = java.util.Objects.requireNonNull(policyholder.contact());
    return new de.vera.next.mandate.internal.web.MandateInput(
        new de.vera.next.mandate.internal.web.MandateInput.PolicyholderInput(
            null,
            null,
            policyholder.lastName(),
            new de.vera.next.mandate.internal.web.MandateInput.ContactInput(
                phone, contact.mobile(), contact.email())),
        v.address(),
        v.directDebit(),
        v.bankAccount(),
        v.validFrom(),
        v.memberSince(),
        v.publicNote(),
        v.internalNote(),
        v.vatDeductible(),
        MandateTestData.sums("0", "0", "0", "0", "0", "0", precaution, "1300.80", "99.20"));
  }

  /**
   * A full export has every stored field and the owner, only with scope {@code ALL} (FR-021,
   * FR-022).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vollexport: alle vorhandenen Angaben und Zuständigkeit, nur Umfang ALL")
  void full() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    storeDirectly(id, new Document("documentsHandedOverOn", "2026-02-01"));

    ExportedMandate mandate = exported(ExportScope.all(), ExportKind.FULL).getFirst();

    assertThat(mandate.owner()).isEqualTo(person.id());
    assertThat(mandate.values())
        .containsEntry("policyholder.contact.email", "erika@example.org")
        .containsEntry("internalNote", "interne Bemerkung\nzweite Zeile")
        .containsEntry("documentsHandedOverOn", "2026-02-01")
        .doesNotContainKey("vatDeductible");
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> exported(ExportScope.trustedPerson(person.id()), ExportKind.FULL))
        .isInstanceOf(IllegalArgumentException.class);
  }

  /**
   * A closed version 1 that applies later is no draft: left out of the tax export on the day, in
   * the full export with its certificate and without the draft mark (code review 2026-12-22).
   */
  @Test
  @DisplayName("V1 abgeschlossen, gilt erst später: Finanzbehörde ohne, Vollexport kein Entwurf")
  void closedFirstVersionInTheFuture() throws Exception {
    TrustedPerson person = loggedIn();
    var v = MandateTestData.valid();
    createClosedMandate(
        person,
        new de.vera.next.mandate.internal.web.MandateInput(
            v.policyholder(),
            v.address(),
            v.directDebit(),
            v.bankAccount(),
            "2027-01-01",
            v.memberSince(),
            v.publicNote(),
            v.internalNote(),
            v.vatDeductible(),
            v.insuredSums()));
    String draft = createMandate(person);

    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT)).isEmpty();
    List<ExportedMandate> full = exported(ExportScope.all(), ExportKind.FULL);
    assertThat(full).extracting(ExportedMandate::draft).containsExactly(false, true);
    assertThat(full.getFirst().versions())
        .singleElement()
        .extracting(v1 -> v1.number())
        .isEqualTo(1);
    assertThat(byNumber(full, number(draft)).versions()).isEmpty();
  }

  /** An export of a period leaves out versions closed after it (code review 2026-12-22). */
  @Test
  @DisplayName("Zeitraum: nur Versionen, die bis zu seinem Ende abgeschlossen wurden")
  void versionsUntilEndOfPeriod() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createMandate(person);
    addGeneralPosition(person, id, 0, "deadStock", "100");
    closeVersion(person, id);
    clock.advance(java.time.Duration.ofDays(40));
    person = logInAgain(person);
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "200");
    closeVersion(person, id);

    assertThat(
            exported(period("2026-01-01", "2026-12-31"), ExportKind.TAX_AUDIT)
                .getFirst()
                .versions())
        .extracting(version -> version.number())
        .containsExactly(1);
    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT).getFirst().versions())
        .extracting(version -> version.number())
        .containsExactly(1, 2);
  }

  /** Without mandates the export is empty. */
  @Test
  @DisplayName("leerer Umfang: keine Mandate")
  void emptyScope() {
    assertThat(exported(ExportScope.all(), ExportKind.TAX_AUDIT)).isEmpty();
  }

  /**
   * Collects the exported mandates.
   *
   * @param scope the scope
   * @param kind the kind
   * @return the mandates in the order handed out
   */
  private List<ExportedMandate> exported(ExportScope scope, ExportKind kind) {
    List<ExportedMandate> mandates = new ArrayList<>();
    export.forEach(scope, kind, mandates::add);
    return mandates;
  }

  /**
   * The numbers of a period export.
   *
   * @param scope the scope
   * @return the mandate numbers
   */
  private List<Integer> numbers(ExportScope scope) {
    return exported(scope, ExportKind.TAX_AUDIT).stream()
        .map(ExportedMandate::mandateNumber)
        .toList();
  }

  /**
   * A period scope.
   *
   * @param from first day
   * @param to last day
   * @return the scope
   */
  private static ExportScope period(String from, String to) {
    return ExportScope.period(LocalDate.parse(from), LocalDate.parse(to));
  }

  /**
   * An ordinary termination received on 1 March 2026.
   *
   * @param endsOn the end of the contract
   * @return the stored termination
   */
  private static Document termination(String endsOn) {
    return new Document("kind", "ORDINARY")
        .append("endsOn", endsOn)
        .append("receivedOn", "2026-03-01");
  }

  /**
   * The current time of the test clock as stored date.
   *
   * @return the date
   */
  private Date now() {
    return Date.from(clock.instant());
  }

  /**
   * The mandate number of a stored mandate.
   *
   * @param id the public ID
   * @return the number
   */
  private int number(String id) {
    Document mandate = mongo.getCollection("mandates").find(new Document("_id", id)).first();
    assertThat(mandate).isNotNull();
    return mandate.getInteger("mandateNumber");
  }

  /**
   * Finds an exported mandate by number.
   *
   * @param mandates the mandates
   * @param number the number
   * @return the mandate
   */
  private static ExportedMandate byNumber(List<ExportedMandate> mandates, int number) {
    return mandates.stream().filter(m -> m.mandateNumber() == number).findFirst().orElseThrow();
  }
}
