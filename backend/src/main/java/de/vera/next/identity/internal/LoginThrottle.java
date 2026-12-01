package de.vera.next.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Waiting times after failed attempts (FR-003, research R6).
 *
 * <p>From the third consecutive failure 30 seconds, doubled with each further failure up to 15
 * minutes; no fixed lock. Each known device of an account has its own path, all unknown devices of
 * the account share one. Attempts during a wait are rejected without extending it. A counter is
 * reset only by a complete login on the same path or after 24 hours without failure. Password and
 * recovery code are checked one at a time per path ({@link #tryStart}).
 */
public class LoginThrottle {

  /** Path shared by all unknown devices of an account. */
  public static final String UNKNOWN_DEVICE = "UNKNOWN";

  /** Failures without waiting time. */
  private static final int FREE_FAILURES = 2;

  /** First waiting time. */
  private static final Duration FIRST_WAIT = Duration.ofSeconds(30);

  /** Longest waiting time. */
  private static final Duration LONGEST_WAIT = Duration.ofMinutes(15);

  /** Longest check of one attempt; a claim not released ends after it. */
  private static final Duration LONGEST_CHECK = Duration.ofSeconds(10);

  /** A counter without failure for this long starts again. */
  private static final Duration RESET_AFTER = Duration.ofHours(24);

  private final ThrottleStore store;
  private final Clock clock;

  /**
   * Creates the throttle.
   *
   * @param store storage of the counters
   * @param clock time source
   */
  public LoginThrottle(ThrottleStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  /**
   * Returns the waiting time after a number of consecutive failures.
   *
   * @param failures consecutive failures, at least 1
   * @return zero for the first two failures, then 30 seconds doubled per failure, at most 15
   *     minutes
   */
  public static Duration waitAfter(int failures) {
    if (failures <= FREE_FAILURES) {
      return Duration.ZERO;
    }
    int doublings = failures - FREE_FAILURES - 1;
    Duration wait = FIRST_WAIT;
    for (int i = 0; i < doublings && wait.compareTo(LONGEST_WAIT) < 0; i++) {
      wait = wait.multipliedBy(2);
    }
    return wait.compareTo(LONGEST_WAIT) > 0 ? LONGEST_WAIT : wait;
  }

  /**
   * Tells whether an attempt on a path has to wait.
   *
   * @param accountKey hash of the entered user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   * @return true during a waiting time
   */
  public boolean isBlocked(String accountKey, String path) {
    Instant now = clock.instant();
    Optional<ThrottleState> state = store.find(id(accountKey, path));
    return state.isPresent()
        && !stale(state.get(), now)
        && state.get().nextAllowedAt().isAfter(now);
  }

  /**
   * Starts a checked attempt on a path: in one atomic step only outside a waiting time and while no
   * other attempt is being checked on the path. Parallel attempts therefore cannot all pass the
   * check before the first failure is counted. Every started attempt is ended with {@link #finish}.
   *
   * @param accountKey hash of the entered user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   * @return true if the attempt may be checked, false if it has to wait
   */
  public boolean tryStart(String accountKey, String path) {
    Instant now = clock.instant();
    return store.claim(id(accountKey, path), now, now.plus(LONGEST_CHECK));
  }

  /**
   * Ends an attempt started with {@link #tryStart}, after its failure or success was recorded.
   *
   * @param accountKey hash of the entered user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   */
  public void finish(String accountKey, String path) {
    store.release(id(accountKey, path));
  }

  /**
   * Counts a failed attempt and starts a waiting time from the third one.
   *
   * @param accountKey hash of the entered user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   */
  public void recordFailure(String accountKey, String path) {
    Instant now = clock.instant();
    String id = id(accountKey, path);
    Optional<ThrottleState> previous = store.find(id);
    if (previous.isPresent() && stale(previous.get(), now)) {
      store.delete(id);
    }
    ThrottleState counted = store.increment(id, now, now.plus(RESET_AFTER));
    Duration wait = waitAfter(counted.failures());
    if (!wait.isZero()) {
      store.extendWait(id, now.plus(wait));
    }
  }

  /**
   * Resets the counter of a path after a complete login on it.
   *
   * @param accountKey hash of the user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   */
  public void recordSuccess(String accountKey, String path) {
    store.delete(id(accountKey, path));
  }

  /**
   * Tells whether a counter is older than the reset period.
   *
   * @param state the counter
   * @param now the current time
   * @return true if the last failure was 24 hours ago or earlier
   */
  private static boolean stale(ThrottleState state, Instant now) {
    return !state.lastFailureAt().plus(RESET_AFTER).isAfter(now);
  }

  /**
   * Builds the counter ID.
   *
   * @param accountKey hash of the user name
   * @param path the path
   * @return the ID
   */
  private static String id(String accountKey, String path) {
    return accountKey + ":" + path;
  }
}
