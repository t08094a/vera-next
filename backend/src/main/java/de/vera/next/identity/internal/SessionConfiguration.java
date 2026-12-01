package de.vera.next.identity.internal;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.mongodb.spring.session.JacksonMongoSessionConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.session.SessionIdGenerator;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;
import org.springframework.session.web.http.DefaultCookieSerializer;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

/**
 * Sessions in MongoDB (FR-004, FR-039, FR-057, research R3, docs/adr/0004).
 *
 * <p>JSON instead of Java serialization; only types of Spring Security, the WebAuthn module and
 * {@link AccountPrincipal} are allowed, all other attributes are text. 15 minutes of inactivity;
 * the 8-hour limit and the account status are checked by {@link SessionPolicyFilter}. Session IDs
 * have 256 random bits. The cookie is not readable by scripts, only sent over TLS and not with
 * requests from other sites.
 */
@Configuration(proxyBeanMethods = false)
@EnableSpringHttpSession
class SessionConfiguration {

  /** Inactivity limit (FR-004). */
  static final Duration INACTIVITY = Duration.ofMinutes(15);

  /** Base name of the session cookie. */
  static final String COOKIE = "VERA_SESSION";

  /** Collection of the sessions. */
  static final String COLLECTION = "sessions";

  /**
   * The session repository.
   *
   * @param mongo database access of the application user
   * @return the repository
   */
  @Bean
  RotatingMongoSessionRepository sessionRepository(MongoTemplate mongo) {
    RotatingMongoSessionRepository repository = new RotatingMongoSessionRepository(mongo);
    repository.setCollectionName(COLLECTION);
    repository.setDefaultMaxInactiveInterval(INACTIVITY);
    repository.setMongoSessionConverter(converter());
    repository.setSessionIdGenerator(new RandomSessionIdGenerator());
    return repository;
  }

  /**
   * The session cookie.
   *
   * @param properties the cookie settings
   * @return the cookie serializer
   */
  @Bean
  DefaultCookieSerializer cookieSerializer(IdentityProperties properties) {
    DefaultCookieSerializer serializer = new DefaultCookieSerializer();
    serializer.setCookieName(properties.cookie(COOKIE));
    serializer.setCookiePath("/");
    serializer.setUseHttpOnlyCookie(true);
    serializer.setUseSecureCookie(true);
    serializer.setSameSite("Strict");
    serializer.setUseBase64Encoding(false);
    return serializer;
  }

  /**
   * JSON converter with the allowed types.
   *
   * @return the converter
   */
  private static JacksonMongoSessionConverter converter() {
    BasicPolymorphicTypeValidator.Builder allowed =
        BasicPolymorphicTypeValidator.builder().allowIfSubType(AccountPrincipal.class);
    WebauthnJacksonModule webauthn = new WebauthnJacksonModule();
    webauthn.configurePolymorphicTypeValidator(allowed);
    List<JacksonModule> modules =
        new ArrayList<>(
            SecurityJacksonModules.getModules(
                SessionConfiguration.class.getClassLoader(), allowed));
    modules.add(webauthn);
    return new JacksonMongoSessionConverter(modules);
  }

  /** Session IDs with 32 random bytes, Base64url without padding (ASVS 11.5.1). */
  static final class RandomSessionIdGenerator implements SessionIdGenerator {

    /** 32 bytes are 256 bits. */
    private static final int BYTES = 32;

    private final SecureRandom random = new SecureRandom();

    /**
     * Creates a new session ID.
     *
     * @return the ID
     */
    @Override
    public String generate() {
      byte[] bytes = new byte[BYTES];
      random.nextBytes(bytes);
      return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
  }
}
