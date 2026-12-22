package de.vera.next.organisation;

/** Rules for the versions of the insurance certificate set by administrators (020 FR-019). */
public interface VersionRules {

  /**
   * How many months the valid-from date of a version from version 2 may lie in the future.
   *
   * @return the months, from 1 to 36; 12 until an administrator changes it
   */
  int validFromMaxMonths();

  /**
   * The limit of the line „Schlepper über …“ on the insurance certificate (021 FR-017).
   *
   * @return the amount in euros with two decimals; 50000.00 until an administrator changes it
   */
  java.math.BigDecimal tractorValueLimit();
}
