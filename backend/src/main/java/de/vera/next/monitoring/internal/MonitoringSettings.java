package de.vera.next.monitoring.internal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementPortType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Settings of the metrics endpoint (035 FR-005 to FR-008): off by default; switched on, it needs an
 * own port and a token. An unsafe combination stops the start, in every profile.
 */
@Component
@ConditionalOnWebApplication
class MonitoringSettings implements InitializingBean {

  /** At least 32 printable ASCII characters without spaces, so the token fits into a header. */
  private static final Pattern VALID_TOKEN = Pattern.compile("[\\x21-\\x7E]{32,}");

  private final ManagementPortType port;
  private final String token;

  /**
   * Creates the settings.
   *
   * @param environment the Spring environment with both ports
   * @param token the token of the metrics endpoint, empty if absent
   */
  MonitoringSettings(Environment environment, @Value("${vera.monitoring.token:}") String token) {
    this.port = ManagementPortType.get(environment);
    this.token = token;
  }

  /** Checks the settings when the bean is created; a finding stops the start. */
  @Override
  public void afterPropertiesSet() {
    verify();
  }

  /**
   * Checks port and token.
   *
   * @throws IllegalStateException if the metrics would be reachable without protection; the message
   *     never contains the token
   */
  void verify() {
    if (port == ManagementPortType.DISABLED) {
      return;
    }
    if (port == ManagementPortType.SAME) {
      throw new IllegalStateException(
          "Insecure configuration: VERA_MONITORING_PORT must differ from the port of the"
              + " application, or be -1 to switch the metrics off");
    }
    if (!VALID_TOKEN.matcher(token).matches()) {
      throw new IllegalStateException(
          "Insecure configuration: VERA_MONITORING_TOKEN needs at least 32 printable ASCII"
              + " characters without spaces while VERA_MONITORING_PORT is set");
    }
  }

  /**
   * Compares a token with the configured one in constant time.
   *
   * @param candidate the token of a request, or {@code null}
   * @return true only if the endpoint is switched on and the token is the configured one
   */
  boolean accepts(@Nullable String candidate) {
    return candidate != null
        && port == ManagementPortType.DIFFERENT
        && !token.isEmpty()
        && MessageDigest.isEqual(sha256(candidate), sha256(token));
  }

  /**
   * Hashes a token, so the comparison does not reveal its length.
   *
   * @param value the token
   * @return its SHA-256
   */
  private static byte[] sha256(String value) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * Names the state without the token.
   *
   * @return the text
   */
  @Override
  public String toString() {
    return "MonitoringSettings[port=" + port + "]";
  }
}
