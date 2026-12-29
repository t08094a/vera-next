package de.vera.next.mandate;

/** Why mandates go to another trusted person (049 FR-003). Fixed, so no text names a person. */
public enum TransferReason {
  /** The member wishes it. */
  MEMBER_REQUEST,
  /** The member moved. */
  MEMBER_MOVED,
  /** Somebody succeeds the trusted person. */
  SUCCESSION,
  /** The trusted person cannot act any more. */
  ABSENCE,
  /** Any other reason. */
  OTHER
}
