package de.vera.next.mandate.internal;

/** Stored status of a mandate (data-model.md: mandates.status, Zustände). */
public enum MandateStatus {
  /** Can be read and changed. */
  ACTIVE,
  /** Read only; final state. */
  ARCHIVED,
  /** Removed as mistaken creation or after objection; behaves as not existing. */
  DELETED
}
