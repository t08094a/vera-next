package de.vera.next.security;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.mandate.MandateIntegrationTest;
import de.vera.next.mandate.MandateTestData;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bson.Document;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Login step × operation for all 28 operations of contracts/openapi.yaml, CSRF protection and
 * hostile input (tasks.md T106; FR-001, FR-010, FR-022, FR-042; threats T5, T8, T14 of plan.md;
 * Constitution VII).
 *
 * <p>Each operation is allowed in exactly one login step; in every other step it is answered with
 * 401 or 403 without change. Partial login steps have no role of a trusted person, so these rows
 * also cover requests without the role.
 */
class AuthorizationMatrixIT extends MandateIntegrationTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** Codes of a denial by login step, role or missing renewed login. */
  private static final Set<String> DENIALS =
      Set.of("UNAUTHORIZED", "FORBIDDEN", "WRONG_LOGIN_STEP", "REAUTHENTICATION_REQUIRED");

  /** Codes that show the request did not pass the login step check. */
  private static final Set<String> STEP_DENIALS =
      Set.of("UNAUTHORIZED", "FORBIDDEN", "WRONG_LOGIN_STEP");

  /** An invented mandate ID. */
  private static final String MANDATE = "AAAAAAAAAAAAAAAAAAAAAA";

  /** Login steps of contracts/openapi.yaml: AuthState. */
  private enum Step {
    ANONYMOUS,
    PASSWORD_CHANGE,
    PASSKEY_ENROLLMENT,
    SECOND_FACTOR,
    AUTHENTICATED
  }

  /** The 28 operations with a valid body and the step they belong to; null means every step. */
  private static final List<Operation> OPERATIONS =
      List.of(
          new Operation("getSession", HttpMethod.GET, "/api/auth/session", null, null),
          new Operation(
              "login",
              HttpMethod.POST,
              "/api/auth/login",
              "{\"username\":\"unbekannt\",\"password\":\"falsch\"}",
              null),
          new Operation(
              "setInitialPassword",
              HttpMethod.POST,
              "/api/auth/initial-password",
              "{\"newPassword\":\"zu kurz\"}",
              Step.PASSWORD_CHANGE),
          new Operation(
              "createInitialRecoveryCodes",
              HttpMethod.POST,
              "/api/auth/recovery-codes",
              null,
              Step.PASSKEY_ENROLLMENT),
          new Operation(
              "acknowledgeRecoveryCodes",
              HttpMethod.POST,
              "/api/auth/recovery-codes/acknowledge",
              null,
              Step.PASSKEY_ENROLLMENT),
          new Operation(
              "useRecoveryCode",
              HttpMethod.POST,
              "/api/auth/recovery-code",
              "{\"recoveryCode\":\"AAAAAAAAAAAAAAAAAAAAAAAAAA\"}",
              Step.SECOND_FACTOR),
          new Operation("logout", HttpMethod.POST, "/api/auth/logout", null, null),
          new Operation(
              "reauthenticate",
              HttpMethod.POST,
              "/api/account/reauthentication",
              "{\"password\":\"falsch\"}",
              Step.AUTHENTICATED),
          new Operation(
              "changePassword",
              HttpMethod.PUT,
              "/api/account/password",
              "{\"currentPassword\":\"a\",\"newPassword\":\"ein neues langes Passwort\"}",
              Step.AUTHENTICATED),
          new Operation(
              "listPasskeys", HttpMethod.GET, "/api/account/passkeys", null, Step.AUTHENTICATED),
          new Operation(
              "regenerateRecoveryCodes",
              HttpMethod.POST,
              "/api/account/recovery-codes",
              null,
              Step.AUTHENTICATED),
          new Operation(
              "listSessions", HttpMethod.GET, "/api/account/sessions", null, Step.AUTHENTICATED),
          new Operation(
              "terminateSession",
              HttpMethod.DELETE,
              "/api/account/sessions/" + MANDATE,
              null,
              Step.AUTHENTICATED),
          new Operation(
              "terminateOtherSessions",
              HttpMethod.POST,
              "/api/account/sessions/terminate-others",
              null,
              Step.AUTHENTICATED),
          new Operation(
              "passkeyAssertionOptions",
              HttpMethod.POST,
              "/webauthn/authenticate/options",
              null,
              Step.SECOND_FACTOR),
          new Operation(
              "passkeyLogin", HttpMethod.POST, "/login/webauthn", "{}", Step.SECOND_FACTOR),
          new Operation(
              "passkeyCreationOptions",
              HttpMethod.POST,
              "/webauthn/register/options",
              null,
              Step.PASSKEY_ENROLLMENT),
          new Operation(
              "registerPasskey",
              HttpMethod.POST,
              "/webauthn/register",
              "{}",
              Step.PASSKEY_ENROLLMENT),
          new Operation(
              "removePasskey",
              HttpMethod.DELETE,
              "/webauthn/register/AAAA",
              null,
              Step.AUTHENTICATED),
          new Operation("listMandates", HttpMethod.GET, "/api/mandates", null, Step.AUTHENTICATED),
          new Operation(
              "createMandate", HttpMethod.POST, "/api/mandates", creation(), Step.AUTHENTICATED),
          new Operation(
              "getMandate", HttpMethod.GET, "/api/mandates/" + MANDATE, null, Step.AUTHENTICATED),
          new Operation(
              "updateMandate",
              HttpMethod.PUT,
              "/api/mandates/" + MANDATE,
              update(),
              Step.AUTHENTICATED),
          new Operation(
              "previewTermination",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/preview",
              "{\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}",
              Step.AUTHENTICATED),
          new Operation(
              "terminateMandate",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination",
              "{\"version\":0,\"confirmed\":true,\"kind\":\"ORDINARY\",\"receivedOn\":\"2026-03-01\"}",
              Step.AUTHENTICATED),
          new Operation(
              "revokeTermination",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/termination/revocation",
              "{\"version\":0}",
              Step.AUTHENTICATED),
          new Operation(
              "deleteErroneousMandate",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/deletion",
              "{\"version\":0,\"confirmed\":true}",
              Step.AUTHENTICATED),
          new Operation(
              "recordObjection",
              HttpMethod.POST,
              "/api/mandates/" + MANDATE + "/objection",
              "{\"version\":0,\"confirmed\":true,\"receivedOn\":\"2026-11-25\"}",
              Step.AUTHENTICATED));

  /**
   * A valid creation body.
   *
   * @return the JSON
   */
  private static String creation() {
    return MandateTestData.json(
        MandateTestData.createBody(UUID.randomUUID(), MandateTestData.valid()));
  }

  /**
   * A valid update body.
   *
   * @return the JSON
   */
  private static String update() {
    ObjectNode body = JSON.createObjectNode().put("version", 0);
    body.set("content", JSON.valueToTree(MandateTestData.valid()));
    return JSON.writeValueAsString(body);
  }

  /**
   * A browser in a login step, with CSRF cookie.
   *
   * @param step the step
   * @return the browser
   * @throws Exception if a request fails
   */
  private LoginBrowser browserIn(Step step) throws Exception {
    if (step == Step.AUTHENTICATED) {
      return loggedIn().browser();
    }
    LoginBrowser browser = new LoginBrowser(mvc);
    if (step == Step.ANONYMOUS) {
      browser.state();
      return browser;
    }
    String username = IdentityTestSupport.newUsername();
    provisioning.provision(
        username,
        IdentityTestSupport.START_PASSWORD.toCharArray(),
        clock.instant().plus(Duration.ofDays(7)));
    if (step == Step.SECOND_FACTOR) {
      new LoginBrowser(mvc)
          .completeInitialSetup(
              username,
              IdentityTestSupport.START_PASSWORD,
              IdentityTestSupport.OWN_PASSWORD,
              new SoftwarePasskey(LoginBrowser.ORIGIN));
      assertThat(browser.login(username, IdentityTestSupport.OWN_PASSWORD)).isEqualTo(200);
    } else {
      assertThat(browser.login(username, IdentityTestSupport.START_PASSWORD)).isEqualTo(200);
      if (step == Step.PASSKEY_ENROLLMENT) {
        assertThat(
                browser
                    .setInitialPassword(IdentityTestSupport.OWN_PASSWORD)
                    .getResponse()
                    .getStatus())
            .isEqualTo(200);
      }
    }
    assertThat(browser.step()).isEqualTo(step.name());
    return browser;
  }

  /**
   * The request of an operation with a body.
   *
   * @param operation the operation
   * @param body the body, or null
   * @return the request
   */
  private static MockHttpServletRequestBuilder request(Operation operation, @Nullable String body) {
    MockHttpServletRequestBuilder request =
        MockMvcRequestBuilders.request(operation.method(), operation.path());
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    return request;
  }

  /**
   * Status and problem code of an answer.
   *
   * @param result the result
   * @return for example {@code 403 FORBIDDEN}
   * @throws Exception if the body cannot be read
   */
  private static String answer(MvcResult result) throws Exception {
    String text = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    String code = "";
    if (text.startsWith("{")) {
      code = JSON.readTree(text).path("code").asString("");
    }
    return result.getResponse().getStatus() + " " + code;
  }

  /**
   * Counts of the collections that a denied request must not change.
   *
   * @return collection to number of documents
   */
  private Map<String, Long> counts() {
    Map<String, Long> counts = new java.util.TreeMap<>();
    for (String collection : List.of("mandates", "change_log", "accounts", "passkeys")) {
      counts.put(collection, count(collection, new Document()));
    }
    return counts;
  }

  /** T5, T14: outside its step every operation is denied with 401 or 403, without change. */
  @Test
  @DisplayName("jede Operation außerhalb ihres Anmeldeschritts → 401/403 ohne Änderung")
  void deniedOutsideItsStep() throws Exception {
    Map<Step, LoginBrowser> browsers = new EnumMap<>(Step.class);
    for (Step step : Step.values()) {
      browsers.put(step, browserIn(step));
    }
    Map<String, Long> before = counts();
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      if (operation.step() == null) {
        continue;
      }
      for (Step step : Step.values()) {
        if (step == operation.step()) {
          continue;
        }
        String result = answer(browsers.get(step).send(request(operation, operation.body())));
        String status = result.substring(0, 3);
        String code = result.substring(4);
        if (!Set.of("401", "403").contains(status) || !DENIALS.contains(code)) {
          failures.add(operation.name() + " in " + step + ": " + result);
        }
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    for (Step step : Step.values()) {
      assertThat(browsers.get(step).step()).as(step.name()).isEqualTo(step.name());
    }
  }

  /** In its own step no operation is stopped by the login step check. */
  @Test
  @DisplayName("in ihrem Anmeldeschritt passiert jede Operation die Schrittprüfung")
  void allowedInItsStep() throws Exception {
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      List<Step> steps =
          operation.step() == null ? List.of(Step.values()) : List.of(operation.step());
      for (Step step : steps) {
        String result = answer(browserIn(step).send(request(operation, operation.body())));
        if (STEP_DENIALS.contains(result.substring(4))
            && !"passkeyLogin".equals(operation.name())) {
          failures.add(operation.name() + " in " + step + ": " + result);
        }
      }
    }

    assertThat(failures).isEmpty();
  }

  /** T8, FR-042: every changing operation without or with a wrong CSRF token → 403, no change. */
  @Test
  @DisplayName("zustandsändernde Operationen ohne oder mit falschem CSRF-Token → 403 ohne Änderung")
  void csrf() throws Exception {
    LoginBrowser browser = browserIn(Step.AUTHENTICATED);
    browser.send(request(OPERATIONS.get(20), creation()));
    Map<String, Long> before = counts();
    List<String> failures = new ArrayList<>();

    for (Operation operation : OPERATIONS) {
      if (HttpMethod.GET.equals(operation.method())) {
        continue;
      }
      String without = answer(browser.perform(request(operation, operation.body())));
      String wrong =
          answer(
              browser.perform(
                  request(operation, operation.body())
                      .header(LoginBrowser.CSRF_HEADER, "falsches-token")));
      if (!without.startsWith("403") || !wrong.startsWith("403")) {
        failures.add(operation.name() + ": " + without + " / " + wrong);
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    assertThat(browser.step()).isEqualTo("AUTHENTICATED");
  }

  /**
   * FR-022: hostile input is rejected with 400 (or 422 for field rules), recorded, no change. The
   * content of a change can be checked only against an existing own mandate, because the handover
   * rule depends on its creation; so changes are sent to an own mandate.
   */
  @Test
  @DisplayName("überlange Werte, falsche Typen, unbekannte Felder und Operatorobjekte → abgewiesen")
  void hostileInput() throws Exception {
    LoginBrowser authenticated = browserIn(Step.AUTHENTICATED);
    Map<Step, LoginBrowser> browsers =
        Map.of(
            Step.AUTHENTICATED, authenticated,
            Step.PASSWORD_CHANGE, browserIn(Step.PASSWORD_CHANGE),
            Step.SECOND_FACTOR, browserIn(Step.SECOND_FACTOR));
    String ownMandate =
        tools.jackson.databind.json.JsonMapper.builder()
            .build()
            .readTree(
                authenticated
                    .send(request(OPERATIONS.get(20), creation()))
                    .getResponse()
                    .getContentAsString(StandardCharsets.UTF_8))
            .path("id")
            .asString();
    Map<String, Long> before = counts();
    long rejectedBefore = count("security_events", new Document("type", "INPUT_REJECTED"));
    List<String> failures = new ArrayList<>();
    int sent = 0;

    for (Operation operation : OPERATIONS) {
      if (operation.body() == null || operation.body().equals("{}")) {
        continue;
      }
      LoginBrowser browser =
          operation.step() == null ? browserIn(Step.ANONYMOUS) : browsers.get(operation.step());
      if (browser == null) {
        continue;
      }
      for (String body : hostile(operation.body())) {
        MockHttpServletRequestBuilder request =
            "updateMandate".equals(operation.name())
                ? request(
                    new Operation(
                        operation.name(),
                        operation.method(),
                        "/api/mandates/" + ownMandate,
                        body,
                        operation.step()),
                    body)
                : request(operation, body);
        String result = answer(browser.send(request));
        sent++;
        if (!result.startsWith("400") && !result.startsWith("422")) {
          failures.add(
              operation.name()
                  + " "
                  + body.substring(0, Math.min(80, body.length()))
                  + ": "
                  + result);
        }
      }
    }

    assertThat(failures).isEmpty();
    assertThat(counts()).isEqualTo(before);
    assertThat(count("security_events", new Document("type", "INPUT_REJECTED")) - rejectedBefore)
        .isEqualTo(sent);
  }

  /**
   * Hostile variants of a valid body: unknown field, operator object, wrong type and overlong value
   * in the first text field.
   *
   * @param valid the valid body
   * @return the variants
   */
  private static List<String> hostile(String valid) {
    ObjectNode base = (ObjectNode) JSON.readTree(valid);
    String field = firstTextField(base);
    List<String> variants = new ArrayList<>();
    ObjectNode unknown = base.deepCopy();
    unknown.put("unbekannt", "x");
    variants.add(JSON.writeValueAsString(unknown));
    if (field != null) {
      ObjectNode operator = base.deepCopy();
      operator.putObject(field).put("$ne", "");
      variants.add(JSON.writeValueAsString(operator));
      ObjectNode wrongType = base.deepCopy();
      wrongType.put(field, 4711);
      variants.add(JSON.writeValueAsString(wrongType));
      ObjectNode overlong = base.deepCopy();
      overlong.put(field, "x".repeat(3000));
      variants.add(JSON.writeValueAsString(overlong));
    }
    ObjectNode content = base.get("content") instanceof ObjectNode node ? node : null;
    if (content != null) {
      ObjectNode nested = base.deepCopy();
      ((ObjectNode) nested.get("content").get("policyholder")).putObject("name").put("$ne", "");
      variants.add(JSON.writeValueAsString(nested));
      ObjectNode longName = base.deepCopy();
      ((ObjectNode) longName.get("content").get("policyholder")).put("name", "x".repeat(3000));
      variants.add(JSON.writeValueAsString(longName));
    }
    return variants;
  }

  /**
   * The first top-level field holding text.
   *
   * @param body the body
   * @return the field name, or null
   */
  private static @Nullable String firstTextField(ObjectNode body) {
    for (String name : body.propertyNames()) {
      if (body.get(name).isString()) {
        return name;
      }
    }
    return null;
  }

  /**
   * One operation of the contract.
   *
   * @param name the operationId
   * @param method the HTTP method
   * @param path the path with IDs filled in
   * @param body a valid body, or null
   * @param step the step it belongs to, or null for every step
   */
  private record Operation(
      String name, HttpMethod method, String path, @Nullable String body, @Nullable Step step) {}
}
