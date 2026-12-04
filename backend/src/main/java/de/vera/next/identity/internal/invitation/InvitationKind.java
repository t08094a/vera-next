package de.vera.next.identity.internal.invitation;

/** Kind of a code (002 data-model.md: invitations.kind). */
public enum InvitationKind {

  /** Invitation code of an administrator for a new trusted person (FR-001). */
  INVITATION,

  /** Setup code of the operator for the first administrator (FR-026). */
  SETUP
}
