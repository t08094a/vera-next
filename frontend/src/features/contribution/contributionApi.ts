/**
 * Requests of the contribution file (009 contracts/openapi.yaml, tag contribution).
 */
import type { components } from '../../shared/api/schema';
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';

/** Choice of fiscal year, versions and due dates (ContributionOverview). */
export type ContributionOverview = components['schemas']['ContributionOverview'];

/** One fiscal year of the choice (ContributionYear). */
export type ContributionYear = components['schemas']['ContributionYear'];

/** A created file (ContributionRun). */
export type ContributionRun = components['schemas']['ContributionRun'];

/** The preview with sums and the list for invoicing (ContributionPreview). */
export type ContributionPreview = components['schemas']['ContributionPreview'];

/** A mandate without direct debit (ContributionListEntry). */
export type ContributionListEntry = components['schemas']['ContributionListEntry'];

/** The chosen fiscal year, version and due date (ContributionChoice). */
export type ContributionChoice = components['schemas']['ContributionChoice'];

/** Masked creditor details (MaskedCreditor). */
export type MaskedCreditor = components['schemas']['MaskedCreditor'];

/** Open notice on changed creditor details (CreditorNotice). */
export type CreditorNotice = components['schemas']['CreditorNotice'];

/**
 * Loads the choice.
 *
 * @returns fiscal years, versions, due dates and creditor
 */
export function getContribution(): Promise<ContributionOverview> {
  return apiRequest<ContributionOverview>('GET', '/api/contribution');
}

/**
 * Computes the preview without creating a file.
 *
 * @param choice fiscal year, version and due date
 * @returns sums and the list for invoicing
 */
export function previewContribution(choice: ContributionChoice): Promise<ContributionPreview> {
  return apiRequest<ContributionPreview>('POST', '/api/contribution/preview', choice);
}

/**
 * Creates the SEPA file; needs a renewed login.
 *
 * @param choice fiscal year, version, due date and the confirmation of a repeat
 * @returns the file
 */
export function createContributionFile(choice: ContributionChoice): Promise<DownloadedFile> {
  return apiDownload('/api/contribution/file', choice);
}

/**
 * Confirms that the changed creditor details were checked (four eyes).
 *
 * @param creditorVersion the version shown
 * @returns nothing
 */
export function reviewCreditor(creditorVersion: number): Promise<undefined> {
  return apiRequest('POST', '/api/contribution/creditor-review', { creditorVersion });
}
