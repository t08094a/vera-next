package de.vera.next.monitoring.internal;

import de.vera.next.shared.DownloadMonitor;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Counts the results of the downloads as {@code vera.downloads} (035 FR-002, data-model.md). Every
 * combination exists from the start with 0, so the first result is already visible as an increase.
 */
@Component
class DownloadCounters implements DownloadMonitor {

  private final MeterRegistry meters;

  /**
   * Creates the counters.
   *
   * @param meters the metrics
   */
  DownloadCounters(MeterRegistry meters) {
    this.meters = meters;
    for (Source source : Source.values()) {
      for (Outcome outcome : Outcome.values()) {
        counter(source, outcome);
      }
    }
  }

  /**
   * Counts a finished attempt.
   *
   * @param source what was downloaded
   * @param outcome how the attempt ended
   */
  @Override
  public void finished(Source source, Outcome outcome) {
    counter(source, outcome).increment();
  }

  /**
   * The counter of a result; the registry returns the existing one.
   *
   * @param source what was downloaded
   * @param outcome how the attempt ended
   * @return the counter
   */
  private Counter counter(Source source, Outcome outcome) {
    return Counter.builder("vera.downloads")
        .description("Finished downloads by source and result")
        .tag("source", source.name().toLowerCase(Locale.ROOT))
        .tag("outcome", outcome.name().toLowerCase(Locale.ROOT))
        .register(meters);
  }
}
