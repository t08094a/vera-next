package de.vera.next.mandate;

import de.vera.next.VeraApplication;
import de.vera.next.identity.AccountProvisioning;
import de.vera.next.shared.UserId;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestClock;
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
 * Base of the integration tests of the mandates: whole application, real MongoDB, real login with
 * password and passkey, adjustable clock.
 */
@SpringBootTest(classes = VeraApplication.class)
@AutoConfigureMockMvc
@Import(IdentityTestSupport.class)
abstract class MandateIntegrationTest {

  @Autowired protected MockMvc mvc;
  @Autowired protected AccountProvisioning provisioning;
  @Autowired protected TestClock clock;
  @Autowired protected MongoTemplate mongo;

  /**
   * Connects the application to the test database.
   *
   * @param registry the properties
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Empties the database and sets the clock to 2026-11-29, 10:00 in Berlin. */
  @BeforeEach
  void resetState() {
    MongoTestSupport.resetDatabase();
    clock.setBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
  }

  /**
   * A trusted person with completed initial setup, logged in with both factors.
   *
   * @return the person and its browser
   * @throws Exception if a request fails
   */
  protected TrustedPerson loggedIn() throws Exception {
    String username = IdentityTestSupport.newUsername();
    UserId id =
        provisioning.provision(
            username,
            IdentityTestSupport.START_PASSWORD.toCharArray(),
            clock.instant().plus(Duration.ofDays(7)));
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.completeInitialSetup(
        username,
        IdentityTestSupport.START_PASSWORD,
        IdentityTestSupport.OWN_PASSWORD,
        new SoftwarePasskey(LoginBrowser.ORIGIN));
    return new TrustedPerson(id, username, browser);
  }

  /**
   * Counts documents of a collection.
   *
   * @param collection the collection
   * @param filter the filter
   * @return the number
   */
  protected long count(String collection, Document filter) {
    return mongo.getCollection(collection).countDocuments(filter);
  }

  /**
   * A logged in trusted person.
   *
   * @param id the user ID
   * @param username the user name
   * @param browser the logged in browser
   */
  protected record TrustedPerson(UserId id, String username, LoginBrowser browser) {}
}
