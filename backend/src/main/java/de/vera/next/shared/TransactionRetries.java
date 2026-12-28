package de.vera.next.shared;

import com.mongodb.MongoException;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.TransactionException;

/**
 * Repeats a transaction after a write conflict with a concurrent one.
 *
 * <p>MongoDB refuses a transaction at once while another one that changed the same document is
 * still open. The refused one can only succeed after the other has ended, so what counts is how
 * long it is repeated, not how often: a fixed number of attempts was used up within 150 ms and the
 * request ended with 500 whenever the other transaction took longer. Attempts therefore go on for
 * {@link #PATIENCE}.
 *
 * <p>The pause between two attempts grows with their number and is drawn at random ("full jitter"),
 * so concurrent losers do not collide again in step: up to 10, 20, 40, 80 and at most {@value
 * #MAX_PAUSE_MILLIS} milliseconds.
 *
 * <p>An attempt must have no effect outside its transaction, because it may run many times. {@link
 * #run(Supplier)} fits almost always; only an operation that does more than repeat uses {@link
 * #start()}, {@link #transientError(Throwable)} and {@link #pause()} itself.
 */
public final class TransactionRetries {

  /**
   * Time after which a conflict is passed on. Far longer than any transaction of the application
   * takes, and short enough for a person who waits for the answer.
   */
  static final Duration PATIENCE = Duration.ofSeconds(5);

  /** Upper bound of the pause after the first failed attempt, in milliseconds. */
  private static final long FIRST_PAUSE_MILLIS = 10;

  /** Upper bound of every pause, in milliseconds. */
  static final long MAX_PAUSE_MILLIS = 100;

  /** Most doublings of the bound; beyond them it stays at the upper bound anyway. */
  private static final int MAX_DOUBLINGS = 10;

  private final LongSupplier nanoTime;
  private final Sleeper sleeper;
  private final long startedAt;
  private int failedAttempts;

  /**
   * Starts the time of an operation.
   *
   * @param nanoTime the running time in nanoseconds
   * @param sleeper waits
   */
  TransactionRetries(LongSupplier nanoTime, Sleeper sleeper) {
    this.nanoTime = nanoTime;
    this.sleeper = sleeper;
    this.startedAt = nanoTime.getAsLong();
  }

  /** Waits; replaced in tests. */
  @FunctionalInterface
  interface Sleeper {

    /**
     * Waits.
     *
     * @param millis the time in milliseconds
     * @throws InterruptedException if the thread is interrupted
     */
    void sleep(long millis) throws InterruptedException;
  }

  /**
   * Starts the time of an operation; call it right before the first attempt.
   *
   * @return the repetitions of this operation
   */
  public static TransactionRetries start() {
    return new TransactionRetries(System::nanoTime, Thread::sleep);
  }

  /**
   * Runs a transaction and repeats it after transient errors, also those reported at commit.
   *
   * @param <T> the type of the result
   * @param transaction runs the whole transaction once
   * @return the result of the attempt that succeeded
   * @throws DataAccessException if it fails for another reason, or still after {@link #PATIENCE}
   * @throws TransactionException likewise, if beginning or commit failed
   */
  public static <T extends @Nullable Object> T run(Supplier<T> transaction) {
    return start().repeat(transaction);
  }

  /**
   * Runs a transaction without result, like {@link #run(Supplier)}.
   *
   * @param transaction runs the whole transaction once
   */
  public static void run(Runnable transaction) {
    run(() -> {
      transaction.run();
      return true;
    });
  }

  /**
   * Runs a transaction until it succeeds, fails for good or the time is over.
   *
   * @param <T> the type of the result
   * @param transaction runs the whole transaction once
   * @return the result of the attempt that succeeded
   */
  <T extends @Nullable Object> T repeat(Supplier<T> transaction) {
    while (true) {
      try {
        return transaction.get();
      } catch (DataAccessException | TransactionException failure) {
        if (!transientError(failure) || !pause()) {
          throw failure;
        }
      }
    }
  }

  /**
   * Tells whether a failed transaction stored nothing and may be repeated as a whole, above all
   * after a write conflict.
   *
   * @param failure the failure
   * @return whether MongoDB or Spring marked it as transient
   */
  public static boolean transientError(Throwable failure) {
    if (failure instanceof TransientDataAccessException) {
      return true;
    }
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof MongoException mongo
          && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Waits a random time before the next attempt, unless the time is over. An interrupt ends the
   * repetitions and stays set for the caller.
   *
   * @return whether to try again; otherwise the caller passes the conflict on
   */
  public boolean pause() {
    if (nanoTime.getAsLong() - startedAt >= PATIENCE.toNanos()) {
      return false;
    }
    failedAttempts++;
    try {
      sleeper.sleep(ThreadLocalRandom.current().nextLong(1, boundAfter(failedAttempts) + 1));
      return true;
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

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
}
