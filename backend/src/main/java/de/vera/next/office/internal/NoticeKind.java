package de.vera.next.office.internal;

import de.vera.next.mandate.VersionClosed;

/** What a notice reports (046 data-model.md: Arten). */
public enum NoticeKind {
  /** Version 1 of a new mandate. */
  NEW_MANDATE,
  /** Version 1 of a mandate taken over from the old system. */
  TAKEN_OVER,
  /** A version with a higher total. */
  INCREASE,
  /** A version with a lower total. */
  DECREASE,
  /** A version with the same total. */
  DATA_CHANGE,
  /** A termination or exclusion was recorded or changed. */
  TERMINATED,
  /** A termination was revoked or recorded by mistake. */
  TERMINATION_LIFTED,
  /** The mandate was deleted after an objection or as an erroneous creation. */
  MANDATE_REMOVED,
  /** Mandates were handed over to another trusted person (049 FR-019). */
  TRANSFERRED;

  /**
   * The kind of a closed version.
   *
   * @param kind what the version means
   * @return the kind of the notice
   */
  static NoticeKind of(VersionClosed.Kind kind) {
    return switch (kind) {
      case NEW_MANDATE -> NEW_MANDATE;
      case TAKEN_OVER -> TAKEN_OVER;
      case INCREASE -> INCREASE;
      case DECREASE -> DECREASE;
      case DATA_CHANGE -> DATA_CHANGE;
    };
  }
}
