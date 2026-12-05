/**
 * The supplement of the privacy notice for the reset (003 FR-021), once approved.
 */
import text from './privacyNoticeReset.md?raw';

/** Marker of the text that is not approved yet (scripts/check-privacy-notice.mjs). */
const PLACEHOLDER = 'TODO-VERANTWORTLICHER';

/**
 * Returns the approved supplement.
 *
 * @param source the Markdown text, by default `privacyNoticeReset.md`
 * @returns the text, or `undefined` while it is not approved
 */
export function approvedResetNotice(source: string = text): string | undefined {
  return source.includes(PLACEHOLDER) ? undefined : source;
}
