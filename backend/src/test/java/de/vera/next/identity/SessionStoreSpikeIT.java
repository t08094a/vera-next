package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import de.vera.next.support.MongoTestSupport;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.bson.Document;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mongodb.spring.session.JacksonMongoSessionConverter;
import org.mongodb.spring.session.MongoIndexedSessionRepository;
import org.mongodb.spring.session.MongoSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.jackson.SecurityJacksonModules;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialParameters;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthentication;
import org.springframework.security.web.webauthn.jackson.WebauthnJacksonModule;
import org.springframework.session.SessionIdGenerator;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.exc.InvalidDefinitionException;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

/**
 * Risk test for sessions in MongoDB (tasks.md T013, research R3).
 *
 * <p>Proves that {@code mongodb-spring-session} 4.0.0, built against Spring Boot 4.0, works with
 * Spring Boot 4.2 and Spring Security 7.2 as the application needs it: saving and loading, JSON
 * instead of Java serialization (including the multi-factor authorities), expiry after inactivity,
 * a new session ID after each login step, 256-bit session IDs and the HTTP filter chain with a
 * hardened cookie. If this test cannot be made to pass, research R3 prescribes an own {@code
 * SessionRepository}.
 *
 * <p>Findings that shape the production configuration (docs/adr/0004):
 *
 * <ul>
 *   <li>The library keeps the document of the old ID after {@code changeSessionId()}; {@link
 *       RotatingMongoSessionRepository} removes it.
 *   <li>Only types allowed by the polymorphic type validator can be stored; a session with any
 *       other attribute type cannot be loaded again and is lost.
 *   <li>Spring Security's passkey options cannot be stored in a JSON session; the passkey ceremony
 *       needs its own storage (risk test T014).
 * </ul>
 */
@SpringBootTest(classes = SessionStoreSpikeIT.SpikeApplication.class)
@AutoConfigureMockMvc
class SessionStoreSpikeIT {

  /** Inactivity limit of FR-004. */
  private static final Duration INACTIVITY = Duration.ofMinutes(15);

  /** Collection used by the session repository. */
  private static final String COLLECTION = "sessions";

  @Autowired private MongoIndexedSessionRepository repository;

  @Autowired private MongoTemplate mongo;

  @Autowired private MockMvc mvc;

