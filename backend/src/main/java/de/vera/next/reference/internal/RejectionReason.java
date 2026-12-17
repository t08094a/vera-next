package de.vera.next.reference.internal;

/** Why a download of reference values was refused (014 data-model.md: ReferenceStatus). */
public enum RejectionReason {
  /** The source looks different than expected: no link, unknown columns. */
  PAGE_CHANGED,
  /** An expected row or crop is missing or unreadable. */
  ROW_MISSING,
  /** A value is outside its plausible range or the issue lies in the future. */
  IMPLAUSIBLE,
  /** A response is larger than allowed. */
  TOO_LARGE,
  /** The price file is no PDF or cannot be read. */
  NOT_PDF,
  /** The newest issue is older than the one already adopted. */
  OLDER_THAN_CURRENT
}
