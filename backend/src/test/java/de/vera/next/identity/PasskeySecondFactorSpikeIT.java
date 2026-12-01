package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import de.vera.next.identity.SessionStoreSpikeIT.RotatingMongoSessionRepository;
import de.vera.next.identity.SessionStoreSpikeIT.SpikeSessionIdGenerator;
import de.vera.next.support.MongoTestSupport;
import de.vera.next.support.SoftwarePasskey;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.authorization.EnableMultiFactorAuthentication;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.webauthn.api.AttestationConveyancePreference;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.Bytes;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInput;
import org.springframework.security.web.webauthn.api.ImmutableAuthenticationExtensionsClientInputs;
import org.springframework.security.web.webauthn.api.ImmutablePublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialCreationOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialDescriptor;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialParameters;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRequestOptions;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialType;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialUserEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.authentication.PublicKeyCredentialRequestOptionsFilter;
import org.springframework.security.web.webauthn.authentication.PublicKeyCredentialRequestOptionsRepository;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationFilter;
import org.springframework.security.web.webauthn.management.MapPublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.MapUserCredentialRepository;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;
import org.springframework.security.web.webauthn.registration.PublicKeyCredentialCreationOptionsRepository;
import org.springframework.session.config.annotation.web.http.EnableSpringHttpSession;
import org.springframework.session.web.http.DefaultCookieSerializer;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Risk test for the passkey as second factor (tasks.md T014, research R5).
 *
 * <p>Proves with Spring Security 7.2, its multi-factor support and real WebAuthn ceremonies of a
 * software authenticator (sessions in MongoDB as decided in T013):
 *
 * <ul>
 *   <li>neither the password alone nor the passkey alone grants access (FR-001);
 *   <li>password plus the own passkey grants access;
 *   <li>a foreign passkey after the own password grants no access;
 *   <li>a passkey can be registered only during the initial setup (password accepted, no passkey
 *       yet) or with both factors (FR-005, FR-050, FR-051);
 *   <li>user verification (PIN or biometrics) is required.
 * </ul>
 *
 * <p>Findings that shape the production configuration (docs/adr/0004): the default creation options
 * endpoint only checks for any login and runs before the authorization rules, so it gets a guard
 * filter; the ceremony state is kept as JSON text in the session ({@link
 * SessionPasskeyCeremonies}), because Spring Security's option objects cannot be stored in a JSON
 * session; user verification has to be switched from "preferred" to "required".
 */
@SpringBootTest(classes = PasskeySecondFactorSpikeIT.SpikeApplication.class)
@AutoConfigureMockMvc
class PasskeySecondFactorSpikeIT {

  /** Origin of the application as seen by the browser in MockMvc. */
  static final String ORIGIN = "http://localhost";

  /** Relying party ID; passkeys are bound to it. */
  static final String RP_ID = "localhost";

  private static final String PASSWORD = "ein langes Testpasswort ohne Bedeutung";
  private static final String PROTECTED = "/api/spike";
  private static final ObjectMapper JSON = JsonMapper.builder().build();

  @Autowired private MockMvc mvc;

  @Autowired private InMemoryUserDetailsManager users;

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