  /**
   * Connects the context to the test database as the restricted application user.
   *
   * @param registry property registry of the test context
   */
  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    MongoTestSupport.registerApplicationConnection(registry);
  }

  /** Starts from an empty database. */
  @BeforeAll
  static void emptyDatabase() {
    MongoTestSupport.resetDatabase();
  }

  /** A saved session is found again with its attributes. */
  @Test
  @DisplayName("speichert und lädt eine Sitzung mit Attributen")
  void savesAndLoadsAttributes() {
    MongoSession session = repository.createSession();
    session.setAttribute("step", "PASSWORD_ACCEPTED");
    session.setAttribute("startedAt", "2026-11-29T08:00:00Z");
    repository.save(session);

    MongoSession loaded = repository.findById(session.getId());

    assertThat(loaded).isNotNull();
    assertThat(loaded.<String>getAttribute("step")).isEqualTo("PASSWORD_ACCEPTED");
    assertThat(loaded.<String>getAttribute("startedAt")).isEqualTo("2026-11-29T08:00:00Z");
  }

  /**
   * Finding: an attribute type not allowed by the type validator makes the whole session
   * unreadable. Sessions may therefore only hold strings and explicitly allowed types.
   */
  @Test
  @DisplayName("Befund: nicht freigegebener Attributtyp macht die Sitzung unlesbar")
  void discardsSessionWithUnapprovedAttributeType() {
    MongoSession session = repository.createSession();
    session.setAttribute("startedAt", Instant.parse("2026-11-29T08:00:00Z").toEpochMilli());
    repository.save(session);

    assertThat(repository.findById(session.getId())).isNull();
  }

  /** Attributes are stored as JSON documents, never as serialized Java objects. */
  @Test
  @DisplayName("speichert Attribute als JSON, nicht als Java-Serialisierung")
  void storesJsonNotJavaSerialization() {
    MongoSession session = repository.createSession();
    session.setAttribute("marker", "JSON-MARKER");
    repository.save(session);

    Document raw =
        mongo.getCollection(COLLECTION).find(new Document("_id", session.getId())).first();

    assertThat(raw).isNotNull();
    assertThat(raw.toJson()).contains("JSON-MARKER").doesNotContain("$binary");
  }

  /** The security context with password and passkey factor survives a round trip. */
  @Test
  @DisplayName("speichert den Sicherheitskontext mit beiden Faktoren")
  void roundTripsSecurityContextWithFactorAuthorities() {
    Instant passwordAt = Instant.parse("2026-11-29T08:00:00Z");
    Instant passkeyAt = Instant.parse("2026-11-29T08:00:30Z");
    List<GrantedAuthority> authorities =
        List.of(
            new SimpleGrantedAuthority("ROLE_TRUSTED_PERSON"),
            FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY)
                .issuedAt(passwordAt)
                .build(),
            FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.WEBAUTHN_AUTHORITY)
                .issuedAt(passkeyAt)
                .build());
    SecurityContext context =
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                "vertrauensperson.a", null, authorities));

    SecurityContext loaded = roundTrip("SPRING_SECURITY_CONTEXT", context);

    assertThat(loaded.getAuthentication()).isNotNull();
    assertThat(loaded.getAuthentication().getName()).isEqualTo("vertrauensperson.a");
    assertThat(List.<GrantedAuthority>copyOf(loaded.getAuthentication().getAuthorities()))
        .containsExactlyInAnyOrderElementsOf(authorities);
    assertThat(
            loaded.getAuthentication().getAuthorities().stream()
                .filter(FactorGrantedAuthority.class::isInstance)
                .map(FactorGrantedAuthority.class::cast)
                .map(FactorGrantedAuthority::getIssuedAt)
                .collect(Collectors.toSet()))
        .isEqualTo(Set.of(passwordAt, passkeyAt));
  }

  /** The authentication created by a passkey login survives a round trip. */
  @Test
  @DisplayName("speichert eine Passkey-Anmeldung im Sicherheitskontext")
  void roundTripsWebAuthnAuthentication() {
    PublicKeyCredentialUserEntity user = userEntity();
    WebAuthnAuthentication authentication =
        new WebAuthnAuthentication(
            user,
            List.of(
                FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.WEBAUTHN_AUTHORITY)
                    .issuedAt(Instant.parse("2026-11-29T08:00:30Z"))
                    .build()));
    SecurityContext context = new SecurityContextImpl(authentication);

    SecurityContext loaded = roundTrip("SPRING_SECURITY_CONTEXT", context);

    assertThat(loaded.getAuthentication()).isInstanceOf(WebAuthnAuthentication.class);
    assertThat(loaded.getAuthentication().getPrincipal()).isEqualTo(user);
    assertThat(List.<GrantedAuthority>copyOf(loaded.getAuthentication().getAuthorities()))
        .containsExactlyElementsOf(authentication.getAuthorities());
  }

  /**
   * Finding: Spring Security's request options of a passkey login cannot be written to a JSON
   * session, because their serializer does not support type information.
   */
  @Test
  @DisplayName("Befund: Anfrageoptionen der Passkey-Anmeldung nicht als JSON speicherbar")
  void cannotStorePasskeyRequestOptions() {
    PublicKeyCredentialRequestOptions options =
        PublicKeyCredentialRequestOptions.builder()
            .challenge(Bytes.random())
            .rpId("localhost")
            .timeout(Duration.ofMinutes(5))
            .userVerification(UserVerificationRequirement.REQUIRED)
            .build();
    MongoSession session = repository.createSession();
    session.setAttribute("PASSKEY_REQUEST", options);

    assertThatThrownBy(() -> repository.save(session))
        .isInstanceOf(IllegalStateException.class)
        .hasRootCauseInstanceOf(InvalidDefinitionException.class);
  }

  /**
   * Finding: Spring Security's creation options of a passkey registration are written, but cannot
   * be read again, so the session is lost.
   */
  @Test
  @DisplayName("Befund: Registrierungsoptionen eines Passkeys nicht aus JSON lesbar")
  void cannotLoadPasskeyCreationOptions() {
    PublicKeyCredentialCreationOptions options =
        PublicKeyCredentialCreationOptions.builder()
            .rp(PublicKeyCredentialRpEntity.builder().id("localhost").name("VERA next").build())
            .user(userEntity())
            .challenge(Bytes.random())
            .pubKeyCredParams(
                PublicKeyCredentialParameters.ES256, PublicKeyCredentialParameters.RS256)
            .timeout(Duration.ofMinutes(5))
            .authenticatorSelection(
                AuthenticatorSelectionCriteria.builder()
                    .residentKey(ResidentKeyRequirement.REQUIRED)
                    .userVerification(UserVerificationRequirement.REQUIRED)
                    .build())
            .build();
    MongoSession session = repository.createSession();
    session.setAttribute("PASSKEY_CREATION", options);
    repository.save(session);

    assertThat(repository.findById(session.getId())).isNull();
  }

  /** A session inactive for longer than 15 minutes is no longer found (FR-004). */
  @Test
  @DisplayName("Sitzung endet nach 15 Minuten Inaktivität")
  void expiresAfterInactivity() {
    MongoSession active = repository.createSession();
    active.setLastAccessedTime(Instant.now().minus(INACTIVITY).plus(Duration.ofMinutes(1)));
    repository.save(active);
    MongoSession inactive = repository.createSession();
    inactive.setLastAccessedTime(Instant.now().minus(INACTIVITY).minus(Duration.ofMinutes(1)));
    repository.save(inactive);

    assertThat(active.getMaxInactiveInterval()).isEqualTo(INACTIVITY);
    assertThat(repository.findById(active.getId())).isNotNull();
    assertThat(repository.findById(inactive.getId())).isNull();
  }

  /** Expired sessions are removed by the server through a TTL index. */
  @Test
  @DisplayName("abgelaufene Sitzungen löscht die Datenbank über einen TTL-Index")
  void removesExpiredSessionsByTtlIndex() {
    repository.save(repository.createSession());

    List<Document> ttlIndexes = new ArrayList<>();
    mongo
        .getCollection(COLLECTION)
        .listIndexes()
        .forEach(index -> {
          if (index.containsKey("expireAfterSeconds")) {
            ttlIndexes.add(index);
          }
        });

    assertThat(ttlIndexes).isNotEmpty();
  }

  /**
   * After a login step the old session ID is invalid and the attributes move to the new one
   * (session fixation, ASVS 7.2.4). The library alone keeps the old document; {@link
   * RotatingMongoSessionRepository} removes it.
   */
  @Test
  @DisplayName("neue Sitzungs-ID nach einem Anmeldeschritt, alte ungültig")
  void changesSessionIdAndInvalidatesOldId() {
    MongoSession session = repository.createSession();
    session.setAttribute("step", "PASSWORD_ACCEPTED");
    repository.save(session);
    String oldId = session.getId();

    String newId = session.changeSessionId();
    repository.save(session);

    assertThat(newId).isNotEqualTo(oldId);
    assertThat(repository.findById(oldId)).isNull();
    assertThat(mongo.getCollection(COLLECTION).countDocuments(new Document("_id", oldId))).isZero();
    MongoSession loaded = repository.findById(newId);
    assertThat(loaded).isNotNull();
    assertThat(loaded.<String>getAttribute("step")).isEqualTo("PASSWORD_ACCEPTED");
  }

  /** Session IDs carry 256 bits of randomness instead of a UUID (research R3, ASVS 11.5.1). */
  @Test
  @DisplayName("Sitzungs-IDs haben 256 Bit Zufall")
  void usesSessionIdsWith256Bits() {
    MongoSession first = repository.createSession();
    MongoSession second = repository.createSession();
    String firstId = first.getId();
    String changed = first.changeSessionId();

    for (String id : List.of(firstId, changed, second.getId())) {
      assertThat(Base64.getUrlDecoder().decode(id)).hasSize(SpikeSessionIdGenerator.BYTES);
    }
    assertThat(Set.of(firstId, changed, second.getId())).hasSize(3);
  }

  /** The session filter of Spring Session works in the Boot 4.2 servlet stack. */
  @Test
  @DisplayName("Sitzung über die HTTP-Filterkette mit gehärtetem Cookie")
  void worksThroughHttpFilter() throws Exception {
    MvcResult first = mvc.perform(get("/spike/remember")).andExpect(status().isOk()).andReturn();
    Cookie cookie = first.getResponse().getCookie("SESSION");
    assertThat(cookie).isNotNull();
    assertThat(first.getResponse().getHeader("Set-Cookie"))
        .contains("HttpOnly")
        .contains("Secure")
        .contains("SameSite=Strict");

    mvc.perform(get("/spike/recall").cookie(cookie))
        .andExpect(status().isOk())
        .andExpect(content().string("remembered"));
  }

  /**
   * Saves a session with one attribute and loads it again from the database.
   *
   * @param name attribute name
   * @param value attribute value
   * @param <T> type of the value
   * @return the attribute of the loaded session
   */
  private <T> T roundTrip(String name, T value) {
    MongoSession session = repository.createSession();
    session.setAttribute(name, value);
    repository.save(session);
    MongoSession loaded = repository.findById(session.getId());
    assertThat(loaded).isNotNull();
    T attribute = loaded.getAttribute(name);
    assertThat(attribute).isNotNull();
    return attribute;
  }

  /**
   * Builds the WebAuthn user entity of a trusted person.
   *
   * @return the user entity
   */
  private static PublicKeyCredentialUserEntity userEntity() {
    return ImmutablePublicKeyCredentialUserEntity.builder()
        .id(Bytes.random())
        .name("vertrauensperson.a")
        .displayName("vertrauensperson.a")
        .build();
  }

  /** Minimal application with the session configuration under test. */
  @SpringBootConfiguration
  @EnableAutoConfiguration
  @EnableSpringHttpSession
  static class SpikeApplication {

    /**
     * Session repository on MongoDB with JSON documents, 15 minutes of inactivity and 256-bit IDs.
     *
     * @param mongo database access of the application user
     * @return the repository
     */
    @Bean
    RotatingMongoSessionRepository sessionRepository(MongoTemplate mongo) {
      RotatingMongoSessionRepository repository = new RotatingMongoSessionRepository(mongo);
      repository.setCollectionName(COLLECTION);
      repository.setDefaultMaxInactiveInterval(INACTIVITY);
      repository.setMongoSessionConverter(sessionConverter());
      repository.setSessionIdGenerator(new SpikeSessionIdGenerator());
      return repository;
    }

    /**
     * Session cookie as production needs it: not readable by scripts, only over TLS, not sent with
     * requests from other sites.
     *
     * @return the cookie serializer
     */
    @Bean
    DefaultCookieSerializer cookieSerializer() {
      DefaultCookieSerializer serializer = new DefaultCookieSerializer();
      serializer.setCookieName("SESSION");
      serializer.setUseHttpOnlyCookie(true);
      serializer.setUseSecureCookie(true);
      serializer.setSameSite("Strict");
      return serializer;
    }

    /**
     * Lets the spike endpoints through without login.
     *
     * @param http security builder
     * @return the filter chain
     * @throws Exception if the chain cannot be built
     */
    @Bean
    SecurityFilterChain spikeSecurity(HttpSecurity http) throws Exception {
      return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll()).build();
    }

    /**
     * Endpoints that write and read a session attribute.
     *
     * @return the controller
     */
    @Bean
    SpikeController spikeController() {
      return new SpikeController();
    }

    /**
     * JSON session converter with the security modules plus the WebAuthn module, whose types Spring
     * Security does not register by default.
     *
     * @return the converter
     */
    static JacksonMongoSessionConverter sessionConverter() {
      BasicPolymorphicTypeValidator.Builder allowed = BasicPolymorphicTypeValidator.builder();
      WebauthnJacksonModule webauthn = new WebauthnJacksonModule();
      webauthn.configurePolymorphicTypeValidator(allowed);
      allowed
          .allowIfSubType(PublicKeyCredentialRequestOptions.class)
          .allowIfSubType(PublicKeyCredentialCreationOptions.class);
      List<JacksonModule> modules =
          new ArrayList<>(
              SecurityJacksonModules.getModules(SpikeApplication.class.getClassLoader(), allowed));
      modules.add(webauthn);
      return new JacksonMongoSessionConverter(modules);
    }
  }

  /**
   * Session repository that removes the document of the previous ID when the ID changed, which
   * {@link MongoIndexedSessionRepository} 4.0.0 does not do. The previous ID is remembered in a
   * string attribute, so no state is kept outside the session.
   */
  static final class RotatingMongoSessionRepository extends MongoIndexedSessionRepository {

    /** Attribute with the ID under which the session was last saved. */
    static final String SAVED_ID = "vera.savedSessionId";

    /**
     * Creates the repository.
     *
     * @param mongo database access
     */
    RotatingMongoSessionRepository(MongoTemplate mongo) {
      super(mongo);
    }

    /**
     * Saves the session and removes the document of its previous ID.
     *
     * @param session the session to save
     */
    @Override
    public void save(MongoSession session) {
      String savedId = session.getAttribute(SAVED_ID);
      session.setAttribute(SAVED_ID, session.getId());
      super.save(session);
      if (savedId != null && !savedId.equals(session.getId())) {
        deleteById(savedId);
      }
    }
  }

  /** Writes and reads one session attribute over HTTP. */
  @RestController
  static class SpikeController {

    /**
     * Stores a value in the session.
     *
     * @param session the HTTP session
     * @return confirmation text
     */
    @GetMapping("/spike/remember")
    String remember(HttpSession session) {
      session.setAttribute("spike", "remembered");
      return "ok";
    }

    /**
     * Reads the stored value.
     *
     * @param session the HTTP session
     * @return the stored value
     */
    @GetMapping("/spike/recall")
    String recall(HttpSession session) {
      return String.valueOf(session.getAttribute("spike"));
    }
  }

  /** Session ID generator with 32 random bytes, Base64url without padding. */
  static final class SpikeSessionIdGenerator implements SessionIdGenerator {

    /** 32 bytes are 256 bits. */
    static final int BYTES = 32;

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
