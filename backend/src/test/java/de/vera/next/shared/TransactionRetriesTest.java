package de.vera.next.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Unit tests of the pause between attempts after a write conflict. */
class TransactionRetriesTest {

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

  /** The pause really waits, but not longer than the bound plus scheduling. */
  @Test
  @DisplayName("Pause wartet, aber nicht länger als die Obergrenze")
  void pausesWithinBound() {
    long start = System.nanoTime();

    TransactionRetries.pauseAfter(1);

    long millis = (System.nanoTime() - start) / 1_000_000;
    assertThat(millis).isBetween(0L, 1_000L);
  }

  /** An interrupt ends the pause and stays set for the caller. */
  @Test
  @DisplayName("Unterbrechung beendet die Pause und bleibt gesetzt")
  void keepsInterrupt() {
    Thread.currentThread().interrupt();
    try {
      TransactionRetries.pauseAfter(5);

      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }
}
