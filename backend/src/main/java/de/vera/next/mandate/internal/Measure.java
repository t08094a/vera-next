package de.vera.next.mandate.internal;

import java.math.BigDecimal;
import java.util.Map;

/**
 * The measure of a position with its unit (spec 011 FR-020 to FR-023). It describes the position
 * and changes neither amount nor quantity nor the sum.
 *
 * @param value the value, greater than 0, at most three decimal places, without trailing zeros
 * @param unit the unit
 */
public record Measure(BigDecimal value, MeasureUnit unit) {

  /** Most decimal places of a measure. */
  private static final int MAX_SCALE = 3;

  /**
   * Checks the value and removes trailing zeros.
   *
   * @throws IllegalArgumentException if the value is not greater than 0 or has more than three
   *     decimal places
   */
  public Measure {
    if (value.signum() <= 0) {
      throw new IllegalArgumentException("Measure greater than 0 (011 FR-021)");
    }
    value = value.stripTrailingZeros();
    if (value.scale() > MAX_SCALE) {
      throw new IllegalArgumentException("At most three decimal places (011 FR-021)");
    }
    if (value.scale() < 0) {
      value = value.setScale(0);
    }
  }

  /**
   * Adds the values to a map of field paths.
   *
   * @param values the target
   * @param prefix the path of the measure, ending with a dot
   */
  void putValues(Map<String, String> values, String prefix) {
    values.put(prefix + "value", value.toPlainString());
    values.put(prefix + "unit", unit.name());
  }

  /**
   * Hides the value.
   *
   * @return the type name only
   */
  @Override
  public String toString() {
    return "Measure[redacted]";
  }
}
