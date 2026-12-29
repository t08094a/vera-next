/** Requests of the page „Anlagen zum Antrag“ (041 contracts/api.md) and the names of the annexes. */
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The five annexes. */
export type AnnexKind = components['schemas']['AnnexKind'];

/** A version with its text. */
export type AnnexText = components['schemas']['AnnexText'];

/** An annex with its current text and all versions, newest first. */
export type AnnexTextState = components['schemas']['AnnexTextState'];

/** All annexes in their order. */
export type AnnexTexts = components['schemas']['AnnexTexts'];

/** Path of the annexes. */
const ANNEXES = '/api/admin/annexes';

/** Names of the annexes. */
export const ANNEX_NAMES: Readonly<Record<AnnexKind, string>> = {
  PRODUCT_INFORMATION: 'Produktinformationsblatt',
  CONSULTATION_RECORD: 'Beratungsprotokoll',
  RECEIPT: 'Empfangsbestätigung',
  PRIVACY_NOTICE: 'Datenschutzinformation',
  SEPA_MANDATE: 'SEPA-Lastschriftmandat',
};

/**
 * Loads all annexes, also those without a text (041 FR-010).
 *
 * @returns the annexes
 */
export function getAnnexTexts(): Promise<AnnexTexts> {
  return apiRequest<AnnexTexts>('GET', ANNEXES);
}

/**
 * Loads one version with its text (041 FR-011).
 *
 * @param kind the annex
 * @param number the number of the version
 * @returns the version
 */
export function getAnnexTextVersion(kind: AnnexKind, number: number): Promise<AnnexText> {
  return apiRequest<AnnexText>('GET', `${ANNEXES}/${kind}/versions/${String(number)}`);
}

/**
 * Publishes a text as a new version (041 FR-011); needs a renewed login and fails with
 * `STALE_VERSION` if someone published in the meantime. The same text makes no new version.
 *
 * @param kind the annex
 * @param text the text
 * @param version the number of the version read before, 0 without
 * @returns the annex afterwards
 */
export function publishAnnexText(
  kind: AnnexKind,
  text: string,
  version: number,
): Promise<AnnexTextState> {
  return apiRequest<AnnexTextState>('POST', `${ANNEXES}/${kind}/versions`, { version, text });
}

/**
 * Creates a sample with invented details from a text; nothing is stored (041 FR-014).
 *
 * @param kind the annex
 * @param text the text
 * @returns the PDF
 */
export function sampleAnnex(kind: AnnexKind, text: string): Promise<DownloadedFile> {
  return apiDownload(`${ANNEXES}/${kind}/sample`, { text });
}
