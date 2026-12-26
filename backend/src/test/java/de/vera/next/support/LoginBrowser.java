package de.vera.next.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * A browser for integration tests of the login (tasks.md T039 to T041, T044).
 *
 * <p>Keeps session and device cookie like a real browser and offers each step of the login over the
 * HTTP interface of contracts/openapi.yaml. Tests use the profile {@code test}, so the cookies have
 * the local names without {@code __Host-} prefix.
 */
public final class LoginBrowser {

  /** Session cookie in profile test. */
  public static final String SESSION_COOKIE = "VERA_SESSION";

  /** Device cookie in profile test. */
  public static final String DEVICE_COOKIE = "VERA_DEVICE";

  /** Name of the cookie of the code entry (002 research R6), locally without prefix. */
  public static final String REGISTRATION_COOKIE = "VERA_REG";

  /** CSRF cookie in profile test. */
  public static final String CSRF_COOKIE = "XSRF-TOKEN";

  /** Header that carries the CSRF token back. */
  public static final String CSRF_HEADER = "X-XSRF-TOKEN";

  /** Origin of the application as seen by MockMvc. */
  public static final String ORIGIN = "http://localhost";

  private static final ObjectMapper JSON = JsonMapper.builder().build();

  private final MockMvc mvc;
  private @Nullable Cookie session;
  private @Nullable Cookie device;
  private @Nullable Cookie csrf;
  private @Nullable Cookie registration;

  /**
   * Creates a browser without cookies.
   *
   * @param mvc the MockMvc of the test
   */
  public LoginBrowser(MockMvc mvc) {
    this.mvc = mvc;
  }

  /**
   * Creates a second browser on the same device: same device cookie, no session.
   *
   * @return the new browser
   */
  public LoginBrowser sameDeviceNewSession() {
    LoginBrowser other = new LoginBrowser(mvc);
    other.device = device;
    return other;
  }

  /**
   * Returns the login state.
   *
   * @return the AuthState JSON
   * @throws Exception if the request fails
   */
  public JsonNode state() throws Exception {
    MvcResult result = perform(get("/api/auth/session"));
    assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
    return JSON.readTree(result.getResponse().getContentAsString());
  }

  /**
   * Returns the current login step.
   *
   * @return for example {@code SECOND_FACTOR}
   * @throws Exception if the request fails
   */
  public String step() throws Exception {
    return state().path("step").asString();
  }

  /**
   * Sends user name and password.
   *
   * @param username the user name
   * @param password the password
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  public int login(String username, String password) throws Exception {
    ObjectNode body = JSON.createObjectNode().put("username", username).put("password", password);
    return postJson("/api/auth/login", body).getResponse().getStatus();
  }

  /**
   * Replaces the start password.
   *
   * @param newPassword the own password
   * @return the result
   * @throws Exception if the request fails
   */
  public MvcResult setInitialPassword(String newPassword) throws Exception {
    return postJson(
        "/api/auth/initial-password", JSON.createObjectNode().put("newPassword", newPassword));
  }

