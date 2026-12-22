package de.vera.next.mandate.internal;

import java.math.BigDecimal;

/**
 * Kind of a version, derived from the total insured sum against the previous version (020 FR-009;
 * data-model.md: MandateVersion.kind).
 */
public enum VersionKind {
  /** Version 1. */
  NEW,
  /** The total is higher than in the previous version. */
  INCREASE,
  /** The total is lower than in the previous version. */
  DECREASE,
  /** The total is unchanged. */
  DATA_CHANGE;

  /**
   * Derives the kind.
   *
   * @param number the number of the version
   * @param previous the total of the previous version
   * @param current the total of this version
   * @return the kind
   */
  public static VersionKind of(int number, BigDecimal previous, BigDecimal current) {
    if (number == 1) {
      return NEW;
    }
    int comparison = current.compareTo(previous);
    if (comparison > 0) {
      return INCREASE;
    }
    return comparison < 0 ? DECREASE : DATA_CHANGE;
  }
}
