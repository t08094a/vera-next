package de.vera.next.mandate.internal;

import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * A group of positions under one insured sum, such as a room or a stable (spec 015 FR-001, FR-002;
 * data-model.md: PositionGroup), part of the encrypted content. {@link #toString()} names no
 * values.
 *
 * @param id the ID, 22 characters Base64url
 * @param insuredSum the field name of the insured sum the group belongs to
 * @param kind the kind, allowed for the sum
 * @param name the name, unique under the sum without regard to case
 * @param sortOrder the sort order, optional
 * @param createdAt time of creation, for the order on equal sort keys
 */
public record PositionGroup(
    String id,
    String insuredSum,
    GroupKind kind,
    String name,
    @Nullable Integer sortOrder,
    Instant createdAt) {

  /** Most groups of a mandate (015 FR-010). */
  public static final int MAX_GROUPS = 50;

  /**
   * Checks that the kind fits the sum.
   *
   * @throws IllegalArgumentException if it does not
   */
  public PositionGroup {
    if (!kind.allowedFor(insuredSum)) {
      throw new IllegalArgumentException("Group kind not allowed for the sum");
    }
  }

  /**
   * Adds the values for the change log.
   *
   * @param values the target
   */
  void putValues(Map<String, String> values) {
    String prefix = "groups." + id + ".";
    values.put(prefix + "insuredSum", insuredSum);
    values.put(prefix + "kind", kind.name());
    values.put(prefix + "name", name);
    if (sortOrder != null) {
      values.put(prefix + "sortOrder", sortOrder.toString());
    }
  }

  /**
   * Hides all values.
   *
   * @return the ID only
   */
  @Override
  public String toString() {
    return "PositionGroup[id=" + id + "]";
  }
}
