package de.vera.next.office.internal;

/** Progress of a notice (046 FR-012), common to all accounts of the office. */
public enum NoticeStatus {
  /** Not opened by a Geschäftsführer since it arrived or was last answered. */
  NEW,
  /** Opened by a Geschäftsführer. */
  SEEN,
  /** Completed. */
  DONE
}
