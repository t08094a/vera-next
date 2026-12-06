package de.vera.next.shared;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Pause before repeating a transaction after a write conflict with a concurrent one.
 *
 * <p>Repeating at once lets the losing transaction use up its attempts while the winning one is
 * still running; the request then fails although a later attempt would succeed (003
 * ResetConcurrencyIT, 001 CreateMandateIT). The pause grows with the attempt and is drawn at random
 * ("full jitter"), so concurrent losers do not collide again in step: up to 10, 20, 40, 80 and at
 * most {@value #MAX_PAUSE_MILLIS} milliseconds.
 */
public final class TransactionRetries {

  /** Upper bound of the pause after the first failed attempt, in milliseconds. */
  private static final long FIRST_PAUSE_MILLIS = 10;

  /** Upper bound of every pause, in milliseconds. */
  static final long MAX_PAUSE_MILLIS = 100;

  /** Most doublings of the bound; beyond them it stays at the upper bound anyway. */
  private static final int MAX_DOUBLINGS = 10;

  /** Not instantiable. */
  private TransactionRetries() {}

  /**
   * Returns the upper bound of the pause after a failed attempt.
   *
   * @param failedAttempt the number of the failed attempt, starting at 1
   * @return the bound in milliseconds
   */
  static long boundAfter(int failedAttempt) {
    int doublings = Math.clamp(failedAttempt - 1L, 0, MAX_DOUBLINGS);
    return Math.min(MAX_PAUSE_MILLIS, FIRST_PAUSE_MILLIS << doublings);
  }

  /**
   * Waits a random time before the next attempt. An interrupt ends the pause early and stays set,
   * so the next attempt can still run and the caller sees the interrupt.
   *
   * @param failedAttempt the number of the failed attempt, starting at 1
   */
  public static void pauseAfter(int failedAttempt) {
    try {
      Thread.sleep(ThreadLocalRandom.current().nextLong(1, boundAfter(failedAttempt) + 1));
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
  }
}
