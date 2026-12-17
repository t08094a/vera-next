package de.vera.next.mandate.internal;

/**
 * Kind of an insurance position (spec 010 FR-010, research R8).
 *
 * <p>A new kind is a new constant with its own details record; stored positions stay unchanged.
 */
public enum PositionKind {
  /** A position without further details. */
  GENERAL,
  /** A vehicle with its registration details ({@link VehicleDetails}). */
  VEHICLE,
  /** A machine with its manufacturer details ({@link MachineDetails}), spec 011. */
  MACHINE,
  /**
   * A harvest value with crop type and inputs ({@link HarvestDetails}), only under Erntewerte
   * (014).
   */
  HARVEST
}
