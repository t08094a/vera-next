package de.vera.next.mandate;

/** Rules of the retention run for mandates (spec 004; research R3). */
public enum DueRule {
  /** Delete the data without retention duty from mandate and change log (1.1. X+4, FR-003). */
  REDUCE,
  /** Restrict the processing (1.1. X+4, only with export, FR-010, FR-010a). */
  RESTRICT,
  /** Delete mandate and change log completely, keep a tombstone (1.1. X+11, FR-006, FR-007). */
  ERASE,
  /** Remove the change log left by an erroneous or objected mandate (FR-012). */
  ERASE_RESIDUE
}
