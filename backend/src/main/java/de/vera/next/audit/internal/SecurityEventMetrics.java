package de.vera.next.audit.internal;

import de.vera.next.audit.SecurityEventType;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Counts security events by type, and those the database refused (035 FR-001, FR-003). Carries the
 * type only, never account, address or mandate. All counters exist from the start with 0, so the
 * first event is already visible as an increase.
 */
@Component
class SecurityEventMetrics {

  private final MeterRegistry meters;
  private final Counter unrecorded;

  /**
   * Creates the counters.
   *
   * @param meters the metrics
   */
  SecurityEventMetrics(MeterRegistry meters) {
    this.meters = meters;
    for (SecurityEventType type : SecurityEventType.values()) {
      counter(type);
    }
    this.unrecorded =
        Counter.builder("vera.security.events.unrecorded")
            .description("Security events the database refused")
            .register(meters);
  }

  /**
   * Counts a stored event.
   *
   * @param type its type
   */
  void recorded(SecurityEventType type) {
    counter(type).increment();
  }

  /** Counts an event that could not be stored. */
  void notRecorded() {
    unrecorded.increment();
  }

  /**
   * The counter of a type; the registry returns the existing one.
   *
   * @param type the type
   * @return the counter
   */
  private Counter counter(SecurityEventType type) {
    return Counter.builder("vera.security.events")
        .description("Stored security events by type")
        .tag("type", type.name())
        .register(meters);
  }
}
