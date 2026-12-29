package de.vera.next.mandate.internal.transfer;

/** Why a mandate does not change hands (049 data-model.md: Hinderungsgründe). */
public enum Obstacle {
  /** A version of it is open. */
  OPEN_VERSION,
  /** The former trusted person has a draft with input she did not save. */
  DRAFT,
  /** It is part of an open offer. */
  OFFERED,
  /** At the acceptance it was deleted, restricted or no longer hers. */
  NOT_AVAILABLE
}
