/**
 * The sample certificate with invented data (021 FR-020, 022 FR-004), for the preview and the download
 * from the sections „Briefkopf“ and „Logos“ (032 US5).
 */
import type { DownloadedFile } from '../../shared/api/client';
import type { PreviewFile, PreviewRequest } from '../../shared/preview/previewRequest';
import { saveFile } from '../../shared/ui/saveFile';
import { adminProblemText } from './problems';

/**
 * Names the sample for saving, also if the server sent no name.
 *
 * @param file the answer of the server
 * @returns the file with its name
 */
export function sampleFile(file: DownloadedFile): PreviewFile {
  return { blob: file.blob, fileName: file.fileName ?? 'Probedokument-Versicherungsschein.pdf' };
}

/**
 * Describes the preview; its heading tells that the document is only a sample (032 FR-004).
 *
 * @param load fetches the sample
 * @returns what to open
 */
export function samplePreview(load: () => Promise<PreviewFile>): PreviewRequest {
  return {
    title: 'Probedokument (erfundene Daten)',
    details: [],
    origin: 'VERA',
    load,
    describeProblem: adminProblemText,
  };
}

/**
 * Fetches and saves the sample, without a preview.
 *
 * @param load fetches the sample
 */
export async function downloadSample(load: () => Promise<PreviewFile>): Promise<void> {
  const file = await load();
  saveFile(file.blob, file.fileName);
}