  /** The password alone gives no access to protected functions. */
  @Test
  @DisplayName("Passwort allein gewährt keinen Zugriff")
  void passwordAloneGrantsNoAccess() throws Exception {
    Browser browser = new Browser(newUser());
    browser.loginWithPassword();

    assertThat(browser.status(get(PROTECTED))).isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  /** Password plus own passkey grants access, also after the ceremony state went to MongoDB. */
  @Test
  @DisplayName("Passwort und eigener Passkey gewähren Zugriff")
  void passwordAndOwnPasskeyGrantAccess() throws Exception {
    Browser browser = new Browser(newUser());
    SoftwarePasskey device = new SoftwarePasskey(ORIGIN);
    browser.loginWithPassword();
    browser.registerPasskey(device);

    assertThat(browser.loginWithPasskey(device, true, false)).isEqualTo(HttpStatus.OK.value());
    assertThat(browser.status(get(PROTECTED))).isEqualTo(HttpStatus.OK.value());
  }

  /** The passkey alone, without the password before, gives no access. */
  @Test
  @DisplayName("Passkey allein gewährt keinen Zugriff")
  void passkeyAloneGrantsNoAccess() throws Exception {
    String user = newUser();
    SoftwarePasskey device = new SoftwarePasskey(ORIGIN);
    Browser setup = new Browser(user);
    setup.loginWithPassword();
    setup.registerPasskey(device);

    Browser fresh = new Browser(user);
    int login = fresh.loginWithPasskey(device, true, true);

    assertThat(login).isEqualTo(HttpStatus.OK.value());
    assertThat(fresh.status(get(PROTECTED))).isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  /** The own password followed by somebody else's passkey gives access to neither account. */
  @Test
  @DisplayName("fremder Passkey nach eigenem Passwort gewährt keinen Zugriff")
  void foreignPasskeyAfterOwnPasswordGrantsNoAccess() throws Exception {
    String victim = newUser();
    String attacker = newUser();
    SoftwarePasskey victimDevice = new SoftwarePasskey(ORIGIN);
    SoftwarePasskey attackerDevice = new SoftwarePasskey(ORIGIN);
    Browser victimSetup = new Browser(victim);
    victimSetup.loginWithPassword();
    victimSetup.registerPasskey(victimDevice);
    Browser attackerSetup = new Browser(attacker);
    attackerSetup.loginWithPassword();
    attackerSetup.registerPasskey(attackerDevice);

    Browser browser = new Browser(victim);
    browser.loginWithPassword();
    browser.loginWithPasskey(attackerDevice, true, true);

    assertThat(browser.status(get(PROTECTED))).isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  /** With the password alone no further passkey can be registered once one exists. */
  @Test
  @DisplayName("Registrierung mit Passwort allein abgewiesen, wenn schon ein Passkey besteht")
  void registrationWithPasswordOnlyRejectedOnceAPasskeyExists() throws Exception {
    String user = newUser();
    Browser setup = new Browser(user);
    setup.loginWithPassword();
    setup.registerPasskey(new SoftwarePasskey(ORIGIN));

    Browser attacker = new Browser(user);
    attacker.loginWithPassword();

    assertThat(attacker.status(post("/webauthn/register/options").with(csrf())))
        .isEqualTo(HttpStatus.FORBIDDEN.value());
    assertThat(
            attacker.status(
                post("/webauthn/register")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"publicKey\":{}}")))
        .isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  /** With both factors a further passkey can be registered. */
  @Test
  @DisplayName("Registrierung mit beiden Faktoren erlaubt")
  void registrationWithBothFactorsAllowed() throws Exception {
    Browser browser = new Browser(newUser());
    SoftwarePasskey first = new SoftwarePasskey(ORIGIN);
    browser.loginWithPassword();
    browser.registerPasskey(first);
    browser.loginWithPasskey(first, true, false);

    browser.registerPasskey(new SoftwarePasskey(ORIGIN));
  }

  /** Without user verification on the authenticator the passkey login is rejected. */
  @Test
  @DisplayName("Passkey ohne Benutzerprüfung (PIN, Biometrie) abgewiesen")
  void passkeyWithoutUserVerificationRejected() throws Exception {
    Browser browser = new Browser(newUser());
    SoftwarePasskey device = new SoftwarePasskey(ORIGIN);
    browser.loginWithPassword();
    browser.registerPasskey(device);

    assertThat(browser.loginWithPasskey(device, false, false))
        .isEqualTo(HttpStatus.UNAUTHORIZED.value());
    assertThat(browser.status(get(PROTECTED))).isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  /**
   * Creates a new account with the test password.
   *
   * @return its user name
   */
  private String newUser() {
    String name = "vp-" + UUID.randomUUID();
    users.createUser(
        User.withUsername(name).password("{noop}" + PASSWORD).roles("TRUSTED_PERSON").build());
    return name;
  }

  /** One browser with its own session cookie for one user. */
  private final class Browser {

    private final String user;
    private @Nullable Cookie session;

    /**
     * Creates a browser without session.
     *
     * @param user the user name this browser types in
     */
    Browser(String user) {
      this.user = user;
    }

    /**
     * Logs in with the password and expects success.
     *
     * @throws Exception if the request fails
     */
    void loginWithPassword() throws Exception {
      MvcResult result =
          perform(post("/login").with(csrf()).param("username", user).param("password", PASSWORD));
      assertThat(result.getResponse().getStatus()).isEqualTo(HttpStatus.NO_CONTENT.value());
    }

    /**
     * Registers a passkey of the device and expects success.
     *
     * @param device the authenticator
     * @throws Exception if a request fails
     */
    void registerPasskey(SoftwarePasskey device) throws Exception {
      MvcResult options = perform(post("/webauthn/register/options").with(csrf()));
      assertThat(options.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
      String body = device.register(options.getResponse().getContentAsString(), "Testgerät");
      MvcResult registration =
          perform(
              post("/webauthn/register")
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(body));
      assertThat(registration.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    /**
     * Runs the passkey login ceremony.
     *
     * @param device the authenticator
     * @param userVerified whether the authenticator performs user verification
     * @param ignoreAllowedCredentials true signs even if the server offered other credentials, as
     *     an attacker with a modified browser would
     * @return the HTTP status of the login request
     * @throws Exception if a request fails
     */
    int loginWithPasskey(
        SoftwarePasskey device, boolean userVerified, boolean ignoreAllowedCredentials)
        throws Exception {
      MvcResult options = perform(post("/webauthn/authenticate/options").with(csrf()));
      assertThat(options.getResponse().getStatus()).isEqualTo(HttpStatus.OK.value());
      String optionsJson = options.getResponse().getContentAsString();
      if (ignoreAllowedCredentials) {
        ObjectNode modified = (ObjectNode) JSON.readTree(optionsJson);
        modified.remove("allowCredentials");
        optionsJson = JSON.writeValueAsString(modified);
      }
      String body = device.authenticate(optionsJson, userVerified);
      return perform(
              post("/login/webauthn")
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(body))
          .getResponse()
          .getStatus();
    }

    /**
     * Sends a request and returns only its status.
     *
     * @param request the request
     * @return the HTTP status
     * @throws Exception if the request fails
     */
    int status(MockHttpServletRequestBuilder request) throws Exception {
      return perform(request).getResponse().getStatus();
    }

    /**
     * Sends a request with the current session cookie and keeps a new one if the server sets it.
     *
     * @param request the request
     * @return the result
     * @throws Exception if the request fails
     */
    MvcResult perform(MockHttpServletRequestBuilder request) throws Exception {
      if (session != null) {
        request.cookie(session);
      }
      MvcResult result = mvc.perform(request).andReturn();
      Cookie renewed = result.getResponse().getCookie("SESSION");
      if (renewed != null) {
        session = renewed;
      }
      return result;
    }
  }

  /** Minimal application with password login, passkeys and multi-factor rules. */
  @SpringBootConfiguration
  @EnableAutoConfiguration
  @EnableSpringHttpSession
  @EnableMultiFactorAuthentication(
      authorities = {
        FactorGrantedAuthority.PASSWORD_AUTHORITY,
        FactorGrantedAuthority.WEBAUTHN_AUTHORITY
      })
  static class SpikeApplication {

    /**
     * Sessions in MongoDB as decided in T013.
     *
     * @param mongo database access of the application user
     * @return the repository
     */
    @Bean
    RotatingMongoSessionRepository sessionRepository(MongoTemplate mongo) {
      RotatingMongoSessionRepository repository = new RotatingMongoSessionRepository(mongo);
      repository.setCollectionName("sessions");
      repository.setDefaultMaxInactiveInterval(Duration.ofMinutes(15));
      repository.setMongoSessionConverter(SessionStoreSpikeIT.SpikeApplication.sessionConverter());
      repository.setSessionIdGenerator(new SpikeSessionIdGenerator());
      return repository;
    }

    /**
     * Session cookie with the name the test browser expects.
     *
     * @return the cookie serializer
     */
    @Bean
    DefaultCookieSerializer cookieSerializer() {
      DefaultCookieSerializer serializer = new DefaultCookieSerializer();
      serializer.setCookieName("SESSION");
      serializer.setSameSite("Strict");
      return serializer;
    }

    /**
     * Accounts of the test, created per test case.
     *
     * @return the user store
     */
    @Bean
    InMemoryUserDetailsManager users() {
      return new InMemoryUserDetailsManager();
    }

    /**
     * WebAuthn user entities (in-memory for the risk test; MongoDB in tasks.md T053).
     *
     * @return the repository
     */
    @Bean
    MapPublicKeyCredentialUserEntityRepository userEntities() {
      return new MapPublicKeyCredentialUserEntityRepository();
    }

    /**
     * Registered passkeys (in-memory for the risk test; MongoDB in tasks.md T053).
     *
     * @return the repository
     */
    @Bean
    MapUserCredentialRepository userCredentials() {
      return new MapUserCredentialRepository();
    }

    /**
     * Relying party with user verification required instead of the library default "preferred".
     *
     * @param userEntities WebAuthn user entities
     * @param userCredentials registered passkeys
     * @return the relying party operations
     */
    @Bean
    WebAuthnRelyingPartyOperations relyingParty(
        PublicKeyCredentialUserEntityRepository userEntities,
        UserCredentialRepository userCredentials) {
      Webauthn4JRelyingPartyOperations operations =
          new Webauthn4JRelyingPartyOperations(
              userEntities,
              userCredentials,
              PublicKeyCredentialRpEntity.builder().id(RP_ID).name("VERA next").build(),
              Set.of(ORIGIN));
      operations.setCustomizeRequestOptions(
          options -> options.userVerification(UserVerificationRequirement.REQUIRED));
      operations.setCustomizeCreationOptions(options ->
          options.authenticatorSelection(
              AuthenticatorSelectionCriteria.builder()
                  .residentKey(ResidentKeyRequirement.REQUIRED)
                  .userVerification(UserVerificationRequirement.REQUIRED)
                  .build()));
      return operations;
    }

    /**
     * Filter chain: password login, passkey login, both factors for protected functions.
     *
     * @param http security builder
     * @param userEntities WebAuthn user entities
     * @param userCredentials registered passkeys
     * @return the filter chain
     * @throws Exception if the chain cannot be built
     */
    @Bean
    SecurityFilterChain spikeSecurity(
        HttpSecurity http,
        PublicKeyCredentialUserEntityRepository userEntities,
        UserCredentialRepository userCredentials)
        throws Exception {
      PasskeyRegistrationRule registration =
          new PasskeyRegistrationRule(userEntities, userCredentials);
      SessionPasskeyCeremonies ceremonies = new SessionPasskeyCeremonies();
      http.authorizeHttpRequests(requests ->
              requests
                  .requestMatchers(HttpMethod.POST, "/webauthn/register/options")
                  .access(registration)
                  .requestMatchers(HttpMethod.POST, "/webauthn/register")
                  .access(registration)
                  .requestMatchers("/login", "/login/webauthn", "/webauthn/authenticate/options")
                  .permitAll()
                  .anyRequest()
                  .authenticated())
          .formLogin(form ->
              form.successHandler((request, response, authentication) ->
                      response.setStatus(HttpStatus.NO_CONTENT.value()))
                  .failureHandler((request, response, exception) ->
                      response.setStatus(HttpStatus.UNAUTHORIZED.value())))
          .webAuthn(passkeys ->
              passkeys
                  .rpId(RP_ID)
                  .allowedOrigins(ORIGIN)
                  .disableDefaultRegistrationPage(true)
                  .creationOptionsRepository(ceremonies.creation()))
          .exceptionHandling(errors ->
              errors
                  .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                  .accessDeniedHandler((request, response, denied) ->
                      response.setStatus(HttpStatus.FORBIDDEN.value())))
          .addFilterBefore(
              new RegistrationOptionsGuard(registration), AnonymousAuthenticationFilter.class);
      DefaultSecurityFilterChain chain = http.build();
      for (jakarta.servlet.Filter filter : chain.getFilters()) {
        if (filter instanceof PublicKeyCredentialRequestOptionsFilter optionsFilter) {
          optionsFilter.setRequestOptionsRepository(ceremonies.request());
        }
        if (filter instanceof WebAuthnAuthenticationFilter loginFilter) {
          loginFilter.setRequestOptionsRepository(ceremonies.request());
        }
      }
      return chain;
    }

    /**
     * A protected endpoint.
     *
     * @return the controller
     */
    @Bean
    ProtectedController protectedController() {
      return new ProtectedController();
    }
  }

  /** An endpoint that needs both factors. */
  @RestController
  static class ProtectedController {

    /**
     * Returns a fixed text.
     *
     * @return the text
     */
    @GetMapping(PROTECTED)
    String secret() {
      return "geschützt";
    }
  }

  /**
   * A passkey may be registered with the password factor only while the account has no passkey
   * (initial setup, FR-005), otherwise only with both factors (FR-050, FR-051; the 5-minute limit
   * of FR-051 follows in tasks.md T093).
   */
  static final class PasskeyRegistrationRule
      implements AuthorizationManager<RequestAuthorizationContext> {

    private final PublicKeyCredentialUserEntityRepository userEntities;
    private final UserCredentialRepository userCredentials;

    /**
     * Creates the rule.
     *
     * @param userEntities WebAuthn user entities
     * @param userCredentials registered passkeys
     */
    PasskeyRegistrationRule(
        PublicKeyCredentialUserEntityRepository userEntities,
        UserCredentialRepository userCredentials) {
      this.userEntities = userEntities;
      this.userCredentials = userCredentials;
    }

    /**
     * Decides for the current request.
     *
     * @param authentication supplier of the current authentication
     * @param context the request
     * @return the decision
     */
    @Override
    public AuthorizationDecision authorize(
        java.util.function.Supplier<? extends @Nullable Authentication> authentication,
        RequestAuthorizationContext context) {
      return new AuthorizationDecision(allows(authentication.get()));
    }

    /**
     * Applies the rule to an authentication.
     *
     * @param authentication the current authentication, possibly absent
     * @return true if a passkey may be registered
     */
    boolean allows(@Nullable Authentication authentication) {
      if (authentication == null
          || !authentication.isAuthenticated()
          || authentication instanceof AnonymousAuthenticationToken) {
        return false;
      }
      Set<String> factors =
          authentication.getAuthorities().stream()
              .map(GrantedAuthority::getAuthority)
              .collect(Collectors.toSet());
      if (!factors.contains(FactorGrantedAuthority.PASSWORD_AUTHORITY)) {
        return false;
      }
      if (factors.contains(FactorGrantedAuthority.WEBAUTHN_AUTHORITY)) {
        return true;
      }
      PublicKeyCredentialUserEntity entity = userEntities.findByUsername(authentication.getName());
      return entity == null || userCredentials.findByUserId(entity.getId()).isEmpty();
    }
  }

  /**
   * Applies {@link PasskeyRegistrationRule} to the creation options endpoint, which Spring Security
   * serves before the authorization rules with only a login check.
   */
  static final class RegistrationOptionsGuard extends OncePerRequestFilter {

    private static final RequestMatcher OPTIONS =
        PathPatternRequestMatcher.withDefaults()
            .matcher(HttpMethod.POST, "/webauthn/register/options");

    private final PasskeyRegistrationRule rule;

    /**
     * Creates the guard.
     *
     * @param rule the registration rule
     */
    RegistrationOptionsGuard(PasskeyRegistrationRule rule) {
      this.rule = rule;
    }

    /**
     * Rejects the request with 403 if the rule does not allow a registration.
     *
     * @param request the request
     * @param response the response
     * @param chain the remaining filters
     * @throws ServletException if a later filter fails
     * @throws IOException if writing fails
     */
    @Override
    protected void doFilterInternal(
        HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
      if (OPTIONS.matches(request)
          && !rule.allows(SecurityContextHolder.getContext().getAuthentication())) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        return;
      }
      chain.doFilter(request, response);
    }
  }

  /**
   * Keeps the state of a passkey ceremony (challenge and parameters) between the two requests as
   * JSON text in the session, because Spring Security's option objects cannot be stored in a JSON
   * session (finding of T013).
   */
  static final class SessionPasskeyCeremonies {

    private static final String REQUEST = "vera.passkey.request";
    private static final String CREATION = "vera.passkey.creation";
    private static final List<PublicKeyCredentialParameters> KNOWN_PARAMETERS =
        List.of(
            PublicKeyCredentialParameters.EdDSA,
            PublicKeyCredentialParameters.ES256,
            PublicKeyCredentialParameters.ES384,
            PublicKeyCredentialParameters.ES512,
            PublicKeyCredentialParameters.RS256,
            PublicKeyCredentialParameters.RS384,
            PublicKeyCredentialParameters.RS512);
    private static final List<UserVerificationRequirement> VERIFICATIONS =
        List.of(
            UserVerificationRequirement.REQUIRED,
            UserVerificationRequirement.PREFERRED,
            UserVerificationRequirement.DISCOURAGED);

    /**
     * Repository for the login ceremony.
     *
     * @return the repository
     */
    PublicKeyCredentialRequestOptionsRepository request() {
      return new PublicKeyCredentialRequestOptionsRepository() {
        @Override
        public void save(
            HttpServletRequest request,
            HttpServletResponse response,
            @Nullable PublicKeyCredentialRequestOptions options) {
          store(request, REQUEST, options == null ? null : requestJson(options));
        }

        @Override
        public @Nullable PublicKeyCredentialRequestOptions load(HttpServletRequest request) {
          String json = read(request, REQUEST);
          return json == null ? null : requestOptions(JSON.readTree(json));
        }
      };
    }

    /**
     * Repository for the registration ceremony.
     *
     * @return the repository
     */
    PublicKeyCredentialCreationOptionsRepository creation() {
      return new PublicKeyCredentialCreationOptionsRepository() {
        @Override
        public void save(
            HttpServletRequest request,
            HttpServletResponse response,
            @Nullable PublicKeyCredentialCreationOptions options) {
          store(request, CREATION, options == null ? null : creationJson(options));
        }

        @Override
        public @Nullable PublicKeyCredentialCreationOptions load(HttpServletRequest request) {
          String json = read(request, CREATION);
          return json == null ? null : creationOptions(JSON.readTree(json));
        }
      };
    }

    /**
     * Stores or removes a text attribute of the session.
     *
     * @param request the request
     * @param name attribute name
     * @param json the value, or null to remove it
     */
    private static void store(HttpServletRequest request, String name, @Nullable String json) {
      if (json == null) {
        if (request.getSession(false) != null) {
          request.getSession().removeAttribute(name);
        }
        return;
      }
      request.getSession().setAttribute(name, json);
    }

    /**
     * Reads a text attribute of the session.
     *
     * @param request the request
     * @param name attribute name
     * @return the value, or null if absent
     */
    private static @Nullable String read(HttpServletRequest request, String name) {
      return request.getSession(false) == null
          ? null
          : (String) request.getSession().getAttribute(name);
    }

    /**
     * Writes the fields of request options that the verification needs.
     *
     * @param options the options
     * @return JSON text
     */
    private static String requestJson(PublicKeyCredentialRequestOptions options) {
      ObjectNode node = JSON.createObjectNode();
      node.put("challenge", options.getChallenge().toBase64UrlString());
      node.put("rpId", options.getRpId());
      node.put("timeout", options.getTimeout().toMillis());
      node.put("userVerification", options.getUserVerification().getValue());
      var allowed = node.putArray("allowCredentials");
      options.getAllowCredentials().forEach(d -> allowed.add(d.getId().toBase64UrlString()));
      return JSON.writeValueAsString(node);
    }

    /**
     * Rebuilds request options.
     *
     * @param node the stored JSON
     * @return the options
     */
    private static PublicKeyCredentialRequestOptions requestOptions(JsonNode node) {
      return PublicKeyCredentialRequestOptions.builder()
          .challenge(Bytes.fromBase64(node.path("challenge").asString()))
          .rpId(node.path("rpId").asString())
          .timeout(Duration.ofMillis(node.path("timeout").asLong()))
          .userVerification(verification(node.path("userVerification").asString()))
          .allowCredentials(descriptors(node.path("allowCredentials")))
          .build();
    }

    /**
     * Writes the fields of creation options that the verification needs.
     *
     * @param options the options
     * @return JSON text
     */
    private static String creationJson(PublicKeyCredentialCreationOptions options) {
      ObjectNode node = JSON.createObjectNode();
      node.put("rpId", options.getRp().getId());
      node.put("rpName", options.getRp().getName());
      node.put("userId", options.getUser().getId().toBase64UrlString());
      node.put("userName", options.getUser().getName());
      node.put("userDisplayName", options.getUser().getDisplayName());
      node.put("challenge", options.getChallenge().toBase64UrlString());
      node.put("timeout", options.getTimeout().toMillis());
      var algorithms = node.putArray("algorithms");
      options.getPubKeyCredParams().forEach(p -> algorithms.add(p.getAlg().getValue()));
      var excluded = node.putArray("excludeCredentials");
      options.getExcludeCredentials().forEach(d -> excluded.add(d.getId().toBase64UrlString()));
      node.put(
          "userVerification", options.getAuthenticatorSelection().getUserVerification().getValue());
      return JSON.writeValueAsString(node);
    }

    /**
     * Rebuilds creation options.
     *
     * @param node the stored JSON
     * @return the options
     */
    private static PublicKeyCredentialCreationOptions creationOptions(JsonNode node) {
      List<PublicKeyCredentialParameters> parameters = new ArrayList<>();
      for (JsonNode algorithm : node.path("algorithms")) {
        KNOWN_PARAMETERS.stream()
            .filter(p -> p.getAlg().getValue() == algorithm.asLong())
            .findFirst()
            .ifPresent(parameters::add);
      }
      return PublicKeyCredentialCreationOptions.builder()
          .rp(
              PublicKeyCredentialRpEntity.builder()
                  .id(node.path("rpId").asString())
                  .name(node.path("rpName").asString())
                  .build())
          .user(
              ImmutablePublicKeyCredentialUserEntity.builder()
                  .id(Bytes.fromBase64(node.path("userId").asString()))
                  .name(node.path("userName").asString())
                  .displayName(node.path("userDisplayName").asString())
                  .build())
          .challenge(Bytes.fromBase64(node.path("challenge").asString()))
          .pubKeyCredParams(parameters)
          .timeout(Duration.ofMillis(node.path("timeout").asLong()))
          .excludeCredentials(descriptors(node.path("excludeCredentials")))
          .authenticatorSelection(
              AuthenticatorSelectionCriteria.builder()
                  .residentKey(ResidentKeyRequirement.REQUIRED)
                  .userVerification(verification(node.path("userVerification").asString()))
                  .build())
          .attestation(AttestationConveyancePreference.NONE)
          .extensions(
              new ImmutableAuthenticationExtensionsClientInputs(
                  ImmutableAuthenticationExtensionsClientInput.credProps))
          .build();
    }

    /**
     * Reads credential descriptors.
     *
     * @param ids JSON array of Base64url IDs
     * @return the descriptors
     */
    private static List<PublicKeyCredentialDescriptor> descriptors(JsonNode ids) {
      List<PublicKeyCredentialDescriptor> descriptors = new ArrayList<>();
      for (JsonNode id : ids) {
        descriptors.add(
            PublicKeyCredentialDescriptor.builder()
                .type(PublicKeyCredentialType.PUBLIC_KEY)
                .id(Bytes.fromBase64(id.asString()))
                .build());
      }
      return descriptors;
    }

    /**
     * Maps the stored value of a user verification requirement back to its constant.
     *
     * @param value the stored value
     * @return the requirement
     */
    private static UserVerificationRequirement verification(String value) {
      return VERIFICATIONS.stream()
          .filter(v -> v.getValue().equals(value))
          .findFirst()
          .orElseThrow(() -> new IllegalStateException("Unknown user verification: " + value));
    }
  }
}
