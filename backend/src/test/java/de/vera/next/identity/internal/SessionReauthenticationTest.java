package de.vera.next.identity.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/** Published reauthentication check for the retention module (tasks.md T017, research R15). */
class SessionReauthenticationTest {

  private static final Instant NOW = Instant.parse("2041-01-02T09:00:00Z");

  /** Gültig nur mit beiden Faktoren innerhalb von 5 Minuten. */
  @Test
  @DisplayName("gültig nur mit beiden Faktoren innerhalb von 5 Minuten")
  void validWithinFiveMinutes() {
    SessionReauthentication check = new SessionReauthentication(Clock.fixed(NOW, ZoneOffset.UTC));

    MockHttpServletRequest request = new MockHttpServletRequest();
    assertThat(check.bothFactorsWithin5Minutes(request)).isFalse();

    Reauthentication.passwordGiven(request.getSession(), NOW.minusSeconds(10));
    assertThat(check.bothFactorsWithin5Minutes(request)).isFalse();

    Reauthentication.completed(request.getSession(), NOW.minus(Duration.ofMinutes(4)));
    assertThat(check.bothFactorsWithin5Minutes(request)).isTrue();

    Reauthentication.completed(request.getSession(), NOW.minus(Duration.ofMinutes(5)));
    assertThat(check.bothFactorsWithin5Minutes(request)).isFalse();
  }
}
