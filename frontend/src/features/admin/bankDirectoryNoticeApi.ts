/**
 * Requests of the notices about the bank sort code directory (007 contracts/openapi.yaml, FR-017,
 * risk R-20).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** A notice about a conspicuous change (BankDirectoryNotice). */
export type BankDirectoryNotice = components['schemas']['BankDirectoryNotice'];

/** A changed field of a known bank code (BankDirectoryChange). */
export type BankDirectoryChange = components['schemas']['BankDirectoryChange'];

/**
 * Loads the notices the administrator has not confirmed yet.
 *
 * @returns at most 10 notices, newest first; none for an answer without list
 */
export async function getBankDirectoryNotices(): Promise<BankDirectoryNotice[]> {
  const loaded = await apiRequest<
    Partial<components['schemas']['BankDirectoryNotices']> | undefined
  >('GET', '/api/admin/bank-directory/notices');
  return loaded?.notices ?? [];
}

/**
 * Confirms all notices up to one.
 *
 * @param upTo the ID of the newest notice shown
 */
export async function confirmBankDirectoryNotices(upTo: string): Promise<void> {
  await apiRequest('POST', '/api/admin/bank-directory/notices/review', { upTo });
}
