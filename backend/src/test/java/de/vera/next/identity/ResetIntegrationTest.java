package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.web.servlet.MvcResult;

/** Shared steps of the tests of 003 US2 "Konto zurücksetzen". */
abstract class ResetIntegrationTest extends RegistrationIntegrationTest {

  /** The new password of a reset. */
  protected static final String NEW_PASSWORD = "ein neues langes Passwort nach dem Zuruecksetzen";

  /** The logged in administrator. */
  protected Administrator admin;

  /**
   * One logged in administrator.
   *
   * @throws Exception if a request fails
   */
  @BeforeEach
  void administrator() throws Exception {
    admin = administrator(new SoftwarePasskey(LoginBrowser.ORIGIN));
  }

  /**
   * Creates a logged in trusted person.
   *
   * @return the person
   * @throws Exception if a request fails
   */
  protected Person person() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = activeAccount(passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);
    return new Person(username, account(username).get("_id", UUID.class), browser, passkey);
  }

  /**
   * Sends {@code createResetCode} as the administrator.
   *
   * @param id the account ID in the path
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult createCode(String id) throws Exception {
    return admin.browser().send(post("/api/admin/accounts/" + id + "/reset-code"));
  }

  /**
   * Sends {@code revokeResetCode} as the administrator.
   *
   * @param id the account ID in the path
   * @return the result
   * @throws Exception if the request fails
   */
  protected MvcResult revokeCode(String id) throws Exception {
    return admin.browser().send(post("/api/admin/accounts/" + id + "/reset-code/revocation"));
  }

  /**
   * Renews the login of the administrator and creates a reset code.
   *
   * @param person the account
   * @return the value of the code
   * @throws Exception if a request fails
   */
  protected String resetCode(Person person) throws Exception {
    admin.reauthenticate();
    MvcResult created = createCode(person.id());
    assertThat(created.getResponse().getStatus()).isEqualTo(201);
    return json(created).path("code").asString();
  }

  /**
   * Sends {@code redeemResetCode}.
   *
   * @param browser the browser
   * @param username the entered user name
   * @param code the entered code
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult redeemReset(LoginBrowser browser, String username, String code)
      throws Exception {
    return browser.sendJson(
        post("/api/reset/code"),
        JSON.writeValueAsString(
            JSON.createObjectNode().put("username", username).put("code", code)));
  }

  /**
   * Sends {@code setResetPassword}.
   *
   * @param browser the browser
   * @param password the new password
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult resetPassword(LoginBrowser browser, String password) throws Exception {
    return browser.sendJson(
        post("/api/reset/password"),
        JSON.writeValueAsString(JSON.createObjectNode().put("newPassword", password)));
  }

  /**
   * Runs a reset up to the new passkey: code, password, passkey.
   *
   * @param browser a fresh browser
   * @param username the user name
   * @param code the code
   * @param passkey the new passkey
   * @throws Exception if a request fails
   */
  protected static void resetUpToRecoveryCodes(
      LoginBrowser browser, String username, String code, SoftwarePasskey passkey)
      throws Exception {
    assertThat(redeemReset(browser, username, code).getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("RESET_PASSWORD");
    assertThat(resetPassword(browser, NEW_PASSWORD).getResponse().getStatus()).isEqualTo(200);
    assertThat(browser.step()).isEqualTo("RESET_PASSKEY");
    assertThat(browser.registerPasskey(passkey)).isEqualTo(200);
  }

  /**
   * Runs a whole reset in a fresh browser.
   *
   * @param username the user name
   * @param code the code
   * @param passkey the new passkey
   * @return the logged in browser and the new recovery codes
   * @throws Exception if a request fails
   */
  protected Completed completeReset(String username, String code, SoftwarePasskey passkey)
      throws Exception {
    LoginBrowser browser = new LoginBrowser(mvc);
    resetUpToRecoveryCodes(browser, username, code, passkey);
    List<String> recoveryCodes = browser.createRecoveryCodes();
    assertThat(browser.acknowledgeRecoveryCodes()).isEqualTo(200);
    return new Completed(browser, recoveryCodes, passkey);
  }

  /**
   * Reads the problem code.
   *
   * @param result the result
   * @return the code
   * @throws Exception if the body cannot be read
   */
  protected static String code(MvcResult result) throws Exception {
    return json(result).path("code").asString();
  }

  /**
   * Returns the ID of the administrator.
   *
   * @return the account ID
   */
  protected UUID adminId() {
    return account(admin.username()).get("_id", UUID.class);
  }

  /**
   * Reads the events of a type.
   *
   * @param type the type
   * @return the events, oldest first
   */
  protected List<Document> eventsOf(String type) {
    return mongo
        .getCollection("security_events")
        .find(new Document("type", type))
        .into(new ArrayList<>());
  }

  /**
   * Reads the reset codes of an account.
   *
   * @param accountId the account
   * @return the codes
   */
  protected List<Document> resetCodes(UUID accountId) {
    return mongo
        .getCollection("invitations")
        .find(new Document("accountId", accountId).append("kind", "RESET"))
        .into(new ArrayList<>());
  }

  /**
   * Reads the passkeys of an account.
   *
   * @param username the user name
   * @return the passkeys
   */
  protected List<Document> passkeys(String username) {
    return mongo
        .getCollection("passkeys")
        .find(new Document("userHandle", account(username).get("webAuthnUserHandle")))
        .into(new ArrayList<>());
  }

  /**
   * Counts documents.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the number
   */
  protected long count(String collection, Document filter) {
    return mongo.getCollection(collection).countDocuments(filter);
  }

  /**
   * Makes the event store refuse events of one type, runs an action and lifts the refusal.
   *
   * @param type the refused type
   * @param action the action
   * @throws Exception if the action fails
   */
  protected static void refusingEvents(String type, ThrowingAction action) throws Exception {
    try (var client = MongoTestSupport.openAdministratorClient()) {
      var database = client.getDatabase("vera");
      database.runCommand(
          new Document("collMod", "security_events")
              .append("validator", new Document("type", new Document("$ne", type)))
              .append("validationAction", "error"));
      try {
        action.run();
      } finally {
        database.runCommand(
            new Document("collMod", "security_events").append("validator", new Document()));
      }
    }
  }

  /** An action that may throw. */
  @FunctionalInterface
  protected interface ThrowingAction {

    /**
     * Runs the action.
     *
     * @throws Exception if it fails
     */
    void run() throws Exception;
  }

  /**
   * A logged in person.
   *
   * @param username the user name
   * @param uuid the account ID
   * @param browser the browser
   * @param passkey the passkey
   */
  protected record Person(
      String username, UUID uuid, LoginBrowser browser, SoftwarePasskey passkey) {

    /**
     * Returns the account ID as text.
     *
     * @return the ID
     */
    String id() {
      return uuid.toString();
    }
  }

  /**
   * A completed reset.
   *
   * @param browser the logged in browser
   * @param recoveryCodes the new recovery codes
   * @param passkey the new passkey
   */
  protected record Completed(
      LoginBrowser browser, List<String> recoveryCodes, SoftwarePasskey passkey) {}
}
