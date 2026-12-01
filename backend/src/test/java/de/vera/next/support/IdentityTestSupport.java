package de.vera.next.support;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Shared setup of the integration tests of the login: adjustable clock and helpers for accounts.
 */
@TestConfiguration(proxyBeanMethods = false)
public class IdentityTestSupport {

  /** Start password of every provisioned test account; only used in tests. */
  public static final String START_PASSWORD = "Startpasswort-nur-fuer-Tests-1";

  /** Own password chosen during the initial setup of test accounts. */
  public static final String OWN_PASSWORD = "mein eigenes langes Passwort äöü";

  /**
   * The adjustable clock, starting on 29 November 2026, 10:00 in Berlin.
   *
   * @return the clock
   */
  @Bean
  @Primary
  TestClock testClock() {
    return TestClock.atBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
  }

  /**
   * Creates a unique user name that matches {@code [a-z0-9._-]{3,64}}.
   *
   * @return the user name
   */
  public static String newUsername() {
    return "vp." + UUID.randomUUID().toString().substring(0, 13);
  }
}
