/**
 * Entry of the worker that reads PDFs for the preview (032 research R4, plan T-V9).
 *
 * pdf.js leaves out what it cannot read and says so only in the console of the worker. This entry turns
 * each of its messages into a sign without the text, which may quote the file (FR-027). The import must
 * be static: a later one loses the first messages of the page.
 */
import 'pdfjs-dist/legacy/build/pdf.worker.mjs';
import { WORKER_READY, WORKER_WARNING } from './pdfWorkerMessages';

/** Reports that pdf.js has written something, but not what. */
function report(): void {
  self.postMessage(WORKER_WARNING);
}

Object.assign(console, { log: report, info: report, warn: report, error: report });
self.postMessage(WORKER_READY);
