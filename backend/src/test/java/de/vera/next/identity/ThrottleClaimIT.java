package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.LoginThrottle;
import java.time.Duration;
import java.time.LocalDateTime;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * One checked attempt at a time per path, against the real counter store (FR-003; code review of
 * 2026-12-01).
 */
class ThrottleClaimIT extends IdentityIntegrationTest {

  private static final String KEY = "claim-test-key";
  private static final String PATH = LoginThrottle.UNKNOWN_DEVICE;

  @Autowired private LoginThrottle throttle;

  /** Times after the real date, so the TTL monitor of MongoDB does not remove the counters. */
  @BeforeEach
  void future() {
    clock.setBerlinTime(LocalDateTime.of(2030, 1, 1, 10, 0));
  }

  /** A claim keeps its counter at least until the claim ends. */
  @Test
  @DisplayName("Belegung verlängert den Ablauf des Zählers")
  void claimKeepsCounter() {
    LoginThrottle.Start first = throttle.tryStart(KEY, PATH);
    throttle.finish(first);
    clock.advance(Duration.ofSeconds(11));

    LoginThrottle.Start second = throttle.tryStart(KEY, PATH);

    assertThat(second.started()).isTrue();
    Document counter = counter();
    assertThat(counter.getDate("expireAt")).isAfterOrEqualTo(counter.getDate("claimedUntil"));
  }

  /**
   * A claim outlasts the longest wait for a free hashing slot, so a second attempt is not checked
   * while the first one still waits (review of 2026-12-01).
   */
  @Test
  @DisplayName("Belegung reicht über die Wartezeit auf einen freien Hash-Platz hinaus")
  void claimOutlastsHashingWait() {
    LoginThrottle.Start waiting = throttle.tryStart(KEY, PATH);
    assertThat(waiting.started()).isTrue();
    clock.advance(Duration.ofSeconds(11));

    assertThat(throttle.tryStart(KEY, PATH).started()).isFalse();
  }

  /** An attempt that ran past its claim does not release the claim of the next one. */
  @Test
  @DisplayName("überlanger Versuch gibt fremde Belegung nicht frei")
  void lateFinishKeepsOtherClaim() {
    LoginThrottle.Start slow = throttle.tryStart(KEY, PATH);
    clock.advance(Duration.ofSeconds(31));
    LoginThrottle.Start next = throttle.tryStart(KEY, PATH);
    assertThat(next.started()).isTrue();

    throttle.finish(slow);

    assertThat(throttle.tryStart(KEY, PATH).started()).isFalse();
  }

  /** Restarting a counter older than 24 hours keeps the running claim. */
  @Test
  @DisplayName("Neubeginn eines alten Zählers behält die Belegung")
  void staleResetKeepsClaim() {
    throttle.recordFailure(KEY, PATH);
    clock.advance(Duration.ofHours(25));
    LoginThrottle.Start running = throttle.tryStart(KEY, PATH);
    assertThat(running.started()).isTrue();

    throttle.recordFailure(KEY, PATH);

    LoginThrottle.Start parallel = throttle.tryStart(KEY, PATH);
    assertThat(parallel.started()).isFalse();
    assertThat(parallel.waiting()).isFalse();
  }

  /**
   * Reads the stored counter.
   *
   * @return the counter document
   */
  private Document counter() {
    Document counter = mongo.findById(KEY + ":" + PATH, Document.class, "login_throttles");
    assertThat(counter).isNotNull();
    return counter;
  }
}
