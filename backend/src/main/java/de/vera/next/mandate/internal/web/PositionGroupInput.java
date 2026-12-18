package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * A position group as sent over HTTP (contracts/openapi.yaml: PositionGroupInput, spec 015 FR-002,
 * spec 016 FR-007). Every value is unchecked text or {@code null}. {@link #toString()} names no
 * values.
 *
 * @param insuredSum the field name of the insured sum
 * @param kind the kind
 * @param name the name
 * @param sortOrder the sort order, integer text; not allowed under the household contents (016)
 * @param buildingId the building of a room under the household contents (016)
 */
public record PositionGroupInput(
    @Nullable String insuredSum,
    @Nullable String kind,
    @Nullable String name,
    @Nullable String sortOrder,
    @Nullable String buildingId) {

  /**
   * A group without building, as under every sum but the household contents.
   *
   * @param insuredSum the field name of the insured sum
   * @param kind the kind
   * @param name the name
   * @param sortOrder the sort order, integer text
   */
  public PositionGroupInput(
      @Nullable String insuredSum,
      @Nullable String kind,
      @Nullable String name,
      @Nullable String sortOrder) {
    this(insuredSum, kind, name, sortOrder, null);
  }

  /**
   * Hides all values.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "PositionGroupInput[redacted]";
  }
}
