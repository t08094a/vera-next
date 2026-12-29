/** Requests of the page „Anlagen zum Antrag“ (041 contracts/api.md) and the names of the annexes. */
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { ProductSheet } from './productSheet';

/** The five annexes. */
export type AnnexKind = components['schemas']['AnnexKind'];

/** A version with its text. */
export type AnnexText = components['schemas']['AnnexText'];

/** An annex with its current text and all versions, newest first. */
export type AnnexTextState = components['schemas']['AnnexTextState'];

/** All annexes in their order. */
export type AnnexTexts = components['schemas']['AnnexTexts'];

/** What an administrator types: the sheet for the product information, a text otherwise (043). */
export type AnnexContent = { readonly text: string } | { readonly sheet: ProductSheet };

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
 * Publishes a content as a new version (041 FR-011); needs a renewed login and fails with
 * `STALE_VERSION` if someone published in the meantime. The same content makes no new version.
 *
 * @param kind the annex
 * @param content the content
 * @param version the number of the version read before, 0 without
 * @returns the annex afterwards
 */
export function publishAnnexText(
  kind: AnnexKind,
  content: AnnexContent,
  version: number,
): Promise<AnnexTextState> {
  return apiRequest<AnnexTextState>('POST', `${ANNEXES}/${kind}/versions`, {
    version,
    ...content,
  });
}

/**
 * Creates a sample with invented details from a content; nothing is stored (041 FR-014).
 *
 * @param kind the annex
 * @param content the content
 * @returns the PDF
 */
export function sampleAnnex(kind: AnnexKind, content: AnnexContent): Promise<DownloadedFile> {
  return apiDownload(`${ANNEXES}/${kind}/sample`, content);
}
