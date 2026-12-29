package de.vera.next.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.util.AopTestUtils.getUltimateTargetObject;

import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.mandate.MandateTestData;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.bson.Document;
import org.bson.types.Binary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;

/** Check of the QR code by the office (047 US2; FR-006, FR-009, FR-010, FR-016 to FR-018). */
class CertificateCheckIT extends CheckTestSupport {

  /** Codes that do not match before the check stops. */
  private static final int FREE_ATTEMPTS = 20;

  @MockitoSpyBean @Autowired private SecurityEventLog securityEvents;

  /** A genuine code shows what is printed, and the check is recorded without any of it. */
  @Test
  @DisplayName("Echter Prüfcode: Eckdaten der Version für beide Rollen, Protokoll ohne Inhalte")
  void genuineCode() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    TrustedPerson clerk = clerk();

    MvcResult result = check(clerk, code);

    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    JsonNode data = json(result).path("certificate");
    JsonNode version = json(person, "/api/mandates/" + id + "/versions/1");
    assertThat(data.path("mandateNumber").asInt()).isEqualTo(number(id));
    assertThat(data.path("versionNumber").asInt()).isEqualTo(1);
    assertThat(data.path("policyholderName").asString()).contains(MandateTestData.NAME);
    assertThat(data.path("totalSum").asString()).isEqualTo(storedTotal(id));
    assertThat(data.path("positionCount").asInt())
        .isEqualTo(version.path("content").path("positions").size());
    assertThat(data.path("validFrom").asString())
        .isEqualTo(storedVersion(id).getString("validFrom"));
    assertThat(data.path("closedAt").asString()).isNotBlank();
    assertThat(data.path("currentVersion").asInt()).isEqualTo(1);
    assertThat(data.path("liftedAt").isNull()).isTrue();
    assertThat(data.path("contractEndsOn").isNull()).isTrue();
    assertThat(body(result)).doesNotContain(id);

