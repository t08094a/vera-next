package de.vera.next.identity.internal;

import de.vera.next.audit.SecurityEventType;
import de.vera.next.identity.internal.webauthn.PasskeyRemoval;
import de.vera.next.identity.internal.webauthn.PasskeyStore;
import de.vera.next.identity.internal.webauthn.SessionPasskeyCeremonies;
import de.vera.next.shared.Authorities;
import jakarta.servlet.Filter;
import java.time.Clock;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.authorization.EnableMultiFactorAuthentication;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.DefaultSecurityFilterChain;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.webauthn.api.AuthenticatorSelectionCriteria;
import org.springframework.security.web.webauthn.api.PublicKeyCredentialRpEntity;
import org.springframework.security.web.webauthn.api.ResidentKeyRequirement;
import org.springframework.security.web.webauthn.api.UserVerificationRequirement;
import org.springframework.security.web.webauthn.authentication.PublicKeyCredentialRequestOptionsFilter;
import org.springframework.security.web.webauthn.authentication.WebAuthnAuthenticationFilter;
import org.springframework.security.web.webauthn.management.PublicKeyCredentialUserEntityRepository;
import org.springframework.security.web.webauthn.management.UserCredentialRepository;
import org.springframework.security.web.webauthn.management.WebAuthnRelyingPartyOperations;
import org.springframework.security.web.webauthn.management.Webauthn4JRelyingPartyOperations;

