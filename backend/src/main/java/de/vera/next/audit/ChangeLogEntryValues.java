package de.vera.next.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A change log entry with its decrypted values, for an export (005 FR-006).
 *
 * @param id the entry
 * @param occurredAt time of the change
 * @param action the action
 * @param changes the changed fields with values; empty if the values were removed (004, 001 FR-067)
 * @param valuesRemoved whether the entry has no values any more
 */
public record ChangeLogEntryValues(
    UUID id,
    Instant occurredAt,
    ChangeAction action,
    List<FieldChange> changes,
    boolean valuesRemoved) {

  /**
   * Copies the changes.
   *
   * @param id the entry
   * @param occurredAt the time
   * @param action the action
   * @param changes the changes
   * @param valuesRemoved whether without values
   */
  public ChangeLogEntryValues {
    changes = List.copyOf(changes);
  }

  /**
   * Hides the values.
   *
   * @return time, action and number of changes
   */
  @Override
  public String toString() {
    return "ChangeLogEntryValues[" + occurredAt + ", " + action + ", " + changes.size() + "]";
  }
}
