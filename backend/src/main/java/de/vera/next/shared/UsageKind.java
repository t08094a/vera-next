package de.vera.next.shared;

/** Kinds of use that are limited per user (FR-056, data-model.md: usage_limits; 002 FR-007). */
public enum UsageKind {

  /** Manual creation of a mandate. */
  MANDATE_CREATE,

  /** Change, termination, exclusion, revocation, deletion or objection. */
  MANDATE_CHANGE,

  /** Reading mandates: list or opened mandate. */
  MANDATE_READ,

  /** Creation of an invitation code by an administrator (002 FR-007). */
  INVITATION_CREATE
}
