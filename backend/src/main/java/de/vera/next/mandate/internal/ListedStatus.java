package de.vera.next.mandate.internal;

/**
 * Which own mandates are listed, by their effective status (028 FR-005, 001 FR-065;
 * contracts/openapi.yaml: ListedStatus). Restricted and deleted mandates belong to none.
 */
public enum ListedStatus {

  /** All mandates that are not archived, also terminated ones. */
  RUNNING,

  /** Running mandates with a recorded termination. */
  TERMINATED,

  /** Archived mandates, also excluded ones. */
  ARCHIVED,

  /** Running and archived mandates. */
  ALL
}
