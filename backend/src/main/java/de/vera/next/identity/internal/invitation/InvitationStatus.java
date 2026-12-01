package de.vera.next.identity.internal.invitation;

/** Status of a code (002 data-model.md: invitations.status). */
public enum InvitationStatus {

  /** Not used yet; valid until {@code expiresAt}. */
  OPEN,

  /** Used by a completed account creation. */
  USED,

  /** Revoked by an administrator, or replaced setup code. */
  REVOKED,

  /** Expired unused. */
  EXPIRED
}
