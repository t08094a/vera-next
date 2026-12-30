package de.vera.next.audit;

/** Kinds of security events (FR-037, FR-045, data-model.md: security_events.type). */
public enum SecurityEventType {

  /** The password was accepted; the second factor is still missing. */
  LOGIN_PASSWORD_ACCEPTED,

  /** Login with both factors completed. */
  LOGIN_SUCCEEDED,

  /** A login step failed. */
  LOGIN_FAILED,

  /** A login attempt was rejected during a waiting time. */
  LOGIN_THROTTLED,

  /**
   * A login attempt was rejected because another attempt on the same path was still being checked.
   */
  LOGIN_CONCURRENT_ATTEMPT,

  /** The initial setup was completed. */
  INITIAL_SETUP_COMPLETED,

  /** The user logged in again with both factors before a change of the access. */
  REAUTHENTICATED,

  /** A recovery code was used. */
  RECOVERY_CODE_USED,

  /** New recovery codes replaced the old ones. */
  RECOVERY_CODES_REGENERATED,

  /** The password was changed. */
  PASSWORD_CHANGED,

  /** A passkey was registered. */
  PASSKEY_ADDED,

  /** A passkey was removed. */
  PASSKEY_REMOVED,

  /** Sessions were ended by the user or the operator. */
  SESSIONS_TERMINATED,

  /** A single session was ended. */
  SESSION_REVOKED,

  /** The user logged out. */
  LOGOUT,

  /** A request was denied because of missing login, step or role. */
  ACCESS_DENIED,

  /** A mandate that does not exist or belongs to somebody else was requested. */
  MANDATE_NOT_ACCESSIBLE,

  /** A change of an archived mandate was rejected. */
  ARCHIVED_CHANGE_REJECTED,

  /** A deletion was rejected because its period had expired. */
  DELETION_REJECTED,

  /** An input was rejected. */
  INPUT_REJECTED,

  /** A usage limit was exceeded. */
  USAGE_LIMIT_EXCEEDED,

  /** The list of mandates was shown (read access). */
  MANDATE_LIST_READ,

  /** A mandate was opened (read access). */
  MANDATE_READ,

  /**
   * Positions were searched (read access, 026 FR-015); names the mandates of the shown hits, never
   * the search term.
   */
  POSITION_SEARCHED,

  /** The operator re-encrypted data after a compromised key. */
  KEY_MAINTENANCE_PERFORMED,

  /** An administrator created an invitation code (002 FR-021). */
  INVITATION_CREATED,

  /** An administrator revoked an open invitation code. */
  INVITATION_REVOKED,

  /** An invitation or setup code expired unused. */
  INVITATION_EXPIRED,

  /** An entered code was wrong, expired, revoked or used; no account is known. */
  INVITATION_CODE_REJECTED,

  /** A code entry was refused during the waiting time of a browser. */
  INVITATION_THROTTLED,

  /** The limit of wrong codes per hour of the instance was exceeded for the first time. */
  INVITATION_INSTANCE_LIMIT_REACHED,

  /** Summary after the hour of a limit: number of entries refused while it was in force. */
  INVITATION_INSTANCE_LIMIT_ENDED,

  /** 10,000 refused code entries in one hour; to be reported to the managing director (FR-022). */
  INVITATION_ATTACK_REPORTABLE,

  /** The operator created a setup code for the first administrator (002 FR-026). */
  SETUP_CODE_CREATED,

  /** An account was created with an invitation or setup code. */
  ACCOUNT_REGISTERED,

  /** An administrator approved a pending account. */
  ACCOUNT_APPROVED,

  /** A pending account was rejected by an administrator or after 30 days. */
  ACCOUNT_REJECTED,

  /** A role was granted to an account. */
  ROLE_GRANTED,

  /** A role was taken from an account. */
  ROLE_REVOKED,

  /**
   * A change of roles was refused: renewed login missing or a change of the own account other than
   * the role „Export“ (005 FR-018); reason as constant.
   */
  ROLE_CHANGE_REJECTED,

  /** An administrator or the operator locked an account (003 FR-005); never with the note. */
  ACCOUNT_LOCKED,

  /** An administrator or the operator unlocked an account (003 FR-009). */
  ACCOUNT_UNLOCKED,

  /**
   * An administrator or the operator created a reset code (003 FR-010, FR-011); names a replaced
   * code among the subjects.
   */
  RESET_CODE_CREATED,

  /** An administrator or the operator revoked a reset code (003 FR-010). */
  RESET_CODE_REVOKED,

  /** A reset code expired unused; the account stays waiting for the reset (003 FR-010). */
  RESET_CODE_EXPIRED,

  /**
   * An entered combination of user name and reset code was refused; no account is known, removed
   * after 1 month (003 FR-012, FR-017).
   */
  RESET_CODE_REJECTED,

