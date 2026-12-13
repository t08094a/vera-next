package de.vera.next.mandate.internal;

/** Type of a vehicle position (spec 010 FR-011). */
public enum VehicleType {
  /** Pkw. */
  CAR,
  /** Lkw. */
  TRUCK,
  /** Traktor oder Zugmaschine. */
  TRACTOR,
  /** Anhänger. */
  TRAILER,
  /** Selbstfahrende Arbeitsmaschine. */
  SELF_PROPELLED_MACHINE,
  /** Motorrad. */
  MOTORCYCLE,
  /** Sonstiges. */
  OTHER
}
