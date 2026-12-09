package de.vera.next.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.Date;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Requests of exports (005 tasks.md T028; FR-001, FR-007, FR-015; data-model.md:
 * Validierungsregeln, exports.status).
 */
class ExportRequestIT extends ExportWebTest {

  /**
   * Without a renewed login nothing is created and the refusal is recorded.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("ohne erneute Anmeldung 403 und EXPORT_REJECTED")
  void needsRenewedLogin() throws Exception {
    TrustedPerson person = exporter();

    MvcResult result = request(person, TAX_AUDIT_ALL);

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(result)).isEqualTo("REAUTHENTICATION_REQUIRED");
    assertThat(count("exports", new Document())).isZero();
    assertThat(
            count(
                "security_events",
                new Document("type", "EXPORT_REJECTED")
                    .append("details.reason", "REAUTHENTICATION_REQUIRED")
                    .append("details.action", "CREATE")))
        .isEqualTo(1);
  }

  /**
   * Invalid input is refused with 422 and nothing is created.
   *
   * @param body the body
   * @throws Exception if a request fails
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "{\"kind\":\"OTHER\",\"scope\":{\"type\":\"ALL\"}}",
        "{\"scope\":{\"type\":\"ALL\"}}",
        "{\"kind\":\"TAX_AUDIT\"}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"OTHER\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"TRUSTED_PERSON\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"TRUSTED_PERSON\",\"accountId\":\"6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\",\"accountId\":\"6f1c2a52-8d0e-4b8f-9a8e-0c6e1f9b2d11\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\",\"from\":\"2021-01-01\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2021-01-01\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2025-01-02\",\"to\":\"2025-01-01\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"1990-01-01\",\"to\":\"2020-01-02\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2021-01-01\",\"to\":\"2027-11-30\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"2021-02-30\",\"to\":\"2022-01-01\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"PERIOD\",\"from\":\"01.01.2021\",\"to\":\"2022-01-01\"}}",
        "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\"},\"purposeConfirmed\":true}"
      })
  @DisplayName("ungültige Eingaben 422, nichts erzeugt")
  void invalidInput(String body) throws Exception {
    TrustedPerson person = exporter();
    renew(person);

    MvcResult result = request(person, body);

    assertThat(result.getResponse().getStatus()).isEqualTo(422);
    assertThat(code(result)).isEqualTo("VALIDATION_FAILED");
    assertThat(count("exports", new Document())).isZero();
    assertThat(
            count(
                "security_events",
                new Document("type", "EXPORT_REJECTED").append("details.reason", "INVALID_INPUT")))
        .isEqualTo(1);
  }

  /**
   * Unknown fields and broken JSON are refused with 400.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("unbekannte Felder 400")
  void unknownField() throws Exception {
    TrustedPerson person = exporter();
    renew(person);

    assertThat(
            request(person, "{\"kind\":\"TAX_AUDIT\",\"scope\":{\"type\":\"ALL\"},\"x\":1}")
                .getResponse()
                .getStatus())
        .isEqualTo(400);
    assertThat(request(person, "{\"kind\":").getResponse().getStatus()).isEqualTo(400);
    assertThat(count("exports", new Document())).isZero();
  }

  /**
   * The full export is refused while the operator has not enabled it (FR-025).
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("Vollexport nicht freigegeben: 403 FULL_EXPORT_DISABLED")
  void fullDisabled() throws Exception {
    TrustedPerson person = exporter();
    renew(person);

    MvcResult result =
        request(
            person, "{\"kind\":\"FULL\",\"scope\":{\"type\":\"ALL\"},\"purposeConfirmed\":true}");

    assertThat(result.getResponse().getStatus()).isEqualTo(403);
    assertThat(code(result)).isEqualTo("FULL_EXPORT_DISABLED");
    assertThat(
            JsonPath.<Boolean>read(
                body(person.browser().send(MockMvcRequestBuilders.get("/api/exports/options"))),
                "$.fullExportEnabled"))
        .isFalse();
  }

  /**
   * An accepted export answers 202 with the password once; no other answer contains it.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("202 mit Passwort und no-store; Passwort in keiner weiteren Antwort")
  void accepted() throws Exception {
    TrustedPerson person = exporter();
    renew(person);

    MvcResult result = request(person, TAX_AUDIT_ALL);

    assertThat(result.getResponse().getStatus()).isEqualTo(202);
    assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
    String password = JsonPath.read(body(result), "$.password");
    assertThat(password).matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{24}");
    String id = JsonPath.read(body(result), "$.export.id");
    awaitFinished(person, id);
    assertThat(body(person.browser().send(MockMvcRequestBuilders.get("/api/exports"))))
        .contains(id)
        .doesNotContain(password);
    assertThat(body(person.browser().send(MockMvcRequestBuilders.get("/api/exports/" + id))))
        .doesNotContain(password);
    assertThat(mongo.getCollection("exports").find().into(new java.util.ArrayList<>()).toString())
        .doesNotContain(password);
  }

  /**
   * While an export runs anywhere in the instance a second one is refused with 409.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("zweiter Auftrag während RUNNING: 409 EXPORT_RUNNING in der ganzen Instanz")
  void oneRunning() throws Exception {
    mongo
        .getCollection("exports")
        .insertOne(
            new Document("_id", UUID.randomUUID())
                .append("kind", "TAX_AUDIT")
                .append("scope", new Document("type", "ALL"))
                .append("requestedBy", UUID.randomUUID())
                .append("requestedByName", "andere.person")
                .append("requestedAt", Date.from(clock.instant()))
                .append("status", "RUNNING"));
    TrustedPerson person = exporter();
    renew(person);

    MvcResult result = request(person, TAX_AUDIT_ALL);

    assertThat(result.getResponse().getStatus()).isEqualTo(409);
    assertThat(code(result)).isEqualTo("EXPORT_RUNNING");
    assertThat(count("exports", new Document())).isEqualTo(1);
  }

  /**
   * The eleventh export of a day is refused with 429.
   *
   * @throws Exception if a request fails
   */
  @Test
  @DisplayName("elfter Export am Tag 429")
  void dailyLimit() throws Exception {
    TrustedPerson person = exporter();
    for (int i = 0; i < 10; i++) {
      export(person, TAX_AUDIT_ALL);
    }

    MvcResult result = request(person, TAX_AUDIT_ALL);

    assertThat(result.getResponse().getStatus()).isEqualTo(429);
    assertThat(code(result)).isEqualTo("USAGE_LIMIT_EXCEEDED");
    assertThat(count("exports", new Document())).isEqualTo(10);
    assertThat(
            count(
                "security_events",
                new Document("type", "EXPORT_REJECTED")
                    .append("details.reason", "USAGE_LIMIT_EXCEEDED")))
        .isEqualTo(1);
  }

  /**
   * Reads the problem code.
   *
   * @param result the result
   * @return the code
   * @throws Exception if the body cannot be read
   */
  private static String code(MvcResult result) throws Exception {
    return JsonPath.read(body(result), "$.code");
  }
}
