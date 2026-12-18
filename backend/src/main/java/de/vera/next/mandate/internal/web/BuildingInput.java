package de.vera.next.mandate.internal.web;

import org.jspecify.annotations.Nullable;

/**
 * A building as sent over HTTP (contracts/openapi.yaml: BuildingInput, spec 016 FR-006). The value
 * is unchecked text or {@code null}. {@link #toString()} names no values.
 *
 * @param name the name
 */
public record BuildingInput(@Nullable String name) {

  /**
   * Hides the name.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "BuildingInput[redacted]";
  }
}
