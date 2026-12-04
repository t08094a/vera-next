package de.vera.next.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.internal.invitation.Invitation;
import de.vera.next.identity.internal.invitation.InvitationCodes;
import de.vera.next.identity.internal.invitation.InvitationKind;
import de.vera.next.identity.internal.invitation.InvitationRepository;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.SoftwarePasskey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base of the tests of the account creation with a code (002 US2, US5): codes stored directly,
 * clock after the real date because the TTL monitor of MongoDB works by real time.
 */
abstract class RegistrationIntegrationTest extends IdentityIntegrationTest {

  /** Own password chosen during the account creation. */
  protected static final String PASSWORD = "ein eigenes langes Passwort der Kontoanlage";

  /** JSON of requests and answers. */
  protected static final JsonMapper JSON = JsonMapper.builder().build();

  @Autowired protected InvitationRepository invitations;

  @Autowired protected InvitationCodes codes;

  /** Starts each test on 1 January 2030, 10:00 in Berlin. */
  @BeforeEach
  void future() {
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 10, 0));
  }

  /**
   * Stores an open code of the given kind.
   *
   * @param kind invitation or setup code
   * @return the value of the code in blocks
   */
  protected String openCode(InvitationKind kind) {
    String code = codes.generate();
    invitations.createIfFewerThan(
        Invitation.open(
            UUID.randomUUID(),
            kind,
            kind == InvitationKind.INVITATION ? "Bezirk Nord" : null,
            null,
            clock.instant(),
            clock.instant().plus(Duration.ofDays(kind == InvitationKind.INVITATION ? 7 : 1))),
        codes.hash(InvitationCodes.withoutSeparators(code)),
        Integer.MAX_VALUE);
    return code;
  }

  /**
   * Creates an account with an invitation code; it waits for approval and stays logged in.
   *
   * @return the pending account
   * @throws Exception if a request fails
   */
  protected Pending pendingAccount() throws Exception {
    String code = openCode(InvitationKind.INVITATION);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.state();
    String username = json(redeem(browser, code)).path("username").asString();
    password(browser, PASSWORD);
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    browser.registerPasskey(passkey);
    browser.createRecoveryCodes();
    browser.acknowledgeRecoveryCodes();
    return new Pending(
        username, account(username).get("_id", UUID.class).toString(), browser, passkey);
  }

  /**
   * An account waiting for approval, logged in.
   *
   * @param username the user name
   * @param id the account ID
   * @param browser the logged in browser
   * @param passkey the passkey
   */
  protected record Pending(
      String username, String id, LoginBrowser browser, SoftwarePasskey passkey) {}

  /**
   * Sends {@code redeemInvitation}.
   *
   * @param browser the browser
   * @param code the entered code
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult redeem(LoginBrowser browser, String code) throws Exception {
    return browser.sendJson(
        post("/api/registration/invitation"),
        JSON.writeValueAsString(JSON.createObjectNode().put("code", code)));
  }

  /**
   * Sends {@code setRegistrationPassword}.
   *
   * @param browser the browser
   * @param password the new password
   * @return the result
   * @throws Exception if the request fails
   */
  protected static MvcResult password(LoginBrowser browser, String password) throws Exception {
    return browser.sendJson(
        post("/api/registration/password"),
        JSON.writeValueAsString(JSON.createObjectNode().put("newPassword", password)));
  }

  /**
   * Parses a JSON answer.
   *
   * @param result the result
   * @return the JSON
   * @throws Exception if the body cannot be read
   */
  protected static JsonNode json(MvcResult result) throws Exception {
    return JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
  }

  /**
   * Reads the stored code.
   *
   * @param code the value in blocks
   * @return the document
   */
  protected Document storedCode(String code) {
    Document document =
        mongo
            .getCollection("invitations")
            .find(
                new Document(
                    "codeHash",
                    new org.bson.types.Binary(codes.hash(InvitationCodes.withoutSeparators(code)))))
            .first();
    if (document == null) {
      throw new IllegalStateException("no code");
    }
    return document;
  }
}
