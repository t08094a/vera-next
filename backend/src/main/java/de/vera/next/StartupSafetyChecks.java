package de.vera.next;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

/**
 * Refuses to start with an insecure production configuration (FR-040, FR-058, FR-059, research R14,
 * R17).
 *
 * <p>Without profile {@code local} (or {@code test} for the automated tests) the application only
 * starts if the database connection uses TLS, the database login does not use a password, an
 * encryption keyset and the keys for invitation codes and check codes are configured and no
 * development code from source set {@code localDev} is on the class path. All findings are reported
 * together; the message never contains secrets.
 *
 * <p>Security assumption: profiles {@code local} and {@code test} are never activated in
 * production; the image target {@code production} contains no configuration that sets them.
 */
@Component
public class StartupSafetyChecks implements InitializingBean {

  /** Profiles that relax the checks for local development and tests. */
  private static final Set<String> RELAXED_PROFILES = Set.of("local", "test");

  /** A class that exists only in source set {@code localDev}. */
  private static final String DEVELOPMENT_MARKER = "de.vera.next.localdev.LocalSecretsGenerator";

  /** Authentication mechanisms without unchanging password (certificate or cloud identity). */
  private static final Set<String> PASSWORDLESS_MECHANISMS =
      Set.of("mongodb-x509", "mongodb-aws", "mongodb-oidc");

  /** Separates scheme and hosts of a connection string. */
  private static final String SCHEME_SEPARATOR = "://";

  /** Separates the query parameters of a connection string. */
  private static final Pattern PARAMETER_SEPARATOR = Pattern.compile("&");

  private final Environment environment;
  private final Predicate<String> classPresent;

  /**
   * Creates the checks for the running application.
   *
   * @param environment the Spring environment
   */
  @Autowired
  public StartupSafetyChecks(Environment environment) {
    this(
        environment,
        className -> ClassUtils.isPresent(className, StartupSafetyChecks.class.getClassLoader()));
  }

  /**
   * Creates the checks with an own class lookup, for tests.
   *
   * @param environment the environment to check
   * @param classPresent tells whether a class is on the class path
   */
  StartupSafetyChecks(Environment environment, Predicate<String> classPresent) {
    this.environment = environment;
    this.classPresent = classPresent;
  }

  /** Runs the checks when the bean is created; a finding stops the start. */
  @Override
  public void afterPropertiesSet() {
    verify();
  }

  /**
   * Runs all checks.
   *
   * @throws IllegalStateException listing every finding
   */
  void verify() {
    for (String profile : environment.getActiveProfiles()) {
      if (RELAXED_PROFILES.contains(profile)) {
        return;
      }
    }
    List<String> findings = new ArrayList<>();
    checkDatabase(findings);
    checkKeyset(findings);
    checkInvitationKey(findings);
    checkCheckCodeKey(findings);
    if (classPresent.test(DEVELOPMENT_MARKER)) {
      findings.add("classes of source set localDev are present; use the production artifact");
    }
    if (!findings.isEmpty()) {
      throw new IllegalStateException("Insecure configuration: " + String.join("; ", findings));
    }
  }

  /**
   * Checks TLS and login of the database connection.
   *
   * @param findings collected findings
   */
  private void checkDatabase(List<String> findings) {
    String uri = environment.getProperty("spring.mongodb.uri");
    if (uri == null || uri.isBlank()) {
      findings.add("spring.mongodb.uri must be set");
      return;
    }
    String lower = uri.toLowerCase(Locale.ROOT);
    boolean srv = lower.startsWith("mongodb+srv://");
    boolean tlsOff = hasParameter(lower, "tls", "false") || hasParameter(lower, "ssl", "false");
    boolean tlsOn = hasParameter(lower, "tls", "true") || hasParameter(lower, "ssl", "true");
    if (tlsOff || (!srv && !tlsOn)) {
      findings.add("the database connection must use TLS");
    }
    String mechanism = parameter(lower, "authmechanism");
    if (hasPassword(uri)
        || environment.containsProperty("spring.mongodb.password")
        || (mechanism != null && !PASSWORDLESS_MECHANISMS.contains(mechanism))) {
      findings.add(
          "the database login must not use a password; use an X.509 certificate or a cloud"
              + " identity");
    }
  }

  /**
   * Checks that an encryption keyset is configured.
   *
   * @param findings collected findings
   */
  private void checkKeyset(List<String> findings) {
    if (isBlank(environment.getProperty("vera.encryption.keyset"))
        && isBlank(environment.getProperty("vera.encryption.keyset-location"))) {
      findings.add("an encryption keyset must be configured (VERA_ENCRYPTION_KEYSET)");
    }
  }

  /**
   * Checks that a key for invitation codes is configured (002 research R5); its length is checked
   * when the settings of the login are bound.
   *
   * @param findings collected findings
   */
  private void checkInvitationKey(List<String> findings) {
    if (isBlank(environment.getProperty("vera.identity.invitation-key"))) {
      findings.add("a key for invitation codes must be configured (VERA_INVITATION_KEY)");
    }
  }

  /**
   * Checks that a key for the check codes of the certificates is configured (047 FR-020); its
   * length is checked where it is used.
   *
   * @param findings collected findings
   */
  private void checkCheckCodeKey(List<String> findings) {
    if (isBlank(environment.getProperty("vera.check-code.key"))) {
      findings.add("a key for check codes must be configured (VERA_CHECK_CODE_KEY)");
    }
  }

  /**
   * Tells whether the connection string carries user and password.
   *
   * @param uri the connection string
   * @return true if the user information contains a password
   */
  private static boolean hasPassword(String uri) {
    int start = uri.indexOf(SCHEME_SEPARATOR);
    if (start < 0) {
      return false;
    }
    int hosts = start + SCHEME_SEPARATOR.length();
    int at = uri.indexOf('@', hosts);
    int slash = uri.indexOf('/', hosts);
    if (at < 0 || (slash >= 0 && at > slash)) {
      return false;
    }
    return uri.substring(hosts, at).contains(":");
  }

  /**
   * Tells whether a query parameter has the given value.
   *
   * @param lowerUri the connection string in lower case
   * @param name the parameter name in lower case
   * @param value the expected value in lower case
   * @return true if present with the value
   */
  private static boolean hasParameter(String lowerUri, String name, String value) {
    return value.equals(parameter(lowerUri, name));
  }

  /**
   * Reads a query parameter.
   *
   * @param lowerUri the connection string in lower case
   * @param name the parameter name in lower case
   * @return its value, or null if absent
   */
  private static @Nullable String parameter(String lowerUri, String name) {
    int query = lowerUri.indexOf('?');
    if (query < 0) {
      return null;
    }
    for (String pair : PARAMETER_SEPARATOR.split(lowerUri.substring(query + 1), -1)) {
      int equals = pair.indexOf('=');
      if (equals > 0 && pair.substring(0, equals).equals(name)) {
        return pair.substring(equals + 1);
      }
    }
    return null;
  }

  /**
   * Tells whether a value is absent or blank.
   *
   * @param value the value
   * @return true if absent or blank
   */
  private static boolean isBlank(@Nullable String value) {
    return value == null || value.isBlank();
  }
}
