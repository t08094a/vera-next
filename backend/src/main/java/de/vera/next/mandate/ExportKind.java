package de.vera.next.mandate;

/** Kind of an export (005 data-model.md: exports.kind). */
public enum ExportKind {
  /** Export for a tax audit: mandatory fields only and their history (005 FR-003 to FR-006). */
  TAX_AUDIT,
  /** Full export for a change of system: every field still stored (005 FR-021, FR-022). */
  FULL
}
