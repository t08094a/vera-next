package de.vera.next.mandate;

import java.time.Instant;

/**
 * A trusted person closed a version of an insurance certificate (046 FR-005; research R1).
 * Published synchronously in the transaction that stores the version, so whatever a listener stores
 * exists together with the version or not at all; a listener that fails refuses the closing. Not
 * published for versions VERA creates itself at start-up.
 *
 * @param mandateId the mandate
 * @param versionNumber the number of the closed version
 * @param kind what the version means for the insured
 * @param closedAt when it was closed
 */
public record VersionClosed(String mandateId, int versionNumber, Kind kind, Instant closedAt) {

  /** What a closed version means (020 FR-009). */
  public enum Kind {
    /** Version 1 of a new mandate. */
    NEW_MANDATE,
    /** Version 1 of a mandate taken over from the old system (024). */
    TAKEN_OVER,
    /** The total is higher than before. */
    INCREASE,
    /** The total is lower than before. */
    DECREASE,
    /** The total is unchanged. */
    DATA_CHANGE
  }
}
