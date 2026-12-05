package de.vera.next.identity.internal.invitation;

/** Status of a code (002 and 003 data-model.md: invitations.status). */
public enum InvitationStatus {

  /** Not used yet; valid until {@code expiresAt}. */
  OPEN,

  /** Used by a completed account creation or reset. */
  USED,

  /** Revoked by an administrator, or replaced setup code. */
  REVOKED,

  /** Expired unused. */
  EXPIRED,

  /** Reset code replaced by a newer one for the same account (003 FR-010). */
  REPLACED
}
