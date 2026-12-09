/**
 * Requests of the export (005 contracts/openapi.yaml, tag export).
 */
import type { components } from '../../shared/api/schema';
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';

/** An own export with state, counts and checksum (Export). */
export type Export = components['schemas']['Export'];

/** The answer to a new export, with the password shown once (ExportAccepted). */
export type ExportAccepted = components['schemas']['ExportAccepted'];

/** Body of a new export (ExportRequest). */
export type ExportRequest = components['schemas']['ExportRequest'];

/** Kinds of export offered by the operator (ExportOptions). */
export type ExportOptions = components['schemas']['ExportOptions'];

/** A trusted person for the scope of one person (ExportTrustedPerson). */
export type ExportTrustedPerson = components['schemas']['ExportTrustedPerson'];

/**
 * Loads the own exports of the last 24 hours.
 *
 * @returns the exports, newest first
 */
export function listExports(): Promise<Export[]> {
  return apiRequest<Export[]>('GET', '/api/exports');
}

/**
 * Loads whether the full export is enabled (FR-025).
 *
 * @returns the options
 */
export function getExportOptions(): Promise<ExportOptions> {
  return apiRequest<ExportOptions>('GET', '/api/exports/options');
}

/**
 * Loads the trusted persons for the scope of one person (FR-007).
 *
 * @returns account ID and user name, ordered by user name
 */
export function listExportTrustedPersons(): Promise<ExportTrustedPerson[]> {
  return apiRequest<ExportTrustedPerson[]>('GET', '/api/exports/trusted-persons');
}

/**
 * Requests an export; needs a renewed login. The password is only in this answer.
 *
 * @param request kind, scope and purpose
 * @returns the accepted export and the password
 */
export function requestExport(request: ExportRequest): Promise<ExportAccepted> {
  return apiRequest<ExportAccepted>('POST', '/api/exports', request);
}

/**
 * Downloads the encrypted file of an own export.
 *
 * @param id the export
 * @returns the file
 */
export function downloadExport(id: string): Promise<DownloadedFile> {
  return apiDownload(`/api/exports/${encodeURIComponent(id)}/file`);
}
