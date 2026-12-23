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
  OBJECTED,

  /**
   * A mandate was created from a file of the old system (024 FR-013), with all fields like {@link
   * #CREATED}.
   */
  IMPORTED,

  /** A new version of the insurance certificate was opened (020 FR-013). */
  VERSION_OPENED,

  /** The open version was closed with its valid-from date (020 FR-013). */
  VERSION_CLOSED,

  /** The open version was discarded; the changed fields go back to the last closed version. */
  VERSION_DISCARDED,

  /** One element of the open version was reset to its state at the beginning of the version. */
  VERSION_ITEM_RESET
}
