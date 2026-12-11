/**
 * Requests of the contribution settings (009 contracts/openapi.yaml, tag contribution).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** The settings with the full IBAN (ContributionSettings). */
export type ContributionSettings = components['schemas']['ContributionSettings'];

/** Body of a change (ContributionSettingsChange). */
export type ContributionSettingsChange = components['schemas']['ContributionSettingsChange'];

/** An entry of the change history (ContributionHistoryEntry). */
export type ContributionHistoryEntry = components['schemas']['ContributionHistoryEntry'];

/**
 * Loads the settings.
 *
 * @returns the settings
 */
export function getContributionSettings(): Promise<ContributionSettings> {
  return apiRequest<ContributionSettings>('GET', '/api/admin/contribution/settings');
}

/**
 * Replaces the settings; needs a renewed login.
 *
 * @param change the new settings and the version read before
 * @returns the saved settings
 */
export function changeContributionSettings(
  change: ContributionSettingsChange,
): Promise<ContributionSettings> {
  return apiRequest<ContributionSettings>('PUT', '/api/admin/contribution/settings', change);
}

/**
 * Loads the change history, newest first.
 *
 * @returns at most 100 entries
 */
export function getContributionHistory(): Promise<ContributionHistoryEntry[]> {
  return apiRequest<ContributionHistoryEntry[]>('GET', '/api/admin/contribution/history');
}

/**
 * Confirms as administrator that the changed creditor details were checked (four eyes).
 *
 * @param creditorVersion the version shown
 * @returns nothing
 */
export function reviewCreditorAsAdministrator(creditorVersion: number): Promise<undefined> {
  return apiRequest('POST', '/api/admin/contribution/creditor-review', { creditorVersion });
}
