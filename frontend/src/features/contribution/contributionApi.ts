/**
 * Requests of the contribution file (009, 027; contracts/openapi.yaml, tag contribution).
 */
import type { components } from '../../shared/api/schema';
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';

/** Choice of reference day, versions and due dates (ContributionOverview). */
export type ContributionOverview = components['schemas']['ContributionOverview'];

/** One fiscal year of the choice (ContributionYear). */
export type ContributionYear = components['schemas']['ContributionYear'];

/** A created file (ContributionRun). */
export type ContributionRun = components['schemas']['ContributionRun'];

/** The preview with sums and the list for invoicing (ContributionPreview). */
export type ContributionPreview = components['schemas']['ContributionPreview'];

/** A mandate without direct debit (ContributionListEntry). */
export type ContributionListEntry = components['schemas']['ContributionListEntry'];

/** A mandate whose contribution follows from the higher sum at the cutoff (027 FR-009). */
export type ContributionRaisedEntry = components['schemas']['ContributionRaisedEntry'];

/** The chosen reference day, version and due date (ContributionChoice). */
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
 * @param choice reference day, version and due date
 * @returns sums and the list for invoicing
 */
export function previewContribution(choice: ContributionChoice): Promise<ContributionPreview> {
  return apiRequest<ContributionPreview>('POST', '/api/contribution/preview', choice);
}

/**
 * Creates the SEPA file of a preview; needs a renewed login. Numbers and sums of the preview go
 * along: if they differ by now, the server refuses with `PREVIEW_OUTDATED` (027 FR-021).
 *
 * @param preview the preview the holder saw
 * @param confirmRepeat whether the warning about earlier files is confirmed
 * @returns the file
 */
export function createContributionFile(
  preview: ContributionPreview,
  confirmRepeat: boolean,
): Promise<DownloadedFile> {
  const choice: ContributionChoice = {
    referenceDate: preview.referenceDate,
    formatVersion: preview.formatVersion,
    dueDate: preview.dueDate,
    confirmRepeat,
    expected: {
      debitCount: preview.debitCount,
      debitSum: preview.debitSum,
      listCount: preview.listCount,
      listSum: preview.listSum,
    },
  };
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
