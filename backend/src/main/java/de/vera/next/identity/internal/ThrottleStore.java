package de.vera.next.identity.internal;

import java.time.Instant;
import java.util.Optional;

/** Storage of the failure counters (data-model.md: login_throttles). */
public interface ThrottleStore {

  /**
   * Finds a counter.
   *
   * @param id the counter ID
   * @return the counter, if present
   */
  Optional<ThrottleState> find(String id);

  /**
   * Extends the waiting time of a counter to the given time, never shortening it, without changing
   * the failures.
   *
   * @param id the counter ID
   * @param until the end of the waiting time
   */
  void extendWait(String id, Instant until);

  /**
   * Claims a path for one attempt in one atomic step: only outside a waiting time and if no other
   * attempt holds the path; creates the counter if needed.
   *
   * @param id the counter ID
   * @param now the current time
   * @param until end of the claim, if it is never released
   * @return true if claimed, false during a waiting time or another attempt
   */
  boolean claim(String id, Instant now, Instant until);

  /**
   * Releases the claim of a path.
   *
   * @param id the counter ID
   */
  void release(String id);

  /**
   * Removes a counter.
   *
   * @param id the counter ID
   */
  void delete(String id);

  /**
   * Increases the failures atomically, creating the counter if needed.
   *
   * @param id the counter ID
   * @param now time of the failure
   * @param expireAt new expiry of the counter
   * @return the counter after the increase
   */
  ThrottleState increment(String id, Instant now, Instant expireAt);
}
