/**
 * Notices to the office (contracts/openapi.yaml: listOfficeNotices, countOfficeNotices, getOfficeNotice,
 * completeOfficeNotice, reopenOfficeNotice, askOfficeQuery, getOfficeCertificate,
 * getOfficeSignedCertificate; 046).
 */
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** A notice in the list. */
export type OfficeNotice = components['schemas']['OfficeNotice'];

/** One page of the notices. */
export type OfficeNoticePage = components['schemas']['OfficeNoticePage'];

/** A notice with changes, termination and queries. */
export type OfficeNoticeDetails = components['schemas']['OfficeNoticeDetails'];

/** State of a notice. */
export type OfficeNoticeProgress = components['schemas']['OfficeNoticeProgress'];

/** Which notices the list shows. */
export type NoticeSelection = 'OPEN' | 'DONE';

/** Path of all notices. */
const NOTICES = '/api/office/notices';

/** Name of the window event after which the number in the menu is read again. */
export const NOTICES_CHANGED_EVENT = 'vera:notices-changed';

/** Tells the menu that a notice may have changed its state (046 FR-015). */
function noticesChanged(): void {
  window.dispatchEvent(new Event(NOTICES_CHANGED_EVENT));
}

/**
 * Path of a notice.
 *
 * @param id the notice
 * @returns the path
 */
function path(id: string): string {
  return `${NOTICES}/${encodeURIComponent(id)}`;
}

/**
 * Loads a page of the notices (046 FR-009).
 *
 * @param selection open or done notices
 * @param page number of the page, from 0
 * @returns the page
 */
export function listNotices(selection: NoticeSelection, page: number): Promise<OfficeNoticePage> {
  return apiRequest<OfficeNoticePage>('GET', `${NOTICES}?status=${selection}&page=${String(page)}`);
}

/**
 * Counts the new notices (046 FR-015).
 *
 * @returns the number
 */
export async function countNewNotices(): Promise<number> {
  const answer = await apiRequest<components['schemas']['OfficeNoticeCount']>(
    'GET',
    `${NOTICES}/count`,
  );
  return answer.newItems;
}

/**
 * Loads a notice; opened by a „Geschäftsführer“, a new one is seen afterwards (046 FR-010, FR-012).
 *
 * @param id the notice
 * @returns the notice
 */
export async function getNotice(id: string): Promise<OfficeNoticeDetails> {
  const details = await apiRequest<OfficeNoticeDetails>('GET', path(id));
  noticesChanged();
  return details;
}

/**
 * Marks a notice as done (046 FR-012).
 *
 * @param id the notice
 * @returns its state, also if someone else was faster
 */
export async function completeNotice(id: string): Promise<OfficeNoticeProgress> {
  const progress = await apiRequest<OfficeNoticeProgress>('POST', `${path(id)}/completion`);
  noticesChanged();
  return progress;
}

/**
 * Opens a done notice again (046 FR-012).
 *
 * @param id the notice
 * @returns its state
 */
export async function reopenNotice(id: string): Promise<OfficeNoticeProgress> {
  const progress = await apiRequest<OfficeNoticeProgress>('DELETE', `${path(id)}/completion`);
  noticesChanged();
  return progress;
}

/**
 * Sends a query to the trusted person of the mandate (046 FR-020).
 *
 * @param id the notice
 * @param text the question
 * @returns the state of the notice
 */
export function askQuery(id: string, text: string): Promise<OfficeNoticeProgress> {
  return apiRequest<OfficeNoticeProgress>('POST', `${path(id)}/queries`, { text });
}

/**
 * Fetches the page „Versicherungsschein“ of the reported version (046 FR-011).
 *
 * @param id the notice
 * @returns the file
 */
export function downloadCertificate(id: string): Promise<DownloadedFile> {
  return apiDownload(`${path(id)}/certificate`);
}

/**
 * Fetches a signed certificate of the reported version (046 FR-026).
 *
 * @param id the notice
 * @param documentId the signed certificate
 * @returns the file
 */
export function downloadSignedCertificate(id: string, documentId: string): Promise<DownloadedFile> {
  return apiDownload(`${path(id)}/signed-certificates/${encodeURIComponent(documentId)}`);
}
