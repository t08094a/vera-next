/**
 * Message while the mandates are blocked after a restore of the database (004 contracts/ui.md:
 * Mandate; spec 004 FR-016).
 */

/** Problem messages of the blocked mandate endpoints, to be merged into the page messages. */
export const RESTORE_PROBLEMS: Readonly<Record<string, string>> = {
  RESTORE_IN_PROGRESS:
    'Die Mandate sind wegen Wartungsarbeiten vorübergehend nicht verfügbar. Bitte versuchen Sie es später erneut.',
};
