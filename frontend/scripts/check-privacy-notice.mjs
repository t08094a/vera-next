/**
 * Build check of the privacy notices (002 FR-025, research R16; 003 FR-021).
 *
 * Fails if `src/features/registration/privacyNotice.md` is missing, empty or still contains the
 * placeholder of an unapproved text, so no build ships without the approved notice. With
 * `--production` it also fails while the supplement of the reset,
 * `src/features/reset/privacyNoticeReset.md`, is not approved (docs/operations/
 * production-readiness.md P-16); without it, it only reports that.
 */
import { readFile } from 'node:fs/promises';

const NOTICE = new URL('../src/features/registration/privacyNotice.md', import.meta.url);
const RESET_NOTICE = new URL('../src/features/reset/privacyNoticeReset.md', import.meta.url);
const PLACEHOLDER = 'TODO-VERANTWORTLICHER';
const production = process.argv.includes('--production');

/**
 * Tells whether a notice is present and approved.
 *
 * @param {URL} file the Markdown file
 * @returns {Promise<boolean>} true if approved
 */
async function approved(file) {
  const text = await readFile(file, 'utf8').catch(() => '');
  return text.trim() !== '' && !text.includes(PLACEHOLDER);
}

if (!(await approved(NOTICE))) {
  console.error('privacyNotice.md fehlt oder ist nicht freigegeben (002 FR-025).');
  process.exit(1);
}
console.log('privacyNotice.md vorhanden.');
if (await approved(RESET_NOTICE)) {
  console.log('privacyNoticeReset.md vorhanden.');
} else if (production) {
  console.error('privacyNoticeReset.md fehlt oder ist nicht freigegeben (003 FR-021).');
  process.exit(1);
} else {
  console.warn(
    'privacyNoticeReset.md noch nicht freigegeben (003 FR-021); vor dem Produktivbetrieb nötig.',
  );
}