  /** A reset code entry was refused during the waiting time of a browser (003 FR-012). */
  RESET_CODE_THROTTLED,

  /** A trusted person completed the reset of the own access (003 FR-013). */
  RESET_COMPLETED,

  /** Both factors were correct, but the account is locked; no session (003 FR-007). */
  LOGIN_REFUSED_LOCKED,

  /** Both old factors were correct, but the account waits for a reset; no session (003 FR-011). */
  LOGIN_REFUSED_RESET_PENDING,

  /** An administrator set a deletion hold; details scope, mandate number, kind (004 FR-011). */
  DELETION_HOLD_SET,

  /** An administrator requested to lift a deletion hold, effective after 7 days (004 FR-011). */
  DELETION_HOLD_LIFT_REQUESTED,

  /** An administrator revoked a requested lifting; the hold stays (004 FR-011). */
  DELETION_HOLD_LIFT_REVOKED,

  /** The retention run removed a deletion hold whose lifting became effective (004 FR-011). */
  DELETION_HOLD_LIFTED,

  /**
   * An action of the retention administration was refused in the controller: invalid input, an
   * existing hold, a missing reauthentication or an approval that is not pending (004 FR-011a); a
   * missing role is {@link #ACCESS_DENIED}.
   */
  RETENTION_ACTION_REJECTED,

  /** A retention run waits for the approval of an administrator; count only (004 FR-005a). */
  RETENTION_APPROVAL_REQUESTED,

  /** An administrator approved a retention run; count only (004 FR-005a). */
  RETENTION_APPROVED,

  /** A retention run failed; reason as constant, without content (004 FR-009). */
  RETENTION_RUN_FAILED,

  /** No successful or waiting retention run for more than 36 hours (004 FR-009). */
  RETENTION_RUN_MISSED,

  /** The first retention run with restriction switched on (004 FR-010a). */
  RETENTION_RESTRICTION_ENABLED,

  /** The operator marked the database as restored from a backup (004 FR-016). */
  RETENTION_RESTORE_STARTED,

  /**
   * An administrator confirmed that the deletion holds are current after a restore (004 FR-016).
   */
  RETENTION_HOLDS_CONFIRMED,

  /** All due deletions after a restore are done; mandates are available again (004 FR-016). */
  RETENTION_RESTORE_COMPLETED,

  /**
   * An export file was created (005 FR-011): export and, for one trusted person, her account among
   * the subjects; kind, scope, counts, period and checksum as details; never contents or password.
   */
  EXPORT_CREATED,

  /** An export file was downloaded by the person who requested it (005 FR-013). */
  EXPORT_DOWNLOADED,

  /** The creation of an export failed; reason as constant, without content (005 FR-011). */
  EXPORT_FAILED,

  /** A request for or download of an export was refused; action and reason (005 FR-011). */
  EXPORT_REJECTED,

  /**
   * The organisation of the instance was created (006 FR-013): the entry of its change history
   * among the subjects; never the values.
   */
  ORGANISATION_CREATED,

  /**
   * Details of the organisation were changed (006 FR-013): changed field groups as kind, the entry
   * of the change history among the subjects; never the values.
   */
  ORGANISATION_CHANGED,

  /**
   * VERA stored a new version of the bank sort code directory downloaded from the Bundesbank (007
   * FR-015): actor {@code SYSTEM}, number of banks, start and end of validity and the SHA-256 of
   * the file as details; never content.
   */
  BANK_DIRECTORY_UPDATED,

  /**
   * A downloaded version of the bank sort code directory was refused or could not be fetched (007
   * FR-014, FR-015): actor {@code SYSTEM} and the reason as constant; the version in use stays.
   */
  BANK_DIRECTORY_REJECTED,

  /**
   * The settings of the contribution collection were changed (009 FR-006): changed groups as kind,
   * the entry of the change history among the subjects; never the values.
   */
  CONTRIBUTION_SETTINGS_CHANGED,

  /**
   * A person confirmed that they checked changed creditor details (009 FR-007): the confirmed
   * version as count.
   */
  CREDITOR_CHANGE_CONFIRMED,

  /**
   * A preview of the contribution collection with the list of mandates without direct debit was
   * read (009 FR-017; read access log): first day of the fiscal year, number of mandates; never
   * contents.
   */
  CONTRIBUTION_PREVIEWED,

  /**
   * A direct debit file was created (009 FR-021): the run among the subjects; format version as
   * kind, number of debits, first day of the fiscal year, due date, SHA-256 of the file and, for a
   * repeated file, the action {@code REPEAT_CONFIRMED}; never names, IBANs or mandate numbers.
   */
  CONTRIBUTION_FILE_CREATED,

  /** A preview or file was refused; the reason as constant (009 FR-021). */
  CONTRIBUTION_REJECTED,