    Document event = lastCheck();
    assertThat(event.get("userId")).isEqualTo(clerk.id().value());
    assertThat(event.getList("subjectIds", String.class)).containsExactly(id);
    assertThat(event.get("details", Document.class))
        .isEqualTo(new Document("kind", "QR_CODE").append("result", "GENUINE"));
    genuine(manager(), code.toLowerCase(Locale.ROOT));
  }

  /** Whatever is wrong, the answer is the same and names no reason. */
  @Test
  @DisplayName("Nicht echt: gleiche Antwort für fremde Nummer, Version und Signatur")
  void notGenuine() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String other = createClosedMandate(person);
    String signature = signature(printedCode(person, id, 1));
    TrustedPerson manager = manager();

    for (String forged :
        List.of(
            number(id) + ".1." + changed(signature),
            number(id) + ".2." + signature,
            number(other) + ".1." + signature,
            "999999999.1." + signature)) {
      assertNotGenuine(check(manager, forged));
      Document event = lastCheck();
      assertThat(event.get("subjectIds")).isNull();
      assertThat(event.get("details", Document.class))
          .isEqualTo(new Document("kind", "QR_CODE").append("result", "NOT_GENUINE"));
    }
  }

  /** Whoever changes the database without the key does not make a forged certificate pass. */
  @Test
  @DisplayName("Gesamtsumme in der Datenbank geändert: Code passt nicht mehr")
  void changedInDatabase() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    closedAt(id, "2026-01-02T03:04:05Z");

    assertNotGenuine(check(manager(), code));
  }

  /** Name and total stay those of the checked version when a newer one is closed. */
  @Test
  @DisplayName("Ältere Version: echt, mit Hinweis auf die neuere")
  void olderVersion() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String first = printedCode(person, id, 1);
    String total = storedTotal(id);
    openVersion(person, id);
    addGeneralPosition(person, id, versionOf(person, id), "deadStock", "600.00");
    closeVersion(person, id);
    TrustedPerson manager = manager();

    JsonNode old = genuine(manager, first);
    assertThat(old.path("versionNumber").asInt()).isEqualTo(1);
    assertThat(old.path("currentVersion").asInt()).isEqualTo(2);
    assertThat(old.path("totalSum").asString()).isEqualTo(total);
    JsonNode current = genuine(manager, printedCode(person, id, 2));
    assertThat(current.path("currentVersion").asInt()).isEqualTo(2);
    assertThat(current.path("positionCount").asInt())
        .isEqualTo(old.path("positionCount").asInt() + 1);
  }

  /** A termination and a lifted version are shown with a genuine code. */
  @Test
  @DisplayName("Kündigung und aufgehobene Version: echt, mit Vertragsende und Aufhebung")
  void terminatedAndLifted() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    terminate(person, id, "2026-11-20");
    postJson(
        person,
        "/api/mandates/" + id + "/zero-version",
        "{\"version\":%d,\"confirmed\":true,\"validFrom\":\"%s\"}"
            .formatted(versionOf(person, id), berlinToday()));
    String zeroed = printedCode(person, id, 2);
    TrustedPerson manager = manager();

    assertThat(genuine(manager, zeroed).path("contractEndsOn").isNull()).isFalse();
    assertThat(genuine(manager, zeroed).path("totalSum").asString()).isEqualTo("0.00");
    postJson(
        person,
        "/api/mandates/" + id + "/termination/revocation",
        "{\"version\":%d,\"receivedOn\":\"%s\"}".formatted(versionOf(person, id), berlinToday()));

    JsonNode lifted = genuine(manager, zeroed);
    assertThat(lifted.path("liftedAt").isNull()).isFalse();
    assertThat(lifted.path("currentVersion").asInt()).isEqualTo(1);
    assertThat(lifted.path("contractEndsOn").isNull()).isTrue();
  }

  /**
   * Mandates that may not be shown any more answer like unknown ones.
   *
   * @param state the state of the mandate
   * @throws Exception if a request fails
   */
  @ParameterizedTest(name = "{0}")
  @DisplayName("Eingeschränktes oder gelöschtes Mandat: Antwort wie bei einem unbekannten")
  @ValueSource(strings = {"RESTRICTED", "DELETED"})
  void unavailable(String state) throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    if ("RESTRICTED".equals(state)) {
      restrict(id);
    } else {
      storeDirectly(id, new Document("status", state));
    }

    assertNotGenuine(check(manager(), code));
  }

  /** A version that cannot be decrypted is neither genuine nor forged. */
  @Test
  @DisplayName("Unlesbare Version: Prüfung nicht möglich, kein Ergebnis")
  void unreadable() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    asAdministrator(
        "mandate_versions",
        versions ->
            versions.updateOne(
                new Document("mandateId", id),
                new Document("$set", new Document("content", new Binary(new byte[64])))));

    assertRefused(check(manager(), code), 409, "CHECK_NOT_POSSIBLE");
  }

  /**
   * Only a well-formed code is looked up.
   *
   * @param code the malformed code
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @DisplayName("Falsch geformter Code: Feldfehler")
  @ValueSource(strings = {"", "10001", "10001.1.00", "10001.1.0011223344556677889900112233445G"})
  void malformed(String code) throws Exception {
    MvcResult result = check(manager(), code);

    assertThat(result.getResponse().getStatus()).as(body(result)).isEqualTo(422);
    assertThat(body(result)).contains("\"field\":\"code\"").contains("INVALID_FORMAT");
    assertThat(postJson(manager(), CHECKS, "{}").getResponse().getStatus()).isEqualTo(422);
    assertThat(events("OFFICE_CERTIFICATE_CHECKED")).isZero();
  }

  /** No other role checks, and it learns nothing. */
  @Test
  @DisplayName("Vertrauensperson und Administrator: 403 ohne Eckdaten")
  void otherRoles() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);

    for (TrustedPerson caller : List.of(person, withRoles("ADMINISTRATOR"))) {
      MvcResult result = check(caller, code);
      assertThat(result.getResponse().getStatus()).isEqualTo(403);
      assertThat(body(result)).doesNotContain(MandateTestData.NAME);
      assertThat(checkLegacy(caller, 417000, 37, LEGACY_CODE).getResponse().getStatus())
          .isEqualTo(403);
    }
    assertThat(events("OFFICE_CERTIFICATE_CHECKED")).isZero();
  }

  /** After 20 codes that do not match, even a genuine one is refused until the window ends. */
  @Test
  @DisplayName("Bremse: nach 20 Fehlversuchen 429, auch für alte und echte Codes, je Konto")
  void brake() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    String forged = number(id) + ".1." + changed(signature(code));
    TrustedPerson manager = manager();
    for (int attempt = 1; attempt <= FREE_ATTEMPTS; attempt++) {
      assertNotGenuine(check(manager, forged));
    }

    assertRefused(check(manager, forged), 429, "USAGE_LIMIT_EXCEEDED");
    MvcResult refused = check(manager, code);
    assertRefused(refused, 429, "USAGE_LIMIT_EXCEEDED");
    assertThat(body(refused)).doesNotContain(MandateTestData.NAME);
    assertRefused(checkLegacy(manager, 417000, 37, LEGACY_CODE), 429, "USAGE_LIMIT_EXCEEDED");
    genuine(clerk(), code);

    clock.advance(Duration.ofMinutes(10));
    genuine(manager, code);
  }

  /** Genuine codes do not count as failed attempts. */
  @Test
  @DisplayName("Echte Codes verbrauchen keinen Fehlversuch")
  void genuineCodesAreNotCounted() throws Exception {
    TrustedPerson person = loggedIn();
    String code = printedCode(person, createClosedMandate(person), 1);
    TrustedPerson manager = manager();

    for (int attempt = 0; attempt <= FREE_ATTEMPTS; attempt++) {
      assertThat(genuine(manager, code).path("versionNumber").asInt()).isEqualTo(1);
    }
  }

  /** Without a record there is no result. */
  @Test
  @DisplayName("Protokoll nicht möglich: 503 ohne Ergebnis")
  void notRecorded() throws Exception {
    TrustedPerson person = loggedIn();
    String code = printedCode(person, createClosedMandate(person), 1);
    TrustedPerson manager = manager();
    SecurityEventLog target = getUltimateTargetObject(securityEvents);
    doThrow(
            new SecurityEventNotRecordedException(
                SecurityEventType.OFFICE_CERTIFICATE_CHECKED, new IllegalStateException()))
        .when(target)
        .record(
            argThat(event ->
                event != null && event.type() == SecurityEventType.OFFICE_CERTIFICATE_CHECKED));

    MvcResult genuine = check(manager, code);
    MvcResult legacy = checkLegacy(manager, 417000, 37, LEGACY_CODE);
    reset(target);

    for (MvcResult result : List.of(genuine, legacy)) {
      assertThat(result.getResponse().getStatus()).isEqualTo(503);
      assertThat(body(result)).doesNotContain("GENUINE").doesNotContain(MandateTestData.NAME);
    }
  }

  /** The retention run removes notes and photos only, so the code stays checkable (004). */
  @Test
  @DisplayName("Archiviertes Mandat: weiter prüfbar")
  void archived() throws Exception {
    TrustedPerson person = loggedIn();
    String id = createClosedMandate(person);
    String code = printedCode(person, id, 1);
    storeDirectly(
        id, new Document("status", "ARCHIVED").append("archivedAt", Date.from(clock.instant())));

    assertThat(genuine(manager(), code).path("policyholderName").asString())
        .isEqualTo(MandateTestData.NAME);
  }

  /**
   * The total of version 1 as stored.
   *
   * @param id the mandate
   * @return the total with two decimals
   */
  private String storedTotal(String id) {
    return new BigDecimal(String.valueOf(storedVersion(id).get("totalSumNew")))
        .setScale(2, RoundingMode.UNNECESSARY)
        .toPlainString();
  }

  /**
   * Version 1 as stored.
   *
   * @param id the mandate
   * @return the document
   */
  private Document storedVersion(String id) {
    Document version =
        mongo
            .getCollection("mandate_versions")
            .find(new Document("mandateId", id).append("number", 1))
            .first();
    assertThat(version).isNotNull();
    return version;
  }

  /**
   * The signature of a code.
   *
   * @param code the code
   * @return its last part
   */
  private static String signature(String code) {
    return code.substring(code.lastIndexOf('.') + 1);
  }

  /**
   * Another signature that differs in one bit.
   *
   * @param signature the signature
   * @return the changed one
   */
  private static String changed(String signature) {
    int last = Character.digit(signature.charAt(signature.length() - 1), 16) ^ 1;
    return signature.substring(0, signature.length() - 1)
        + Character.toUpperCase(Character.forDigit(last, 16));
  }
}
