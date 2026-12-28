package de.vera.next.monitoring.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

/** Rules of the monitoring settings at start (035 FR-005 to FR-008, data-model.md). */
class MonitoringSettingsTest {

  /** Exactly the shortest allowed token. */
  private static final String TOKEN = "T".repeat(31) + "-";

  /**
   * Settings for a management port and a token.
   *
   * @param port the port of the metrics, or null if absent
   * @param token the token
   * @return the settings, not verified yet
   */
  private static MonitoringSettings settings(String port, String token) {
    MockEnvironment environment = new MockEnvironment().withProperty("server.port", "8080");
    if (port != null) {
      environment.setProperty("management.server.port", port);
    }
    return new MonitoringSettings(environment, token);
  }

  /** Switched off, a token is not needed, but nobody gets in either. */
  @Test
  @DisplayName("ausgeschaltet: Start ohne Token, kein Token wird angenommen")
  void offNeedsNoToken() {
    MonitoringSettings settings = settings("-1", "");

    settings.verify();

    assertThat(settings.accepts("")).isFalse();
    assertThat(settings.accepts(null)).isFalse();
  }

  /** Switched on with a valid token, exactly this token is accepted. */
  @Test
  @DisplayName("eingeschaltet: genau das eingestellte Token gilt")
  void acceptsOnlyTheToken() {
    MonitoringSettings settings = settings("9091", TOKEN);

    settings.verify();

    assertThat(settings.accepts(TOKEN)).isTrue();
    assertThat(settings.accepts(TOKEN + "x")).isFalse();
    assertThat(settings.accepts(TOKEN.toLowerCase(java.util.Locale.ROOT))).isFalse();
    assertThat(settings.accepts("")).isFalse();
    assertThat(settings.accepts(null)).isFalse();
  }

  /**
   * Switched on, a missing, short or malformed token stops the start without naming it.
   *
   * @param token the refused token
   */
  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "                                        ",
        "0123456789abcdef0123456789abcde",
        "0123456789abcdef 0123456789abcdef",
        "0123456789abcdef0123456789abcdeü",
        "0123456789abcdef0123456789abcdef\n"
      })
  @DisplayName("eingeschaltet ohne gültiges Token: kein Start, Meldung ohne Token")
  void refusesInvalidToken(String token) {
    assertThatThrownBy(settings("9091", token)::verify)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("VERA_MONITORING_TOKEN")
        .satisfies(failure -> {
          if (!token.isBlank()) {
            assertThat(failure.getMessage()).doesNotContain(token.strip());
          }
        });
  }

  /** The metrics never share the port of the application, also not by a missing setting. */
  @Test
  @DisplayName("gleicher oder fehlender Anschluss: kein Start")
  void refusesPortOfTheApplication() {
    for (String port : new String[] {"8080", null, ""}) {
      assertThatThrownBy(settings(port, TOKEN)::verify)
          .as("port %s", port)
          .isInstanceOf(IllegalStateException.class)
          .hasMessageContaining("VERA_MONITORING_PORT");
    }
  }

  /** The text form does not contain the token. */
  @Test
  @DisplayName("toString nennt das Token nicht")
  void hidesTokenInText() {
    assertThat(settings("9091", TOKEN).toString()).doesNotContain(TOKEN);
  }
}
