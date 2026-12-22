package de.vera.next.audit;

import de.vera.next.protection.WrappedDataKey;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * One entry of the change log (FR-033, data-model.md: change_log).
 *
 * <p>The rules of the data model are checked on construction, so an inconsistent entry can never be
 * written: values need the data key of the mandate; deletion and objection carry field names only
 * (FR-067); details are reserved for objections; only the archiving may have the system as actor.
 *
 * @param actor user or system
 * @param subjectType kind of the changed object, for example {@code MANDATE}
 * @param subjectId ID of the changed object
 * @param action kind of change
 * @param changes changed fields; at least one
 * @param valueKey data key of the mandate; required if any value is present
 * @param details only for {@link ChangeAction#OBJECTED}: handover and receipt date
 * @param occurredAt time of the change
 */
public record ChangeRecord(
    ChangeActor actor,
    String subjectType,
    String subjectId,
    ChangeAction action,
    List<FieldChange> changes,
    @Nullable WrappedDataKey valueKey,
    Map<String, String> details,
    Instant occurredAt) {

  /** Actions that record field names but no values (FR-067). */
  private static final Set<ChangeAction> WITHOUT_VALUES =
      EnumSet.of(ChangeAction.DELETED, ChangeAction.OBJECTED);

  /**
   * Actions the system may record without user: the archiving, and version 1 of mandates that
   * existed before the versioning (020 research R8).
   */
  private static final Set<ChangeAction> SYSTEM_ACTIONS =
      EnumSet.of(ChangeAction.ARCHIVED, ChangeAction.VERSION_CLOSED);

  /**
   * Checks the rules of the data model and copies the collections.
   *
   * @param actor user or system
   * @param subjectType kind of the changed object
   * @param subjectId ID of the changed object
   * @param action kind of change
   * @param changes changed fields
   * @param valueKey data key of the mandate
   * @param details details of an objection
   * @param occurredAt time of the change
   */
  public ChangeRecord {
    if (subjectType.isBlank() || subjectId.isBlank()) {
      throw new IllegalArgumentException("Subject type and ID are required");
    }
    if (changes.isEmpty()) {
      throw new IllegalArgumentException("A change log entry names at least one field");
    }
    if (actor.isSystem() && !SYSTEM_ACTIONS.contains(action)) {
      throw new IllegalArgumentException(
          "Only the archiving and version 1 of existing mandates are recorded without user");
    }
    boolean hasValues = changes.stream().anyMatch(FieldChange::hasValues);
    if (hasValues && WITHOUT_VALUES.contains(action)) {
      throw new IllegalArgumentException(action + " records field names only");
    }
    if (hasValues && valueKey == null) {
      throw new IllegalArgumentException("Values need the data key of the mandate");
    }
    if (!details.isEmpty() && action != ChangeAction.OBJECTED) {
      throw new IllegalArgumentException("Details are recorded for objections only");
    }
    changes = List.copyOf(changes);
    details = Map.copyOf(details);
  }

  /**
   * Tells whether the entry carries values to encrypt.
   *
   * @return true if any field change has a value
   */
  public boolean hasValues() {
    return changes.stream().anyMatch(FieldChange::hasValues);
  }

  /**
   * Returns the names of the changed fields in order.
   *
   * @return the field names
   */
  public List<String> fieldNames() {
    return changes.stream().map(FieldChange::field).toList();
  }
}
