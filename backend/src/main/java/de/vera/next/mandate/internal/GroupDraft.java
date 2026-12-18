package de.vera.next.mandate.internal;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * The checked fields of a position group as entered (spec 015 FR-002, spec 016 FR-007).
 *
 * @param insuredSum the field name of the insured sum
 * @param kind the kind, allowed for the sum
 * @param name the name
 * @param sortOrder the sort order, optional; always empty under the household contents
 * @param buildingId the building of a room under the household contents, else empty
 */
public record GroupDraft(
    String insuredSum,
    GroupKind kind,
    String name,
    @Nullable Integer sortOrder,
    @Nullable String buildingId) {

  /**
   * Builds the stored group.
   *
   * @param id the group ID
   * @param createdAt time of creation
   * @return the group
   */
  public PositionGroup toGroup(String id, Instant createdAt) {
    return new PositionGroup(id, insuredSum, kind, name, sortOrder, createdAt, buildingId);
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "GroupDraft[redacted]";
  }
}
