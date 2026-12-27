package de.vera.next.monitoring.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.actuate.autoconfigure.web.server.ConditionalOnManagementPort;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementPortType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Access to the metrics endpoint (035 FR-006, FR-007, FR-009): only with the token, only on its own
 * port. A session or role of the application never opens it.
 *
 * <p>The chain exists only if the metrics have their own port, and its matcher applies only there.
 * Everything else, there and on the port of the application, stays with the deny-by-default chain
 * of module {@code identity}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnManagementPort(ManagementPortType.DIFFERENT)
class MetricsAccessConfiguration {

  private static final String BEARER = "Bearer";

  /**
   * The filter chain of the metrics endpoint, before the one of the application.
   *
   * @param http security builder
   * @param settings the settings with the token
   * @return the chain
   * @throws Exception if the chain cannot be built
   */
  @Bean
  @Order(Ordered.HIGHEST_PRECEDENCE)
  SecurityFilterChain metricsFilterChain(HttpSecurity http, MonitoringSettings settings)
      throws Exception {
    return http.securityMatcher(EndpointRequest.toAnyEndpoint())
        // Read only and without cookies: neither session nor CSRF token.
        .csrf(csrf -> csrf.disable())
        .requestCache(cache -> cache.disable())
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .logout(logout -> logout.disable())
        .sessionManagement(
            sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(requests ->
            requests
                .anyRequest()
                .access((authentication, context) ->
                    new AuthorizationDecision(settings.accepts(token(context.getRequest())))))
        .exceptionHandling(failures ->
            failures
                .authenticationEntryPoint((request, response, failure) -> refuse(response))
                .accessDeniedHandler((request, response, failure) -> refuse(response)))
        .build();
  }

  /**
   * Reads the token of a request.
   *
   * @param request the request
   * @return the token, or {@code null} without one
   */
  private static @Nullable String token(HttpServletRequest request) {
    String header = request.getHeader(HttpHeaders.AUTHORIZATION);
    String scheme = BEARER + " ";
    return header != null && header.startsWith(scheme) ? header.substring(scheme.length()) : null;
  }

  /**
   * Answers 401 without any detail.
   *
   * @param response the response
   */
  private static void refuse(HttpServletResponse response) {
    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, BEARER);
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
  }
}