/**
 * Access rules of all HTTP requests (FR-001, FR-010, FR-042, contracts/modules.md, research R2, R5,
 * R17, docs/adr/0004).
 *
 * <p>Everything not explicitly allowed is denied. Each login endpoint is open only in its login
 * step; every other {@code /api/**} request needs role and both factors. Pages of the frontend and
 * its assets are open, they contain no data. Security headers come only from module {@code web}, so
 * Spring Security's header writers are off.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableMultiFactorAuthentication(
    authorities = {Authorities.PASSWORD_FACTOR, Authorities.PASSKEY_FACTOR})
class SecurityConfiguration {

  /** Steps of a complete login, approved or waiting for approval (002 FR-014). */
  static final Set<LoginStep> LOGGED_IN =
      EnumSet.of(LoginStep.AUTHENTICATED, LoginStep.AWAITING_APPROVAL);

  /** Frontend routes of contracts/ui.md (001, 002 and 003) and the built assets. */
  private static final String[] PAGES = {
    "/",
    "/index.html",
    "/assets/**",
    "/favicon.ico",
    "/anmelden",
    "/anmelden/**",
    "/erstanmeldung/**",
    "/mandate",
    "/mandate/**",
    "/konto",
    "/einstellungen",
    "/entwuerfe",
    "/vorschlaege",
    "/haeufige-fragen",
    "/fragen",
    "/fragen/**",
    "/konto-anlegen",
    "/konto-anlegen/**",
    "/freigabe-ausstehend",
    "/verwaltung",
    "/verwaltung/**",
    "/export",
    "/beitragseinzug",
    "/geschaeftsstelle",
    "/geschaeftsstelle/**",
    "/pruefung",
    "/zugang-zuruecksetzen",
    "/zugang-zuruecksetzen/**"
  };

  /**
   * Relying party of the passkeys with user verification required (docs/adr/0004, finding 5).
   *
   * @param properties the origin of the instance
   * @param userEntities WebAuthn user entities
   * @param credentials registered passkeys
   * @param passkeys the provisional passkeys of a reset
   * @param accounts the accounts
   * @return the relying party operations
   */
  @Bean
  WebAuthnRelyingPartyOperations relyingParty(
      IdentityProperties properties,
      PublicKeyCredentialUserEntityRepository userEntities,
      UserCredentialRepository credentials,
      PasskeyStore passkeys,
      AccountRepository accounts) {
    Webauthn4JRelyingPartyOperations operations =
        new Webauthn4JRelyingPartyOperations(
            userEntities,
            credentials,
            PublicKeyCredentialRpEntity.builder()
                .id(properties.relyingPartyId())
                .name("VERA next")
                .build(),
            Set.of(properties.origin()));
    operations.setCustomizeRequestOptions(
        options -> options.userVerification(UserVerificationRequirement.REQUIRED));
    operations.setCustomizeCreationOptions(options -> {
      options.authenticatorSelection(
          AuthenticatorSelectionCriteria.builder()
              .residentKey(ResidentKeyRequirement.REQUIRED)
              .userVerification(UserVerificationRequirement.REQUIRED)
              .build());
      // During a reset the old passkeys are replaced: only the new ones are excluded, so an
      // authenticator that still holds an old one can register (003 research R6).
      AccountPrincipal principal =
          LoginSteps.principal(SecurityContextHolder.getContext().getAuthentication());
      Account account = principal == null ? null : accounts.findById(principal.id());
      if (account != null && account.status() == AccountStatus.RESET_PENDING) {
        options.excludeCredentials(passkeys.pendingDescriptors(account.webAuthnUserHandle()));
      }
    });
    return operations;
  }

  /**
   * The filter chain.
   *
   * @param http security builder
   * @param properties the cookie and origin settings
   * @param steps the login steps
   * @param accounts the accounts
   * @param logins the login
   * @param handlers result handlers of the passkey step
   * @param ceremonies state of the passkey ceremonies
   * @param contexts storage of the security context
   * @param events security events
   * @param removal removal of own passkeys
   * @param clock time source
   * @return the chain
   * @throws Exception if the chain cannot be built
   */
  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      IdentityProperties properties,
      LoginSteps steps,
      AccountRepository accounts,
      LoginService logins,
      PasskeyLoginHandlers handlers,
      SessionPasskeyCeremonies ceremonies,
      SecurityContextRepository contexts,
      SecurityEvents events,
      PasskeyRemoval removal,
      Clock clock)
      throws Exception {
    http.securityContext(context -> context.securityContextRepository(contexts))
        .headers(headers -> headers.disable())
        .csrf(csrf -> csrf.spa().csrfTokenRepository(new CookieCsrfTokens(properties)))
        .requestCache(cache -> cache.disable())
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .logout(logout -> logout.disable())
        .sessionManagement(
            sessions -> sessions.sessionFixation(fixation -> fixation.changeSessionId()))
        .webAuthn(passkeys ->
            passkeys
                .rpName("VERA next")
                .rpId(properties.relyingPartyId())
                .allowedOrigins(properties.origin())
                .disableDefaultRegistrationPage(true)
                .creationOptionsRepository(ceremonies.creation()))
        .authorizeHttpRequests(requests ->
            requests
                .requestMatchers(HttpMethod.GET, "/api/auth/session")
                .permitAll()
                // 006 FR-008, FR-009: name and access contact of the organisation for everybody.
                .requestMatchers(HttpMethod.GET, "/api/organisation")
                .permitAll()
                // 022 FR-007: the program logo next to the name, for everybody; image only.
                .requestMatchers(HttpMethod.GET, "/api/organisation/logo")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/logout")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/registration/invitation")
                .access(steps(steps, LoginStep.ANONYMOUS))
                .requestMatchers(HttpMethod.POST, "/api/registration/password")
                .access(steps(steps, LoginStep.REGISTRATION_PASSWORD))
                .requestMatchers(HttpMethod.DELETE, "/api/registration")
                .access(
                    steps(steps, LoginStep.REGISTRATION_PASSWORD, LoginStep.REGISTRATION_PASSKEY))
                .requestMatchers(HttpMethod.POST, "/api/reset/code")
                .access(steps(steps, LoginStep.ANONYMOUS))
                .requestMatchers(HttpMethod.POST, "/api/reset/password")
                .access(steps(steps, LoginStep.RESET_PASSWORD))
                .requestMatchers(HttpMethod.DELETE, "/api/reset")
                .access(steps(steps, LoginStep.RESET_PASSWORD, LoginStep.RESET_PASSKEY))
                .requestMatchers(HttpMethod.POST, "/api/auth/initial-password")
                .access(steps(steps, LoginStep.PASSWORD_CHANGE))
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/recovery-codes",
                    "/api/auth/recovery-codes/acknowledge")
                .access(
                    steps(
                        steps,
                        LoginStep.PASSKEY_ENROLLMENT,
                        LoginStep.REGISTRATION_PASSKEY,
                        LoginStep.RESET_PASSKEY))
                .requestMatchers(
                    HttpMethod.POST, "/webauthn/register/options", "/webauthn/register")
                .access(enrollmentOrReauthenticated(steps, clock))
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/auth/recovery-code",
                    "/webauthn/authenticate/options",
                    "/login/webauthn")
                .access(secondFactorOrReauthentication(steps, clock))
                .requestMatchers(HttpMethod.POST, "/api/account/notice/acknowledgement")
                .access(steps(steps, LoginStep.AUTHENTICATED))
                .requestMatchers("/api/account/**")
                .access(steps(steps, LoginStep.AUTHENTICATED, LoginStep.AWAITING_APPROVAL))
                .requestMatchers("/api/admin/**")
                .access(authenticatedWithRole(steps, Authorities.ADMINISTRATOR_ROLE))
                // 005 FR-001: exports only with the role EXPORT, never through another role.
                .requestMatchers("/api/exports", "/api/exports/**")
                .access(authenticatedWithRole(steps, Authorities.EXPORT_ROLE))
                // 009 FR-001: the contribution file only with the role DIRECT_DEBIT.
                .requestMatchers("/api/contribution", "/api/contribution/**")
                .access(authenticatedWithRole(steps, Authorities.DIRECT_DEBIT_ROLE))
                // 047 FR-006: checking changes nothing; 050 FR-008: both roles of the office answer
                // and close questions.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/office/checks",
                    "/api/office/legacy-checks",
                    "/api/office/questions/**")
                .access(
                    authenticatedWithRole(
                        steps, Authorities.OFFICE_MANAGER_ROLE, Authorities.OFFICE_CLERK_ROLE))
                // 048 FR-005: managers and administrators decide and evaluate; the clerk may not
                // read.
                .requestMatchers(
                    "/api/office/position-proposals",
                    "/api/office/position-proposals/**",
                    "/api/office/other-positions",
                    "/api/office/other-positions/**")
                .access(
                    authenticatedWithRole(
                        steps, Authorities.OFFICE_MANAGER_ROLE, Authorities.ADMINISTRATOR_ROLE))
                // 046 FR-001, FR-002: both roles of the office read, else only the manager changes.
                .requestMatchers(HttpMethod.GET, "/api/office/**")
                .access(
                    authenticatedWithRole(
                        steps, Authorities.OFFICE_MANAGER_ROLE, Authorities.OFFICE_CLERK_ROLE))
                .requestMatchers("/api/office", "/api/office/**")
                .access(authenticatedWithRole(steps, Authorities.OFFICE_MANAGER_ROLE))
                // 049 FR-013, FR-014: mandates of a locked account; never the office clerk.
                .requestMatchers("/api/absence-transfers", "/api/absence-transfers/**")
                .access(
                    authenticatedWithRole(
                        steps, Authorities.OFFICE_MANAGER_ROLE, Authorities.ADMINISTRATOR_ROLE))
                .requestMatchers("/api/**")
                .access(authenticatedWithRole(steps, Authorities.TRUSTED_PERSON_ROLE))
                .requestMatchers(HttpMethod.GET, PAGES)
                .permitAll()
                .anyRequest()
                .denyAll())
        .exceptionHandling(errors ->
            errors
                .authenticationEntryPoint((request, response, exception) ->
                    IdentityProblems.write(response, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED"))
                .accessDeniedHandler((request, response, denied) -> {
                  AccountPrincipal principal =
                      LoginSteps.principal(
                          org.springframework.security.core.context.SecurityContextHolder
                              .getContext()
                              .getAuthentication());
                  events.attempt(
                      SecurityEventType.ACCESS_DENIED,
                      principal == null ? null : principal.id(),
                      null,
                      request);
                  IdentityProblems.write(response, HttpStatus.FORBIDDEN, "FORBIDDEN");
                }))
        .addFilterAfter(new SessionPolicyFilter(accounts, clock), SecurityContextHolderFilter.class)
        // After the CSRF check: the guard answers the removal of a passkey itself.
        .addFilterAfter(
            new LoginStepGuardFilter(steps, accounts, logins, removal, clock), CsrfFilter.class);
    DefaultSecurityFilterChain chain = http.build();
    for (Filter filter : chain.getFilters()) {
      if (filter instanceof PublicKeyCredentialRequestOptionsFilter optionsFilter) {
        optionsFilter.setRequestOptionsRepository(ceremonies.request());
      }
      if (filter instanceof WebAuthnAuthenticationFilter loginFilter) {
        loginFilter.setRequestOptionsRepository(ceremonies.request());
        loginFilter.setAuthenticationSuccessHandler(handlers.success());
        loginFilter.setAuthenticationFailureHandler(handlers.failure());
      }
    }
    return chain;
  }

  /**
   * Rule: the session is in one of the given login steps; a running account creation counts as step
   * (002 research R7).
   *
   * @param steps the login steps
   * @param allowed the allowed steps
   * @return the rule
   */
  private static AuthorizationManager<RequestAuthorizationContext> steps(
      LoginSteps steps, LoginStep... allowed) {
    Set<LoginStep> set = EnumSet.copyOf(Arrays.asList(allowed));
    return (authentication, context) ->
        decide(set.contains(steps.step(current(authentication), context.getRequest())));
  }

  /**
   * Rule: second factor of the login, or of a renewed login whose password was just given (FR-051).
   *
   * @param steps the login steps
   * @param clock time source
   * @return the rule
   */
  private static AuthorizationManager<RequestAuthorizationContext> secondFactorOrReauthentication(
      LoginSteps steps, Clock clock) {
    return (authentication, context) -> {
      LoginStep step = steps.step(current(authentication));
      return decide(
          step == LoginStep.SECOND_FACTOR
              || (LOGGED_IN.contains(step)
                  && Reauthentication.pending(context.getRequest(), clock.instant())));
    };
  }

  /**
   * Rule: passkey registration of the initial setup, the account creation or a reset, or after a
   * renewed login with both factors (FR-050, FR-051; 003 research R6).
   *
   * @param steps the login steps
   * @param clock time source
   * @return the rule
   */
  private static AuthorizationManager<RequestAuthorizationContext> enrollmentOrReauthenticated(
      LoginSteps steps, Clock clock) {
    return (authentication, context) -> {
      LoginStep step = steps.step(current(authentication));
      return decide(
          step == LoginStep.PASSKEY_ENROLLMENT
              || step == LoginStep.REGISTRATION_PASSKEY
              || step == LoginStep.RESET_PASSKEY
              || (LOGGED_IN.contains(step)
                  && Reauthentication.valid(context.getRequest(), clock.instant())));
    };
  }

  /**
   * Rule: an approved account with both factors and one of the given roles (contracts/modules.md;
   * 002 FR-020, FR-023). Roles come from the account at every request (SessionPolicyFilter).
   *
   * @param steps the login steps
   * @param roles the role authorities, one of which is required
   * @return the rule
   */
  private static AuthorizationManager<RequestAuthorizationContext> authenticatedWithRole(
      LoginSteps steps, String... roles) {
    Set<String> allowed = Set.of(roles);
    return (authentication, context) -> {
      Authentication current = current(authentication);
      return decide(
          steps.step(current) == LoginStep.AUTHENTICATED
              && LoginSteps.factors(current).stream().anyMatch(allowed::contains));
    };
  }

  /**
   * Reads the authentication of the rule.
   *
   * @param authentication its supplier
   * @return the authentication, possibly absent
   */
  private static @Nullable Authentication current(
      Supplier<? extends @Nullable Authentication> authentication) {
    return authentication.get();
  }

  /**
   * Wraps a boolean in a decision.
   *
   * @param granted whether access is granted
   * @return the decision
   */
  private static AuthorizationDecision decide(boolean granted) {
    return new AuthorizationDecision(granted);
  }
}
