package de.vera.next.identity.internal.invitation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Hourly windows of the instance limit (second code review of 2026-12-04, finding 6). */
class AttemptWindowTest {

  /** The repeated hour when clocks go back in October gives two windows, not one. */
  @Test
  @DisplayName("Zeitumstellung: die doppelte Stunde ergibt zwei Fenster")
  void repeatedHourGivesTwoWindows() {
    String first = InvitationAttemptLimit.window(Instant.parse("2026-10-25T00:30:00Z"));
    String second = InvitationAttemptLimit.window(Instant.parse("2026-10-25T01:30:00Z"));

    assertThat(first).isNotEqualTo(second);
  }
}