  /**
   * VERA adopted new reference values (014 FR-013, FR-017): actor {@code SYSTEM}, the source as
   * kind ({@code YIELDS} or {@code PRICES}), the number of values and, for a price issue, the
   * SHA-256 of the PDF; never values.
   */
  REFERENCE_VALUES_ADOPTED,

  /**
   * Fetched reference values were refused (014 FR-016, FR-018): actor {@code SYSTEM}, the source as
   * kind and the reason as constant; the values in use stay.
   */
  REFERENCE_VALUES_REJECTED,

  /**
   * The stored PDF of a version did not match its checksum or could not be decrypted (021 FR-015):
   * actor the trusted person, the mandate ID; never contents. Nothing was delivered.
   */
  DOCUMENT_INTEGRITY_FAILED,

  /**
   * A trusted person added, changed or removed the bank account of her details (023 FR-006): the
   * action ({@code ADDED}, {@code CHANGED}, {@code REMOVED}); never IBAN or account holder.
   */
  TRUSTED_PERSON_BANK_ACCOUNT_CHANGED,

  /**
   * The stored details of a trusted person could not be decrypted (023 FR-011): the account; never
   * contents. Creating mandates and closing versions stay locked for her.
   */
  TRUSTED_PERSON_DETAILS_UNREADABLE,

  /**
   * A trusted person took over files of the old system (024 FR-013): numbers of files, imported,
   * replaced, skipped and rejected ones; never contents or file names. Also for a preview, with the
   * action {@code PREVIEW} and the numbers of importable and rejected files.
   */
  LEGACY_IMPORT_PERFORMED,

  /**
   * A package of the old system was rejected as a whole (024 FR-012): the reason as constant, for
   * example {@code TOO_MANY_ENTRIES}; never contents or file names.
   */
  LEGACY_IMPORT_REJECTED,

  /**
   * A draft that does not exist or belongs to another account was requested (025 FR-016): only the
   * ID of the draft as subject, never values of a draft.
   */
  DRAFT_NOT_ACCESSIBLE,

  /**
   * An administrator changed the catalog of position templates (037 FR-014): the entry of the
   * change history among the subjects, the action ({@code CREATED}, {@code CHANGED}, {@code
   * WITHDRAWN}, {@code RESTORED} or {@code LEGACY_LIST_ADOPTED}) and, for the list of the old
   * system, the number of new templates; never titles.
   */
  POSITION_TEMPLATES_CHANGED,

  /**
   * An administrator published a text of the annexes (041 FR-031): the version among the subjects
   * ({@code PRIVACY_NOTICE:3}) and the annex as kind; never the text.
   */
  ANNEX_TEXT_PUBLISHED,

  /** The office read a page of its notices (046 FR-016): the shown mandates as subjects. */
  OFFICE_NOTICES_READ,

  /** The office opened a notice (046 FR-016): notice and mandate as subjects. */
  OFFICE_NOTICE_READ,

  /** The office read the certificate of a notice (046 FR-016): notice and mandate as subjects. */
  OFFICE_CERTIFICATE_READ,

  /**
   * The managing director changed a notice (046 FR-013): notice and mandate as subjects, the action
   * {@code DONE}, {@code REOPENED} or {@code QUERY_ASKED}; never the text of a query.
   */
  OFFICE_NOTICE_CHANGED,

  /** A trusted person read queries of the office (046 FR-016): the mandates as subjects. */
  OFFICE_QUERIES_READ,

  /** A trusted person answered a query (046 FR-022): query and mandate as subjects; no text. */
  OFFICE_QUERY_ANSWERED,

  /**
   * The office checked the code of a certificate (047 FR-016): method as {@code kind}, {@code
   * GENUINE} or {@code NOT_GENUINE} as {@code result}; the mandate as subject only if genuine.
   */
  OFFICE_CERTIFICATE_CHECKED,

  /**
   * Positions of all running mandates were evaluated (048 FR-023): the number of mandates as
   * detail, no single mandate as subject, because it is always all of them.
   */
  OTHER_POSITIONS_READ,

  /**
   * Numbers or names of mandates were read to hand them over (049 FR-020): the shown transfers and
   * mandates as subjects.
   */
  MANDATE_TRANSFERS_READ,

  /**
   * A transfer of mandates was offered or decided (049 FR-020): transfer and mandates as subjects,
   * the action {@code OFFERED}, {@code ACCEPTED}, {@code REFUSED} or {@code WITHDRAWN} and the
   * number of mandates; after {@code ACCEPTED} only those that changed hands.
   */
  MANDATE_TRANSFER_CHANGED,

  /** The office read questions of trusted persons (050 FR-018): questions and their mandates. */
  QUESTIONS_READ,

  /**
   * A question to the office was changed (050 FR-018): question and mandate as subjects, the action
   * {@code ASKED}, {@code REPLIED}, {@code ANSWERED} or {@code CLOSED}; never subject or text.
   */
  QUESTION_CHANGED
}
