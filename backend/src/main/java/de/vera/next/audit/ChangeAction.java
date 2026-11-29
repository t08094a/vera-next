package de.vera.next.audit;

/** Kind of a business change (data-model.md: change_log.action). */
public enum ChangeAction {

  /** A mandate was created; all values are recorded with empty old value. */
  CREATED,

  /** Fields of a mandate changed; only the changed fields are recorded. */
  UPDATED,

  /** A termination or exclusion was recorded. */
  TERMINATED,

  /** A termination was revoked. */
  TERMINATION_REVOKED,

  /** A mandate was archived, automatically or by an exclusion. */
  ARCHIVED,

  /** An erroneous mandate was deleted; field names only. */
  DELETED,

  /** An objection deleted the mandate; field names and the two dates only. */
  OBJECTED
}
