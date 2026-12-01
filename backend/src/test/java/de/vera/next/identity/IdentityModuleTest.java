package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;

import de.vera.next.ApplicationConfiguration;
import de.vera.next.audit.SecurityEvent;
import de.vera.next.audit.SecurityEventLog;
import de.vera.next.audit.SecurityEventNotRecordedException;
import de.vera.next.audit.SecurityEventType;
import de.vera.next.shared.UsageLimiter;
import de.vera.next.support.IdentityTestSupport;
import de.vera.next.support.LoginBrowser;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import de.vera.next.support.TestClock;
import de.vera.next.support.TestPasswordCheck;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Module test of {@code identity} (tasks.md T044, constitution VII): the login through the
 * published HTTP interface with the module alone; {@link SecurityEventLog} of {@code audit} and
 * {@link UsageLimiter} are replaced.
 */
@ApplicationModuleTest
@AutoConfigureMockMvc
@Import({ApplicationConfiguration.class, IdentityTestSupport.class, TestPasswordCheck.class})
class IdentityModuleTest {

  @Autowired private MockMvc mvc;

  @Autowired private AccountProvisioning provisioning;

  @Autowired private TestClock clock;

  @MockitoBean private SecurityEventLog events;

  @MockitoBean private UsageLimiter limiter;

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Starts with an empty database. */
  @BeforeEach
  void reset() {
    MongoTestSupport.resetDatabase();
  }

  /** The initial setup and a later login report their events (FR-037). */
  @Test
  @DisplayName("Erstanmeldung und Anmeldung melden ihre Ereignisse")
  void reportsEvents() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = provision();
    new LoginBrowser(mvc)
        .completeInitialSetup(
            username,
            IdentityTestSupport.START_PASSWORD,
            IdentityTestSupport.OWN_PASSWORD,
            passkey);

    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, "falsches Passwort, lang");
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    browser.loginWithPasskey(passkey, true, false);
    browser.logout();

    for (SecurityEventType type :
        new SecurityEventType[] {
          SecurityEventType.LOGIN_PASSWORD_ACCEPTED,
          SecurityEventType.PASSWORD_CHANGED,
          SecurityEventType.PASSKEY_ADDED,
          SecurityEventType.INITIAL_SETUP_COMPLETED,
          SecurityEventType.LOGIN_FAILED,
          SecurityEventType.LOGIN_SUCCEEDED,
          SecurityEventType.LOGOUT
        }) {
      verify(events, atLeastOnce()).record(argThat(event -> event.type() == type));
    }
  }

  /** Throttled attempts are reported (FR-037). */
  @Test
  @DisplayName("Wartezeit wird gemeldet")
  void reportsThrottling() throws Exception {
    String username = provision();
    LoginBrowser browser = new LoginBrowser(mvc);
    for (int i = 0; i < 4; i++) {
      browser.login(username, "falsches Passwort, lang");
    }

    verify(events).record(argThat(event -> event.type() == SecurityEventType.LOGIN_THROTTLED));
  }

  /** If the success event cannot be recorded, the login is refused (FR-037). */
  @Test
  @DisplayName("Anmeldung verweigert, wenn das Protokoll scheitert")
  void refusesLoginIfEventFails() throws Exception {
    SoftwarePasskey passkey = new SoftwarePasskey(LoginBrowser.ORIGIN);
    String username = provision();
    new LoginBrowser(mvc)
        .completeInitialSetup(
            username,
            IdentityTestSupport.START_PASSWORD,
            IdentityTestSupport.OWN_PASSWORD,
            passkey);
    LoginBrowser browser = new LoginBrowser(mvc);
    browser.login(username, IdentityTestSupport.OWN_PASSWORD);
    doAnswer(
            invocation -> {
              SecurityEvent event = invocation.getArgument(0);
              if (event.type() == SecurityEventType.LOGIN_SUCCEEDED) {
                throw new SecurityEventNotRecordedException(event.type(), new RuntimeException());
              }
              return null;
            })
        .when(events)
        .record(any());

    int status = browser.loginWithPasskey(passkey, true, false);

    assertThat(status).isGreaterThanOrEqualTo(500);
    assertThat(browser.step()).isEqualTo("SECOND_FACTOR");
  }

  /**
   * Provisions an account with the test start password.
   *
   * @return the user name
   */
  private String provision() {
    String username = IdentityTestSupport.newUsername();
    provisioning.provision(
        username,
        IdentityTestSupport.START_PASSWORD.toCharArray(),
        clock.instant().plus(Duration.ofDays(7)));
    return username;
  }
}
