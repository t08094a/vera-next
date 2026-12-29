package de.vera.next.reference;

import java.util.List;

/**
 * The adopted prices for grain (docs/adr/0035), only to tell how prices have changed. They are
 * never taken over into a mandate (014 FR-014).
 */
public interface GrainPrices {

  /**
   * Returns the adopted issues.
   *
   * @return the issues, the newest month first; empty while the fetch is switched off
   */
  List<GrainPriceIssue> issues();
}
