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

  /** A termination recorded by mistake was removed with its letter (030 FR-006). */
  TERMINATION_RECORDED_IN_ERROR,

  /** A revocation recorded by mistake was undone; the termination counts again (030 FR-008). */
  REVOCATION_RECORDED_IN_ERROR,

  /** A letter of a termination or revocation was stored (030 FR-010). */
  LETTER_STORED,

  /** A letter was replaced; the previous file is deleted (030 FR-013). */
  LETTER_REPLACED,

  /** A letter was removed; the file is deleted (030 FR-013). */
  LETTER_REMOVED,

  /** A signed document was stored; kind, version and ID only (044 FR-034). */
  SIGNED_DOCUMENT_STORED,

  /** A signed document was removed; the file is deleted (044 FR-020). */
  SIGNED_DOCUMENT_REMOVED,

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
  VERSION_ITEM_RESET,

  /** A wrongly recorded handover was corrected; both dates and the reason (039 FR-006). */
  HANDOVER_CORRECTED,

  /** The insured sums were reviewed without a change; the day and the note (040 FR-008). */
  SUMS_REVIEWED,

  /** Another policyholder was recorded or replaced in the open version (042 FR-019). */
  POLICYHOLDER_CHANGED,

  /** The change of the policyholder in the open version was taken back (042 FR-019). */
  POLICYHOLDER_CHANGE_WITHDRAWN,

  /** A terminated mandate was set to 0,00 € with a new closed version (045 FR-018). */
  MANDATE_ZEROED,

  /** Another trusted person became responsible; both, the reason and who offered it (049). */
  TRANSFERRED
}
