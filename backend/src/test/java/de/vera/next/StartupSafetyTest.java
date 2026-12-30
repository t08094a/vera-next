package de.vera.next;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.function.Predicate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.ClassUtils;

/**
 * Start-up checks of the production configuration (tasks.md T031, FR-058, FR-059, research R14,
 * R17).
 *
 * <p>Without profile {@code local} the application refuses to start with an insecure database
 * connection, without keyset or with development code on the class path.
 */
class StartupSafetyTest {

  /** 32 random-looking bytes in Base64; only a test value. */
  private static final String VALID_INVITATION_KEY = "q83vEjRWeJCrze8SNFZ4kKvN7xI0VniQq83vEjRWeJA=";

  private static final String SECURE_URI =
      "mongodb+srv://cluster.example.net/vera?authMechanism=MONGODB-X509&authSource=%24external";

  /** A production configuration with TLS, certificate login and keyset starts. */
  @Test
  @DisplayName("sichere Produktivkonfiguration startet")
  void acceptsSecureConfiguration() {
    assertThatCode(() -> check(production(SECURE_URI), StartupSafetyTest::noDevelopmentCode))
        .doesNotThrowAnyException();
  }

  /** TLS can also be switched on by parameter for a standard connection string. */
  @Test
  @DisplayName("TLS auch über Parameter")
  void acceptsTlsParameter() {
    String uri = "mongodb://db.example.net:27017/vera?tls=true&authMechanism=MONGODB-X509";

    assertThatCode(() -> check(production(uri), StartupSafetyTest::noDevelopmentCode))
        .doesNotThrowAnyException();
  }

  /** Without TLS to the database the application does not start. */
  @Test
  @DisplayName("ohne TLS zur Datenbank kein Start")
  void refusesWithoutTls() {
    String uri = "mongodb://db.example.net:27017/vera?authMechanism=MONGODB-X509";

    assertThatThrownBy(() -> check(production(uri), StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("TLS");
  }

  /** TLS switched off explicitly is refused even with an SRV connection string. */
  @Test
  @DisplayName("ausdrücklich abgeschaltetes TLS kein Start")
  void refusesTlsSwitchedOff() {
    String uri = "mongodb+srv://cluster.example.net/vera?tls=false&authMechanism=MONGODB-X509";

    assertThatThrownBy(() -> check(production(uri), StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("TLS");
  }

  /** Login with an unchanging password at the database is refused (FR-058). */
  @Test
  @DisplayName("mit Passwortanmeldung an der Datenbank kein Start")
  void refusesPasswordLogin() {
    String uri = "mongodb+srv://vera_app:geheim@cluster.example.net/vera";

    assertThatThrownBy(() -> check(production(uri), StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("password")
        .hasMessageNotContaining("geheim");
  }

  /** Separate user and password properties are refused as well. */
  @Test
  @DisplayName("auch Benutzer und Passwort als eigene Einstellungen kein Start")
  void refusesPasswordProperty() {
    MockEnvironment environment =
        production(SECURE_URI).withProperty("spring.mongodb.password", "x");

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("password");
  }

  /** Without connection string the application does not start with defaults. */
  @Test
  @DisplayName("ohne Verbindungsangabe kein Start")
  void refusesMissingUri() {
    MockEnvironment environment =
        new MockEnvironment().withProperty("vera.encryption.keyset", "{}");

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class);
  }

  /** Without keyset the application does not start (FR-040). */
  @Test
  @DisplayName("ohne Schlüsselsatz kein Start")
  void refusesMissingKeyset() {
    MockEnvironment environment =
        new MockEnvironment().withProperty("spring.mongodb.uri", SECURE_URI);

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("keyset");
  }

  /** Without key for invitation codes the application does not start (002 research R5). */
  @Test
  @DisplayName("ohne Schlüssel für Einladungscodes kein Start")
  void refusesMissingInvitationKey() {
    MockEnvironment environment =
        new MockEnvironment()
            .withProperty("spring.mongodb.uri", SECURE_URI)
            .withProperty("vera.encryption.keyset", "{\"primaryKeyId\":1}");

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VERA_INVITATION_KEY");
  }

  /** Without key for the check codes the application does not start (047 FR-020). */
  @Test
  @DisplayName("047: ohne Schlüssel für die Prüfcodes kein Start")
  void refusesMissingCheckCodeKey() {
    MockEnvironment environment = production(SECURE_URI).withProperty("vera.check-code.key", " ");

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VERA_CHECK_CODE_KEY");
  }

  /** Development code on the class path stops the start (FR-059). */
  @Test
  @DisplayName("mit Klassen aus localDev kein Start")
  void refusesDevelopmentCode() {
    Predicate<String> developmentCode = className -> className.startsWith("de.vera.next.localdev");

    assertThatThrownBy(() -> check(production(SECURE_URI), developmentCode))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("localDev");
  }

  /** The real class path of the production artifact contains no development code. */
  @Test
  @DisplayName("Klassenpfad der Tests enthält keine Klassen aus localDev")
  void realClassPathHasNoDevelopmentCode() {
    assertThatCode(() -> new StartupSafetyChecks(production(SECURE_URI)).verify())
        .doesNotThrowAnyException();
  }

  /**
   * The test data of the retention run exists only in source set {@code localDev}, never in the
   * production artifact (004 tasks.md T039, 001 FR-059).
   */
  @Test
  @DisplayName("Testdaten des Löschlaufs nicht im Klassenpfad")
  void retentionTestDataNotOnClassPath() {
    assertThat(
            ClassUtils.isPresent(
                "de.vera.next.mandate.localdev.LocalRetentionSeeder",
                StartupSafetyTest.class.getClassLoader()))
        .isFalse();
  }

  /** Profile local relaxes the checks for the local database. */
  @Test
  @DisplayName("Profil local lockert die Prüfungen")
  void skipsChecksForLocalProfile() {
    MockEnvironment environment = new MockEnvironment();
    environment.setActiveProfiles("local");

    assertThatCode(() -> check(environment, className -> true)).doesNotThrowAnyException();
  }

  /** An insecure configuration with another profile is still refused. */
  @Test
  @DisplayName("andere Profile lockern nichts")
  void otherProfilesRelaxNothing() {
    MockEnvironment environment = production("mongodb://vera_app:geheim@db.example.net/vera");
    environment.setActiveProfiles("production", "cloud");

    assertThatThrownBy(() -> check(environment, StartupSafetyTest::noDevelopmentCode))
        .isInstanceOf(IllegalStateException.class);
  }

  /**
   * Builds a production environment with keyset and the given connection string.
   *
   * @param uri the database connection string
   * @return the environment
   */
  private static MockEnvironment production(String uri) {
    return new MockEnvironment()
        .withProperty("spring.mongodb.uri", uri)
        .withProperty("vera.encryption.keyset", "{\"primaryKeyId\":1}")
        .withProperty("vera.identity.invitation-key", VALID_INVITATION_KEY)
        .withProperty("vera.check-code.key", VALID_INVITATION_KEY);
  }

  /**
   * Runs the checks.
   *
   * @param environment the environment
   * @param classPresent tells whether a class is on the class path
   */
  private static void check(MockEnvironment environment, Predicate<String> classPresent) {
    new StartupSafetyChecks(environment, classPresent).verify();
  }

  /**
   * Class lookup of a production class path: no class of source set localDev is present.
   *
   * @param className the class name
   * @return always false
   */
  private static boolean noDevelopmentCode(String className) {
    return false;
  }
}
