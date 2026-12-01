package de.vera.next.identity.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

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

  /**
   * Longest check of one attempt; a claim not released ends after it. It covers the wait for a free
   * hashing slot, the hash itself and recording the result, so a claim does not end while its
   * attempt is still being checked.
   */
  private static final Duration LONGEST_CHECK =
      Duration.ofSeconds(PasswordHashing.WAIT_SECONDS).plusSeconds(20);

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
   * Returns the rest of the waiting time of a path (002 contracts/openapi.yaml: Retry-After).
   *
   * @param accountKey the key of the counter
   * @param path the path
   * @return the remaining wait, or zero outside a waiting time
   */
  public Duration waitRemaining(String accountKey, String path) {
    Instant now = clock.instant();
    Optional<ThrottleState> state = store.find(id(accountKey, path));
    if (state.isEmpty() || stale(state.get(), now) || !state.get().nextAllowedAt().isAfter(now)) {
      return Duration.ZERO;
    }
    return Duration.between(now, state.get().nextAllowedAt());
  }

  /**
   * Starts a checked attempt on a path: in one atomic step only outside a waiting time and while no
   * other attempt is being checked on the path. Parallel attempts therefore cannot all pass the
   * check before the first failure is counted. Every started attempt is ended with {@link #finish}.
   *
   * @param accountKey hash of the entered user name
   * @param path device reference or {@link #UNKNOWN_DEVICE}
   * @return the started attempt, or why it may not be checked
   */
  public Start tryStart(String accountKey, String path) {
    Instant now = clock.instant();
    String id = id(accountKey, path);
    String token = UUID.randomUUID().toString();
    if (store.claim(id, token, now, now.plus(LONGEST_CHECK))) {
      return new Start(accountKey, path, token, false);
    }
    Optional<ThrottleState> state = store.find(id);
    boolean waiting =
        state.isPresent() && !stale(state.get(), now) && state.get().nextAllowedAt().isAfter(now);
    return new Start(accountKey, path, null, waiting);
  }

  /**
   * Ends an attempt started with {@link #tryStart}, after its failure or success was recorded. Only
   * its own claim on the path it was started on is released, even if the attempt ran longer than
   * the claim or the session moved to another path meanwhile.
   *
   * @param start the result of {@link #tryStart}
   */
  public void finish(Start start) {
    String token = start.token();
    if (token != null) {
      store.release(id(start.accountKey(), start.path()), token);
    }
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
      // Not removed: a running claim of the path has to stay.
      store.reset(id, now);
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
    store.reset(id(accountKey, path), clock.instant());
  }

  /**
   * Result of {@link #tryStart}.
   *
   * @param accountKey hash of the entered user name
   * @param path the path the attempt was started on
   * @param token identifies the claim of a started attempt, null if not started
   * @param waiting true if not started because of a waiting time, false if another attempt on the
   *     path is being checked
   */
  public record Start(String accountKey, String path, @Nullable String token, boolean waiting) {

    /**
     * Tells whether the attempt may be checked.
     *
     * @return true if started
     */
    public boolean started() {
      return token != null;
    }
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
