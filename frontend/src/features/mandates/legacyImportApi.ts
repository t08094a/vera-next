/**
 * Requests of the import from the old system VERA (024 contracts/api.md, tag legacy-import). The
 * chosen file stays in the browser and is sent again for the import; the server keeps nothing
 * between preview and import (research R5).
 */
import type { components } from '../../shared/api/schema';
import { apiMultipart, apiRequest } from '../../shared/api/client';

/** Whether the import is available (LegacyImportStatus). */
export type LegacyImportStatus = components['schemas']['LegacyImportStatus'];

/** The preview of an upload (LegacyPreview). */
export type LegacyPreview = components['schemas']['LegacyPreview'];

/** One file of the preview (LegacyPreviewEntry). */
export type LegacyPreviewEntry = components['schemas']['LegacyPreviewEntry'];

/** A hint or an error of the preview (LegacyMessage). */
export type LegacyMessage = components['schemas']['LegacyMessage'];

/** A number entered for a file without valid number (LegacyAssignment). */
export type LegacyAssignment = components['schemas']['LegacyAssignment'];

/** The decision for one file (LegacyDecision). */
export type LegacyDecision = components['schemas']['LegacyDecision'];

/** The result of one file (LegacyImportResult). */
export type LegacyImportResult = components['schemas']['LegacyImportResult'];

/** Base path of the import. */
const IMPORT = '/api/legacy-import';

/**
 * Asks whether the import is switched on (024 FR-001).
 *
 * @returns the status
 */
export function getLegacyImportStatus(): Promise<LegacyImportStatus> {
  return apiRequest<LegacyImportStatus>('GET', `${IMPORT}/status`);
}

/**
 * The JSON part of a multipart body.
 *
 * @param value the value
 * @returns the part
 */
function jsonPart(value: unknown): Blob {
  return new Blob([JSON.stringify(value)], { type: 'application/json' });
}

/**
 * Shows what the file would take over; stores nothing (024 FR-003).
 *
 * @param file the package or single file
 * @param assignments numbers entered for files without valid number
 * @returns the preview
 */
export function previewLegacyImport(
  file: File,
  assignments: readonly LegacyAssignment[] = [],
): Promise<LegacyPreview> {
  const form = new FormData();
  form.append('file', file, file.name);
  if (assignments.length > 0) {
    form.append('assignments', jsonPart(assignments));
  }
  return apiMultipart<LegacyPreview>(`${IMPORT}/preview`, form);
}

/**
 * Takes over the chosen files (024 FR-005, FR-007, FR-010).
 *
 * @param file the same file as in the preview
 * @param decisions one decision per file
 * @returns the result per file
 */
export async function importLegacyFiles(
  file: File,
  decisions: readonly LegacyDecision[],
): Promise<readonly LegacyImportResult[]> {
  const form = new FormData();
  form.append('file', file, file.name);
  form.append('decisions', jsonPart(decisions));
  const answer = await apiMultipart<components['schemas']['LegacyImportResults']>(IMPORT, form);
  return answer.results;
}
