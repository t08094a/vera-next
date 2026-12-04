package de.vera.next.shared;

import java.time.Instant;

/**
 * Usage limits per trusted person (FR-056). Implemented in module {@code web}.
 *
 * <p>Changing operations call {@link #consume} inside their transaction, so a use counts only if
 * the change is stored. Reads call it before data is returned. {@link #requireAvailable} checks the
 * limit beforehand without counting.
 */
public interface UsageLimiter {

  /**
   * Counts one use.
   *
   * @param user the trusted person
   * @param kind the kind of use
   * @return the time the use was counted at, for {@link #release}
   * @throws UsageLimitExceededException if the limit of the current time window is exhausted; then
   *     nothing is counted once the surrounding transaction rolls back
   */
  Instant consume(UserId user, UsageKind kind);

  /**
   * Checks without counting that one more use is possible. Lets an operation stop before it spends
   * something that cannot be given back, such as a mandate number (research R8).
   *
   * @param user the trusted person
   * @param kind the kind of use
   * @throws UsageLimitExceededException if the limit of the current time window is reached
   */
  void requireAvailable(UserId user, UsageKind kind);

  /**
   * Gives back one use taken with {@link #consume} when the action was not carried out; taken from
   * the time window it was counted in, also after the window ended.
   *
   * @param user the user
   * @param kind the kind of action
   * @param countedAt the time {@link #consume} returned
   */
  void release(UserId user, UsageKind kind, Instant countedAt);
}
