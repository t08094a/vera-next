package de.vera.next.identity;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.identity.internal.LoginThrottle;
import de.vera.next.identity.internal.ThrottleState;
import de.vera.next.identity.internal.ThrottleStore;
import de.vera.next.support.TestClock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Waiting times after failed attempts (tasks.md T038, FR-003, research R6). */
class LoginThrottleTest {

  private static final String ACCOUNT = "account-key";
  private static final String DEVICE_A = "device-a";
  private static final String DEVICE_B = "device-b";

  private final TestClock clock = TestClock.atBerlinTime(LocalDateTime.of(2026, 11, 29, 10, 0));
  private final MemoryStore store = new MemoryStore();
  private final LoginThrottle throttle = new LoginThrottle(store, clock);

  /** Two failures leave the path open; the third starts a wait of 30 seconds. */
  @Test
  @DisplayName("ab dem 3. Fehlversuch 30 Sekunden")
  void waitsFromThirdFailure() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 2);
    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isFalse();

    fail(LoginThrottle.UNKNOWN_DEVICE, 1);

    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
    clock.advance(Duration.ofSeconds(29));
    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
    clock.advance(Duration.ofSeconds(1));
    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isFalse();
  }

  /** Each further failure doubles the wait up to 15 minutes. */
  @Test
  @DisplayName("Verdopplung bis höchstens 15 Minuten")
  void doublesUpToFifteenMinutes() {
    assertThat(LoginThrottle.waitAfter(1)).isZero();
    assertThat(LoginThrottle.waitAfter(2)).isZero();
    assertThat(LoginThrottle.waitAfter(3)).isEqualTo(Duration.ofSeconds(30));
    assertThat(LoginThrottle.waitAfter(4)).isEqualTo(Duration.ofMinutes(1));
    assertThat(LoginThrottle.waitAfter(5)).isEqualTo(Duration.ofMinutes(2));
    assertThat(LoginThrottle.waitAfter(6)).isEqualTo(Duration.ofMinutes(4));
    assertThat(LoginThrottle.waitAfter(7)).isEqualTo(Duration.ofMinutes(8));
    assertThat(LoginThrottle.waitAfter(8)).isEqualTo(Duration.ofMinutes(15));
    assertThat(LoginThrottle.waitAfter(50)).isEqualTo(Duration.ofMinutes(15));
  }

  /** Attempts during a wait are rejected without extending it. */
  @Test
  @DisplayName("Versuche während der Wartezeit verlängern sie nicht")
  void attemptsDuringWaitDoNotExtend() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 3);
    Instant until =
        store.find(ACCOUNT + ":" + LoginThrottle.UNKNOWN_DEVICE).orElseThrow().nextAllowedAt();

    for (int i = 0; i < 10; i++) {
      assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
      clock.advance(Duration.ofSeconds(1));
    }

    assertThat(
            store.find(ACCOUNT + ":" + LoginThrottle.UNKNOWN_DEVICE).orElseThrow().nextAllowedAt())
        .isEqualTo(until);
  }

  /** A known device has its own path; failures elsewhere do not block it (scenario 12). */
  @Test
  @DisplayName("bekanntes Gerät mit eigenem Zählweg")
  void knownDeviceHasOwnPath() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 8);
    fail(DEVICE_B, 5);

    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
    assertThat(throttle.isBlocked(ACCOUNT, DEVICE_B)).isTrue();
    assertThat(throttle.isBlocked(ACCOUNT, DEVICE_A)).isFalse();
  }

  /** All unknown devices share one path, whatever their address (scenario 13). */
  @Test
  @DisplayName("unbekannte Geräte teilen sich einen Zählweg")
  void unknownDevicesShareOnePath() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 3);

    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
    assertThat(throttle.isBlocked("other-account", LoginThrottle.UNKNOWN_DEVICE)).isFalse();
  }

  /** A complete login resets only its own path. */
  @Test
  @DisplayName("vollständige Anmeldung setzt nur den eigenen Zählweg zurück")
  void successResetsOwnPathOnly() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 2);
    fail(DEVICE_A, 2);

    throttle.recordSuccess(ACCOUNT, DEVICE_A);
    fail(DEVICE_A, 1);
    fail(LoginThrottle.UNKNOWN_DEVICE, 1);

    assertThat(throttle.isBlocked(ACCOUNT, DEVICE_A)).isFalse();
    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isTrue();
  }

  /** After 24 hours without failure counting starts again. */
  @Test
  @DisplayName("nach 24 Stunden ohne Fehlversuch zurückgesetzt")
  void resetsAfterTwentyFourHours() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 2);
    clock.advance(Duration.ofHours(24));

    fail(LoginThrottle.UNKNOWN_DEVICE, 1);

    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isFalse();
  }

  /** Counters expire by TTL 24 hours after the last failure (data-model.md). */
  @Test
  @DisplayName("Ablauf per TTL 24 Stunden nach dem letzten Fehlversuch")
  void expiresTwentyFourHoursAfterLastFailure() {
    fail(DEVICE_A, 1);
    clock.advance(Duration.ofHours(1));
    fail(DEVICE_A, 1);

    ThrottleState state = store.find(ACCOUNT + ":" + DEVICE_A).orElseThrow();
    assertThat(state.expireAt()).isEqualTo(clock.instant().plus(Duration.ofHours(24)));
  }

  /** No fixed lock: even after many failures the path opens again. */
  @Test
  @DisplayName("keine feste Sperre")
  void noPermanentLock() {
    fail(LoginThrottle.UNKNOWN_DEVICE, 30);
    clock.advance(Duration.ofMinutes(15));

    assertThat(throttle.isBlocked(ACCOUNT, LoginThrottle.UNKNOWN_DEVICE)).isFalse();
  }

  /**
   * Records failures, each after the current wait has passed.
   *
   * @param path the path
   * @param times number of failures
   */
  private void fail(String path, int times) {
    for (int i = 0; i < times; i++) {
      while (throttle.isBlocked(ACCOUNT, path)) {
        clock.advance(Duration.ofSeconds(1));
      }
      throttle.recordFailure(ACCOUNT, path);
    }
  }

  /** Counters in memory. */
  private static final class MemoryStore implements ThrottleStore {

    private final Map<String, ThrottleState> states = new HashMap<>();

    /**
     * Finds a counter.
     *
     * @param id the counter ID
     * @return the counter
     */
    @Override
    public Optional<ThrottleState> find(String id) {
      return Optional.ofNullable(states.get(id));
    }

    /**
     * Extends the waiting time, never shortening it.
     *
     * @param id the counter ID
     * @param until the end of the waiting time
     */
    @Override
    public void extendWait(String id, Instant until) {
      ThrottleState current = states.get(id);
      if (current != null && until.isAfter(current.nextAllowedAt())) {
        states.put(
            id,
            new ThrottleState(
                id, current.failures(), current.lastFailureAt(), until, current.expireAt()));
      }
    }

    /**
     * Claims a path; the unit tests check only the waiting times, so there are no parallel claims.
     *
     * @param id the counter ID
     * @param token identifies the claim
     * @param now the current time
     * @param until end of the claim
     * @return true outside a waiting time
     */
    @Override
    public boolean claim(String id, String token, Instant now, Instant until) {
      ThrottleState current = states.get(id);
      return current == null || !current.nextAllowedAt().isAfter(now);
    }

    /**
     * Releases a claim; nothing to do here.
     *
     * @param id the counter ID
     * @param token identifies the claim
     */
    @Override
    public void release(String id, String token) {
      // no claims are kept
    }

    /**
     * Sets the failures to zero and ends the waiting time.
     *
     * @param id the counter ID
     * @param now the current time
     */
    @Override
    public void reset(String id, Instant now) {
      ThrottleState current = states.get(id);
      if (current != null) {
        states.put(id, new ThrottleState(id, 0, current.lastFailureAt(), now, current.expireAt()));
      }
    }

    /**
     * Increases the failures atomically.
     *
     * @param id the counter ID
     * @param now time of the failure
     * @param expireAt expiry of the counter
     * @return the counter after the increase
     */
    @Override
    public ThrottleState increment(String id, Instant now, Instant expireAt) {
      @Nullable ThrottleState current = states.get(id);
      int failures = current == null ? 1 : current.failures() + 1;
      Instant nextAllowedAt = current == null ? now : current.nextAllowedAt();
      ThrottleState next = new ThrottleState(id, failures, now, nextAllowedAt, expireAt);
      states.put(id, next);
      return next;
    }
  }
}
