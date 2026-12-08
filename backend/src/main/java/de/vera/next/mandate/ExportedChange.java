package de.vera.next.mandate;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * One change of a field in the history of an exported mandate (005 FR-006).
 *
 * @param occurredAt time of the change
 * @param action the action of the change log, for example {@code UPDATED}
 * @param field path of the field, as in the change log
 * @param oldValue the value before, or null
 * @param newValue the value after, or null
 */
public record ExportedChange(
    Instant occurredAt,
    String action,
    String field,
    @Nullable String oldValue,
    @Nullable String newValue) {

  /**
   * Hides the values.
   *
   * @return time, action and field only
   */
  @Override
  public String toString() {
    return "ExportedChange[" + occurredAt + ", " + action + ", " + field + "]";
  }
}
