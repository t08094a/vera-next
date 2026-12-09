package de.vera.next.banking.internal.download;

/**
 * Why a download was refused (007 FR-014, FR-015); stored as {@code reason} of the security event
 * {@code BANK_DIRECTORY_REJECTED}.
 */
public enum RejectionReason {
  /** Page or file not reachable, wrong status, redirect or timeout. */
  UNREACHABLE,
  /** The page has no usable link with validity, or a link outside the allowed address. */
  PAGE_CHANGED,
  /** Page or file larger than allowed. */
  TOO_LARGE,
  /** The file breaks the record rules. */
  INVALID_FILE,
  /** Fewer banks than a real directory has. */
  TOO_FEW_BANKS,
  /** More banks removed than in any regular change. */
  TOO_MANY_REMOVED,
  /** Validity does not start on a Monday in March, June, September or December. */
  UNUSUAL_VALIDITY_START,
  /** Validity shorter or longer than a quarter. */
  UNUSUAL_VALIDITY_LENGTH,
  /** Validity starts before the newest known version. */
  OLDER_THAN_IN_USE
}
