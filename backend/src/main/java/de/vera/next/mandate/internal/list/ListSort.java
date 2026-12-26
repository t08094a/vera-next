package de.vera.next.mandate.internal.list;

/** Columns the list can be sorted by (028 FR-011; data-model.md: Sortierung). */
public enum ListSort {

  /** Mandate number. */
  MANDATE_NUMBER,

  /** Company, otherwise last name; then last name and first name. */
  POLICYHOLDER,

  /** City, then postal code. */
  CITY,

  /** Start of the insurance. */
  VALID_FROM,

  /** Total of the insured sums. */
  TOTAL_SUM,

  /** Time of the last change. */
  UPDATED_AT,

  /** Running, terminated, excluded, archived; then the end of the contract. */
  STATUS
}
