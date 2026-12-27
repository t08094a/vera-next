package de.vera.next.monitoring.internal;

import static org.assertj.core.api.Assertions.assertThat;

import de.vera.next.shared.DownloadMonitor.Outcome;
import de.vera.next.shared.DownloadMonitor.Source;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Counters of the results of the downloads (035 FR-002, data-model.md). */
class DownloadCountersTest {

  private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
  private final DownloadCounters counters = new DownloadCounters(meters);

  /**
   * The count of one result.
   *
   * @param source the source label
   * @param outcome the outcome label
   * @return the count
   */
  private double count(String source, String outcome) {
    return meters
        .get("vera.downloads")
        .tag("source", source)
        .tag("outcome", outcome)
        .counter()
        .count();
  }

  /** Every combination exists with 0, so the first result is visible as an increase. */
  @Test
  @DisplayName("jede Quelle mit jedem Ergebnis ist ab Start mit 0 vorhanden")
  void startsAtZero() {
    assertThat(meters.get("vera.downloads").counters())
        .hasSize(Source.values().length * Outcome.values().length)
        .allMatch(counter -> counter.count() == 0);
  }

  /** A result raises only its own counter. */
  @Test
  @DisplayName("ein Ergebnis zählt nur bei seiner Quelle")
  void countsResult() {
    counters.finished(Source.BANK_DIRECTORY, Outcome.UNREACHABLE);

    assertThat(count("bank_directory", "unreachable")).isEqualTo(1);
    assertThat(count("reference_yields", "unreachable")).isZero();
    assertThat(count("bank_directory", "adopted")).isZero();
  }
}
