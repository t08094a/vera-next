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
   * Stores a counter.
   *
   * @param state the counter
   */
  void save(ThrottleState state);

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
