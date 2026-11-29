package de.vera.next.mandate.internal;

import de.vera.next.audit.FieldChange;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Values of a mandate for the change log and the comparison of two states (FR-033, data-model.md:
 * change_log).
 *
 * <p>A change is logged with the changed fields only, with old and new value, including the totals
 * kept by the system. A removed value, such as the bank account after switching off the direct
 * debit (FR-070), appears with empty new value.
 */
final class MandateChanges {

  /** Utility class. */
  private MandateChanges() {}

  /**
   * All values of a state by field path, including handover date and totals.
   *
   * @param stored content and totals
   * @param documentsHandedOverOn the handover date
   * @return field path to value as text, missing values left out
   */
  static Map<String, String> values(
      StoredContent stored, @Nullable LocalDate documentsHandedOverOn) {
    Map<String, String> values = new LinkedHashMap<>(stored.content().values());
    if (documentsHandedOverOn != null) {
      values.put("documentsHandedOverOn", documentsHandedOverOn.toString());
    }
    values.put("totalSumNew", MandateContent.plain(stored.totals().totalSumNew()));
    values.put("totalSumPrevious", MandateContent.plain(stored.totals().totalSumPrevious()));
    return values;
  }

  /**
   * The fields whose values differ.
   *
   * @param before values before
   * @param after values after
   * @return one change per differing field, in field order; empty if nothing changed
   */
  static List<FieldChange> between(Map<String, String> before, Map<String, String> after) {
    Set<String> fields = new LinkedHashSet<>(before.keySet());
    fields.addAll(after.keySet());
    List<FieldChange> changes = new ArrayList<>();
    for (String field : fields) {
      String old = before.get(field);
      String now = after.get(field);
      if (!Objects.equals(old, now)) {
        changes.add(new FieldChange(field, old, now));
      }
    }
    return changes;
  }
}
