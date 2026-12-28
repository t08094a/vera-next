package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mongodb.MongoException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.transaction.TransactionSystemException;

/** Unit tests of the repetitions after a write conflict, with a clock that only pauses advance. */
class TransactionRetriesTest {

  /** Running time in nanoseconds. */
  private long time = 42;

  private final AtomicInteger attempts = new AtomicInteger();

  private final TransactionRetries retries =
      new TransactionRetries(() -> time, millis -> time += Duration.ofMillis(millis).toNanos());

  /** A concurrent transaction may take seconds; the operation still succeeds (regression). */
  @Test
  @DisplayName("Schreibkonflikt über 4 Sekunden: wiederholt, bis es gelingt")
  void outlastsSlowTransaction() {
    long end = time + Duration.ofSeconds(4).toNanos();

    String result =
        retries.repeat(() -> {
          attempts.incrementAndGet();
          if (time < end) {
            throw writeConflict();
          }
          return "stored";
        });

    assertThat(result).isEqualTo("stored");
    assertThat(attempts).hasValueGreaterThan(5);
  }

  /** A conflict that never ends is passed on after the fixed time, not later. */
  @Test
  @DisplayName("nicht endender Konflikt: nach 5 Sekunden weitergegeben")
  void givesUpAfterPatience() {
    long start = time;

    assertThatThrownBy(() ->
            retries.repeat(() -> {
              throw writeConflict();
            }))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(Duration.ofNanos(time - start))
        .isBetween(
            TransactionRetries.PATIENCE,
            TransactionRetries.PATIENCE.plusMillis(TransactionRetries.MAX_PAUSE_MILLIS));
  }

  /** Duplicates and other failures are passed on at once. */
  @Test
  @DisplayName("andere Fehler werden nicht wiederholt")
  void otherFailuresNotRepeated() {
    assertThatThrownBy(() ->
            TransactionRetries.run(() -> {
              attempts.incrementAndGet();
              throw new DuplicateKeyException("exists");
            }))
        .isInstanceOf(DuplicateKeyException.class);
    assertThat(attempts).hasValue(1);
  }

  /** A transaction without result is repeated too, also if only its commit failed. */
  @Test
  @DisplayName("vorübergehender Fehler beim Commit: wiederholt")
  void repeatsFailedCommit() {
    TransactionRetries.run(() -> {
      if (attempts.incrementAndGet() == 1) {
        throw new TransactionSystemException("commit", labelled());
      }
    });

    assertThat(attempts).hasValue(2);
  }

  /** What counts as transient: the label of MongoDB anywhere in the chain, or Spring's type. */
  @Test
  @DisplayName("vorübergehend sind Fehler mit dem Kennzeichen von MongoDB oder dem Typ von Spring")
  void recognizesTransientErrors() {
    assertThat(TransactionRetries.transientError(writeConflict())).isTrue();
    assertThat(TransactionRetries.transientError(new TransientDataAccessResourceException("x")))
        .isTrue();
    assertThat(TransactionRetries.transientError(new DuplicateKeyException("x"))).isFalse();
    assertThat(
            TransactionRetries.transientError(
                new TransactionSystemException("commit", new MongoException(13, "Unauthorized"))))
        .isFalse();
  }

  /** The bound doubles from 10 ms and stays at 100 ms. */
  @Test
  @DisplayName("Obergrenze der Pause wächst von 10 auf höchstens 100 ms")
  void boundGrowsUpToLimit() {
    assertThat(TransactionRetries.boundAfter(1)).isEqualTo(10);
    assertThat(TransactionRetries.boundAfter(2)).isEqualTo(20);
    assertThat(TransactionRetries.boundAfter(3)).isEqualTo(40);
    assertThat(TransactionRetries.boundAfter(4)).isEqualTo(80);
    assertThat(TransactionRetries.boundAfter(5)).isEqualTo(TransactionRetries.MAX_PAUSE_MILLIS);
    assertThat(TransactionRetries.boundAfter(Integer.MAX_VALUE))
        .isEqualTo(TransactionRetries.MAX_PAUSE_MILLIS);
    assertThat(TransactionRetries.boundAfter(0)).isEqualTo(10);
  }

  /** An interrupt ends the repetitions and stays set for the caller. */
  @Test
  @DisplayName("Unterbrechung beendet die Wiederholungen und bleibt gesetzt")
  void keepsInterrupt() {
    Thread.currentThread().interrupt();
    try {
      assertThat(TransactionRetries.start().pause()).isFalse();

      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }

  /**
   * An error of MongoDB with the label for transactions that may be repeated.
   *
   * @return the error
   */
  private static MongoException labelled() {
    MongoException conflict = new MongoException(112, "WriteConflict");
    conflict.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
    return conflict;
  }

  /**
   * A write conflict as Spring reports it.
   *
   * @return the conflict
   */
  private static DataIntegrityViolationException writeConflict() {
    return new DataIntegrityViolationException("WriteConflict", labelled());
  }
}
