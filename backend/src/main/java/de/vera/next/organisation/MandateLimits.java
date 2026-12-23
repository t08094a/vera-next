package de.vera.next.organisation;

/**
 * Limits of mandates that administrators maintain with the check limits (024, Jochen 2026-12-23).
 */
public interface MandateLimits {

  /**
   * The most positions of a mandate.
   *
   * @return 100 to 10000; 5000 until an administrator changes it
   */
  int maxPositions();

  /**
   * The first number of new mandates; mandates taken over from the old system keep their number.
   *
   * @return 10000 to 99999; 30000 until an administrator changes it
   */
  int firstMandateNumber();
}
