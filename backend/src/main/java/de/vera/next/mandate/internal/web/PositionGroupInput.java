package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * A position group as sent over HTTP (contracts/openapi.yaml: PositionGroupInput, spec 015 FR-002).
 * Every value is unchecked text or {@code null}. {@link #toString()} names no values.
 *
 * @param insuredSum the field name of the insured sum
 * @param kind the kind
 * @param name the name
 * @param sortOrder the sort order, integer text
 */
public record PositionGroupInput(
    @Nullable String insuredSum,
    @Nullable String kind,
    @Nullable String name,
    @Nullable String sortOrder) {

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
