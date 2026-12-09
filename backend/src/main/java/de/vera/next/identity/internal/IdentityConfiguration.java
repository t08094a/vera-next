package de.vera.next.identity.internal;

import de.vera.next.identity.ContextWordSource;
import de.vera.next.identity.internal.webauthn.SessionPasskeyCeremonies;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

/** Beans of the login that need configuration (research R4 to R6). */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IdentityProperties.class)
class IdentityConfiguration {

  /** Time limit of the compromised-password check. */
  private static final Duration CHECK_TIMEOUT = Duration.ofSeconds(3);

  /**
   * Check for compromised passwords at Have I Been Pwned; local and in tests a list without network
   * takes its place.
   *
   * @param properties the settings
   * @return the check
   */
  @Bean
  @Profile("!local & !test")
  CompromisedPasswordCheck compromisedPasswordCheck(IdentityProperties properties) {
    return new PwnedPasswordRangeCheck(properties.pwnedBaseUrl(), CHECK_TIMEOUT);
  }

  /**
   * Password rules with the documented context words and those of the organisation (006 FR-015).
   *
   * @param additionalWords words of the organisation; absent only in module tests of identity
   * @return the policy
   */
  @Bean
  PasswordPolicy passwordPolicy(ObjectProvider<ContextWordSource> additionalWords) {
    return PasswordPolicy.withDocumentedContextWords(
        () -> additionalWords.getIfAvailable(() -> Set::of).contextWords());
  }

  /**
   * Waiting times after failed attempts.
   *
   * @param store the counters
   * @param clock time source
   * @return the throttle
   */
  @Bean
  LoginThrottle loginThrottle(ThrottleStore store, Clock clock) {
    return new LoginThrottle(store, clock);
  }

  /**
   * State of the passkey ceremonies.
   *
   * @return the storage
   */
  @Bean
  SessionPasskeyCeremonies passkeyCeremonies() {
    return new SessionPasskeyCeremonies();
  }

  /**
   * Storage of the security context in the session, shared by the filter chain and the login
   * endpoints.
   *
   * @return the repository
   */
  @Bean
  SecurityContextRepository securityContextRepository() {
    return new DelegatingSecurityContextRepository(
        new RequestAttributeSecurityContextRepository(),
        new HttpSessionSecurityContextRepository());
  }
}
