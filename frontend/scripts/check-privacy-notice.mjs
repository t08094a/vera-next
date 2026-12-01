/**
 * Build check of the privacy notice of the account creation (002 FR-025, research R16).
 *
 * Fails if `src/features/registration/privacyNotice.md` is missing, empty or still contains the
 * placeholder of an unapproved text, so no build ships without the approved notice.
 */
import { readFile } from 'node:fs/promises';

const NOTICE = new URL('../src/features/registration/privacyNotice.md', import.meta.url);
const PLACEHOLDER = 'TODO-VERANTWORTLICHER';

const text = await readFile(NOTICE, 'utf8').catch(() => '');
if (text.trim() === '' || text.includes(PLACEHOLDER)) {
  console.error('privacyNotice.md fehlt oder ist nicht freigegeben (002 FR-025).');
  process.exit(1);
}
console.log('privacyNotice.md vorhanden.');
