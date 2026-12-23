package de.vera.next.identity;

import de.vera.next.VeraApplication;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestClock;
import de.vera.next.support.TestPasswordCheck;
import java.time.Duration;
import java.time.LocalDateTime;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base of the integration tests of the login: whole application, MongoDB as replica set with the
 * application role, adjustable clock, test accounts through {@link AccountProvisioning}.
 */
@SpringBootTest(classes = VeraApplication.class)
@AutoConfigureMockMvc
@Import(IdentityTestSupport.class)
public abstract class IdentityIntegrationTest {

  @Autowired protected MockMvc mvc;

  @Autowired protected AccountProvisioning provisioning;

  @Autowired protected TestClock clock;

  @Autowired protected MongoTemplate mongo;

  @Autowired protected TestPasswordCheck passwordCheck;

  @Autowired
  protected de.vera.next.trustedperson.internal.TrustedPersonDetailsStore trustedPersonDetails;

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Starts each test with an empty database at a fixed time. */
  @BeforeEach
  void resetState() {
    MongoTestSupport.resetDatabase();
    clock.setBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
    passwordCheck.setAvailable(true);
  }

  /**
   * Provisions an account with the test start password, valid for 7 days.
   *
   * @return the user name
   */
  protected String newAccount() {
    String username = IdentityTestSupport.newUsername();
    provisioning.provision(
        username,
        IdentityTestSupport.START_PASSWORD.toCharArray(),
        clock.instant().plus(Duration.ofDays(7)));
    return username;
  }

  /**
   * Provisions an account and completes its initial setup in a separate browser.
   *
   * @param passkey the passkey to register
   * @return the user name
   * @throws Exception if a request fails
   */
  protected String activeAccount(SoftwarePasskey passkey) throws Exception {
    String username = newAccount();
    new LoginBrowser(mvc)
        .completeInitialSetup(
            username,
            IdentityTestSupport.START_PASSWORD,
            IdentityTestSupport.OWN_PASSWORD,
            passkey);
    // A trusted person stores her name and phone before her first mandate (023 FR-007).
    trustedPersonDetails.seedIfAbsent(
        de.vera.next.shared.UserId.of(account(username).get("_id", java.util.UUID.class)),
        new de.vera.next.trustedperson.internal.TrustedPersonDetails(
            "Test " + username, "+49 911 000000", null, null, null, null),
        clock.instant());
    return username;
  }

  /**
   * Creates an active administrator and logs it in; it has only the role of an administrator.
   *
   * @param passkey the passkey to register
   * @return the logged in administrator
   * @throws Exception if a request fails
   */
  protected Administrator administrator(SoftwarePasskey passkey) throws Exception {
    String username = activeAccount(passkey);
    provisioning.grantRole(username, AccountRole.ADMINISTRATOR);
    provisioning.revokeRole(username, AccountRole.TRUSTED_PERSON);
    LoginBrowser browser = new LoginBrowser(mvc);
    org.assertj.core.api.Assertions.assertThat(
            browser.login(username, IdentityTestSupport.OWN_PASSWORD))
        .isEqualTo(200);
    org.assertj.core.api.Assertions.assertThat(browser.loginWithPasskey(passkey, true, false))
        .isEqualTo(200);
    return new Administrator(username, browser, passkey);
  }

  /**
   * A logged in administrator.
   *
   * @param username the user name
   * @param browser the logged in browser
   * @param passkey the registered passkey
   */
  protected record Administrator(String username, LoginBrowser browser, SoftwarePasskey passkey) {

    /**
     * Renews the login with both factors.
     *
     * @throws Exception if a request fails
     */
    public void reauthenticate() throws Exception {
      browser.reauthenticate(IdentityTestSupport.OWN_PASSWORD, passkey);
    }
  }

  /**
   * Counts stored security events of a type.
   *
   * @param type the event type
   * @return the number of events
   */
  protected long events(String type) {
    return mongo.getCollection("security_events").countDocuments(new Document("type", type));
  }

  /**
   * Reads the stored account.
   *
   * @param username the user name
   * @return the account document
   */
  protected Document account(String username) {
    Document account =
        mongo.getCollection("accounts").find(new Document("username", username)).first();
    if (account == null) {
      throw new IllegalStateException("no account " + username);
    }
    return account;
  }
}
