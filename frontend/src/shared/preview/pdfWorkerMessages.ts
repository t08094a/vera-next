/**
 * Messages of the preview worker to the page, beside those of pdf.js itself (032 research R4). They are
 * mere signs without any text, because a warning of pdf.js may quote the file (FR-027).
 */

/** The worker has loaded pdf.js. */
export const WORKER_READY = 'vera:ready';

/** pdf.js has left something out or could not read it. */
export const WORKER_WARNING = 'vera:warning';
