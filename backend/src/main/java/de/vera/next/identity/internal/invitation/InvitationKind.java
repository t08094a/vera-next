package de.vera.next.identity.internal.invitation;

/** Kind of a code (002 and 003 data-model.md: invitations.kind). */
public enum InvitationKind {

  /** Invitation code of an administrator for a new trusted person (FR-001). */
  INVITATION,

  /** Setup code of the operator for the first administrator (FR-026). */
  SETUP,

  /**
   * Reset code of an administrator or the operator for exactly one existing account (003 FR-010);
   * never accepted by the account creation.
   */
  RESET
}
