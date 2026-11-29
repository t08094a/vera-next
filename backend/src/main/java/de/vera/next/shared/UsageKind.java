package de.vera.next.shared;

/** Kinds of use that are limited per trusted person (FR-056, data-model.md: usage_limits). */
public enum UsageKind {

  /** Manual creation of a mandate. */
  MANDATE_CREATE,

  /** Change, termination, exclusion, revocation, deletion or objection. */
  MANDATE_CHANGE,

  /** Reading mandates: list or opened mandate. */
  MANDATE_READ
}
