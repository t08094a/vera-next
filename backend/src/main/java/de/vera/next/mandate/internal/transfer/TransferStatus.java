package de.vera.next.mandate.internal.transfer;

/** Where a transfer stands (049 data-model.md: Übergänge). Only an open one can change. */
public enum TransferStatus {
  /** Offered; the former trusted person stays responsible. */
  OPEN,
  /** The new trusted person accepted and is responsible. */
  ACCEPTED,
  /** The new trusted person refused. */
  REFUSED,
  /** The offer was taken back. */
  WITHDRAWN
}