  /**
   * Requests creation options and registers a passkey of the device.
   *
   * @param passkey the authenticator
   * @return the HTTP status of the registration, or of the options request if that failed
   * @throws Exception if a request fails
   */
  public int registerPasskey(SoftwarePasskey passkey) throws Exception {
    MvcResult options = send(post("/webauthn/register/options"));
    if (options.getResponse().getStatus() != HttpStatus.OK.value()) {
      return options.getResponse().getStatus();
    }
    String body = passkey.register(options.getResponse().getContentAsString(), "Testgerät");
    return send(post("/webauthn/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .getResponse()
        .getStatus();
  }

  /**
   * Creates the recovery codes of the initial setup.
   *
   * @return the ten codes
   * @throws Exception if the request fails
   */
  public List<String> createRecoveryCodes() throws Exception {
    MvcResult result = send(post("/api/auth/recovery-codes"));
    assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
    List<String> codes = new ArrayList<>();
    JSON.readTree(result.getResponse().getContentAsString())
        .path("recoveryCodes")
        .forEach(code -> codes.add(code.asString()));
    return codes;
  }

  /**
   * Confirms that the recovery codes are kept safe.
   *
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  public int acknowledgeRecoveryCodes() throws Exception {
    return send(post("/api/auth/recovery-codes/acknowledge")).getResponse().getStatus();
  }

  /**
   * Runs the passkey login ceremony.
   *
   * @param passkey the authenticator
   * @param userVerified whether the authenticator performs user verification
   * @param ignoreAllowedCredentials true signs even if the server offered other credentials
   * @return the HTTP status of the login request, or of the options request if that failed
   * @throws Exception if a request fails
   */
  public int loginWithPasskey(
      SoftwarePasskey passkey, boolean userVerified, boolean ignoreAllowedCredentials)
      throws Exception {
    MvcResult options = send(post("/webauthn/authenticate/options"));
    if (options.getResponse().getStatus() != HttpStatus.OK.value()) {
      return options.getResponse().getStatus();
    }
    String optionsJson = options.getResponse().getContentAsString();
    if (ignoreAllowedCredentials) {
      ObjectNode modified = (ObjectNode) JSON.readTree(optionsJson);
      modified.remove("allowCredentials");
      optionsJson = JSON.writeValueAsString(modified);
    }
    lastAssertion = passkey.authenticate(optionsJson, userVerified);
    return sendAssertion(lastAssertion);
  }

  /**
   * Renewed login with password and passkey, as needed before changes that create access (FR-051;
   * 002 FR-001, FR-016, FR-023).
   *
   * @param password the own password
   * @param passkey the registered passkey
   * @throws Exception if a request fails
   */
  public void reauthenticate(String password, SoftwarePasskey passkey) throws Exception {
    MvcResult result =
        send(
            post("/api/account/reauthentication")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    JSON.writeValueAsString(JSON.createObjectNode().put("password", password))));
    assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
    assertThat(loginWithPasskey(passkey, true, false)).isEqualTo(HttpStatus.OK.value());
  }

  /**
   * Sends a JSON body with CSRF token.
   *
   * @param request the request without body
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  public MvcResult sendJson(MockHttpServletRequestBuilder request, String json) throws Exception {
    return send(request.contentType(MediaType.APPLICATION_JSON).content(json));
  }

  /** The last passkey answer sent, to test replays. */
  private @Nullable String lastAssertion;

  /**
   * Sends the last passkey answer again (replay).
   *
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  public int replayLastAssertion() throws Exception {
    assertThat(lastAssertion).isNotNull();
    return sendAssertion(lastAssertion);
  }

  /**
   * Uses a recovery code as second factor.
   *
   * @param code the code
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  public int useRecoveryCode(String code) throws Exception {
    return useRecoveryCodeResult(code).getResponse().getStatus();
  }

  /**
   * Uses a recovery code instead of the passkey.
   *
   * @param code the code
   * @return the result with status and body
   * @throws Exception if the request fails
   */
  public MvcResult useRecoveryCodeResult(String code) throws Exception {
    return postJson("/api/auth/recovery-code", JSON.createObjectNode().put("recoveryCode", code));
  }

  /**
   * Requests the default list of the mandates, the usual proof of access to them.
   *
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  public int listMandates() throws Exception {
    return listMandates("{}").getResponse().getStatus();
  }

  /**
   * Requests the list of the mandates.
   *
   * @param json the body
   * @return the result
   * @throws Exception if the request fails
   */
  public MvcResult listMandates(String json) throws Exception {
    return sendJson(post("/api/mandates/list"), json);
  }

  /**
   * Logs out.
   *
   * @return the result
   * @throws Exception if the request fails
   */
  public MvcResult logout() throws Exception {
    return send(post("/api/auth/logout"));
  }

  /**
   * Runs the whole initial setup and returns the recovery codes.
   *
   * @param username the user name
   * @param startPassword the start password
   * @param newPassword the own password
   * @param passkey the authenticator
   * @return the ten recovery codes
   * @throws Exception if a request fails
   */
  public List<String> completeInitialSetup(
      String username, String startPassword, String newPassword, SoftwarePasskey passkey)
      throws Exception {
    assertThat(login(username, startPassword)).isEqualTo(HttpStatus.OK.value());
    assertThat(setInitialPassword(newPassword).getResponse().getStatus())
        .isEqualTo(HttpStatus.OK.value());
    assertThat(registerPasskey(passkey)).isEqualTo(HttpStatus.OK.value());
    List<String> codes = createRecoveryCodes();
    assertThat(acknowledgeRecoveryCodes()).isEqualTo(HttpStatus.OK.value());
    return codes;
  }

  /**
   * Returns the current session cookie.
   *
   * @return the cookie, or null if the browser has no session
   */
  public @Nullable Cookie sessionCookie() {
    return session;
  }

  /**
   * Returns the current CSRF cookie.
   *
   * @return the cookie, or null if the server has not set one yet
   */
  public @Nullable Cookie csrfCookie() {
    return csrf;
  }

  /**
   * Returns the current device cookie.
   *
   * @return the cookie, or null if the device is unknown
   */
  public @Nullable Cookie deviceCookie() {
    return device;
  }

  /** Forgets the cookie of the code entry, like a client that drops cookies (002 FR-010). */
  public void forgetRegistrationCookie() {
    registration = null;
  }

  /**
   * Replaces the session cookie, for example with one of another browser.
   *
   * @param cookie the cookie
   */
  public void useSessionCookie(@Nullable Cookie cookie) {
    this.session = cookie;
  }

  /**
   * Sends a state-changing request like the frontend: with the CSRF token of the cookie in header
   * {@value #CSRF_HEADER}, fetching the cookie first if the browser has none.
   *
   * @param request the request
   * @return the result
   * @throws Exception if a request fails
   */
  public MvcResult send(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
    if (csrf == null) {
      perform(get("/api/auth/session"));
    }
    if (csrf != null) {
      request.header(CSRF_HEADER, csrf.getValue());
    }
    return perform(request);
  }

  /**
   * Sends a request with the cookies of this browser and keeps the cookies the server sets.
   *
   * @param request the request
   * @return the result
   * @throws Exception if the request fails
   */
  public MvcResult perform(AbstractMockHttpServletRequestBuilder<?> request) throws Exception {
    if (session != null) {
      request.cookie(session);
    }
    if (device != null) {
      request.cookie(device);
    }
    if (csrf != null) {
      request.cookie(csrf);
    }
    if (registration != null) {
      request.cookie(registration);
    }
    MvcResult result = mvc.perform(request).andReturn();
    registration = updated(result, REGISTRATION_COOKIE, registration);
    session = updated(result, SESSION_COOKIE, session);
    device = updated(result, DEVICE_COOKIE, device);
    csrf = updated(result, CSRF_COOKIE, csrf);
    return result;
  }

  /**
   * Posts a passkey answer to the login endpoint.
   *
   * @param assertion the answer JSON
   * @return the HTTP status
   * @throws Exception if the request fails
   */
  private int sendAssertion(String assertion) throws Exception {
    return send(post("/login/webauthn").contentType(MediaType.APPLICATION_JSON).content(assertion))
        .getResponse()
        .getStatus();
  }

  /**
   * Posts a JSON body with CSRF token.
   *
   * @param path the path
   * @param body the body
   * @return the result
   * @throws Exception if the request fails
   */
  private MvcResult postJson(String path, JsonNode body) throws Exception {
    return send(
        post(path).contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
  }

  /**
   * Applies a cookie the server set or deleted.
   *
   * @param result the response
   * @param name the cookie name
   * @param current the cookie so far
   * @return the cookie to send from now on, or null if it was deleted
   */
  private static @Nullable Cookie updated(MvcResult result, String name, @Nullable Cookie current) {
    Cookie cookie = result.getResponse().getCookie(name);
    if (cookie == null) {
      return current;
    }
    return cookie.getMaxAge() == 0 || cookie.getValue().isEmpty() ? null : cookie;
  }
}
