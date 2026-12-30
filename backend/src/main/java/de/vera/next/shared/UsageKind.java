package de.vera.next.shared;

/**
 * Kinds of use that are limited per user (FR-056, data-model.md: usage_limits; 002 FR-007; 003
 * FR-015).
 */
public enum UsageKind {

  /** Manual creation of a mandate. */
  MANDATE_CREATE,

  /** Change, termination, exclusion, revocation, deletion or objection. */
  MANDATE_CHANGE,

  /** Opening a mandate. */
  MANDATE_READ,

  /** Creation of an invitation code by an administrator (002 FR-007). */
  INVITATION_CREATE,

  /** Creation of a reset code by an administrator (003 FR-015). */
  RESET_CODE_CREATE,

  /** Lock of an account by an administrator (003 FR-015). */
  ACCOUNT_LOCK,

  /** Creation of an export (005 FR-015). */
  EXPORT,

  /** Creation, change or removal of a position, or of its photo (010 FR-001). */
  POSITION_CHANGE,

  /** Upload of a photo (010 FR-022). */
  PHOTO_UPLOAD,

  /** Check, sample with a selected file or storage of a logo, per hour (022 FR-012). */
  LOGO_UPLOAD,

  /** Storage of the own details of a trusted person, per hour (023 FR-010). */
  TRUSTED_PERSON_DETAILS_SAVE,

  /** Preview or import of files of the old system, per hour, fixed (024 FR-012). */
  LEGACY_IMPORT,

  /**
   * Saving a draft of a mandate form, also refused saves and refused accesses to drafts, per hour,
   * fixed (025 FR-010, FR-016).
   */
  DRAFT_SAVE,

  /** Search for positions, also refused ones, per 10 minutes, fixed (026 FR-017). */
  POSITION_SEARCH,

  /** List of the own mandates, also refused requests, per 10 minutes, fixed (028 FR-018). */
  MANDATE_LIST,

  /**
   * Storing, replacing or removing the letter of a termination or revocation, also files refused
   * for their content, per calendar day, fixed (030 FR-025).
   */
  LETTER_CHANGE,

  /**
   * Storing or removing a signed document, also files refused for their content, per calendar day,
   * fixed (044 FR-036).
   */
  SIGNED_DOCUMENT_CHANGE,

  /**
   * Change of the catalog of position templates by an administrator, also the adoption of the list
   * of the old system as one, per calendar day, fixed (037 FR-019).
   */
  TEMPLATE_CHANGE,

  /**
   * Publication of a text of the annexes by an administrator, per calendar day, fixed (041 FR-013).
   */
  ANNEX_TEXT_PUBLISH,

  /** Storage of the own profiles for printing and PDF, per hour, fixed (036 FR-033). */
  OUTPUT_PROFILES_SAVE,

  /** Any read of the notices of the office, per 10 minutes, fixed (046 FR-017). */
  OFFICE_READ,

  /** Completing or reopening a notice or asking a query, per calendar day, fixed (046 FR-017). */
  OFFICE_CHANGE,

  /** Answer of a trusted person to a query of the office, per calendar day, fixed (046 FR-017). */
  QUERY_ANSWER,

  /** Check of a certificate by the office, per 10 minutes, fixed (047 FR-017). */
  CERTIFICATE_CHECK,

  /**
   * Check of a certificate whose code does not match, per 10 minutes, fixed; when used up, every
   * further check is refused (047 FR-017).
   */
  CERTIFICATE_CHECK_FAILED,

  /** Proposal of a position as template for everybody, per calendar day, fixed (048 FR-003). */
  TEMPLATE_PROPOSAL,

  /** Evaluation of the positions of all mandates, per 10 minutes, fixed (048 FR-024). */
  OTHER_POSITIONS_READ,

  /** Offering or deciding a transfer of mandates, per calendar day, fixed (049 FR-021). */
  TRANSFER_CHANGE,

  /** Any read of transfers and of what can be handed over, per 10 minutes, fixed (049 FR-021). */
  TRANSFER_READ,

  /** Question to the office, per calendar day, fixed (050 FR-021). */
  QUESTION_ASK,

  /** Entry to an own question or its closing, per calendar day, fixed (050 FR-021). */
  QUESTION_REPLY,

  /** Any read of the own questions to the office, per 10 minutes, fixed (050 FR-021). */
  QUESTION_READ
}
