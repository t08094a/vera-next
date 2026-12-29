package de.vera.next.catalog.internal;

/** The state of a proposal (048 data-model.md); every state but {@link #OPEN} is final. */
enum ProposalStatus {
  /** Waits for a decision. */
  OPEN,
  /** Became a new template. */
  ACCEPTED,
  /** Answered with a template that existed already. */
  MERGED,
  /** Refused with a reason. */
  REJECTED
}
