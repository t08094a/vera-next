/**
 * Requests of the organisation administration (006 contracts/openapi.yaml, tag organisation).
 */
import type { components } from '../../shared/api/schema';
import { apiDownload, apiRequest, type DownloadedFile } from '../../shared/api/client';

/** Details for administrators with version and last change (AdminOrganisation). */
export type AdminOrganisation = components['schemas']['AdminOrganisation'];

/** Body of the creation (OrganisationInput). */
export type OrganisationInput = components['schemas']['OrganisationInput'];

/** Body of a change with the version read before (OrganisationChange). */
export type OrganisationChange = components['schemas']['OrganisationChange'];

/** An entry of the change history (OrganisationHistoryEntry). */
export type OrganisationHistoryEntry = components['schemas']['OrganisationHistoryEntry'];

/**
 * Loads the organisation with version and last change.
 *
 * @returns the organisation, or `null` if none is created yet
 */
export async function getAdminOrganisation(): Promise<AdminOrganisation | null> {
  const loaded = await apiRequest<AdminOrganisation | undefined>('GET', '/api/admin/organisation');
  return loaded ?? null;
}

/**
 * Creates the organisation (006 US1); needs a renewed login.
 *
 * @param input the details
 * @returns the created organisation
 */
export function createOrganisation(input: OrganisationInput): Promise<AdminOrganisation> {
  return apiRequest<AdminOrganisation>('POST', '/api/admin/organisation', input);
}

/**
 * Changes the organisation (006 US3); needs a renewed login and fails with `STALE_VERSION` if
 * someone changed it in the meantime.
 *
 * @param change the details with the version read before
 * @returns the changed organisation
 */
export function changeOrganisation(change: OrganisationChange): Promise<AdminOrganisation> {
  return apiRequest<AdminOrganisation>('PUT', '/api/admin/organisation', change);
}

/**
 * Loads the newest entries of the change history, newest first.
 *
 * @returns at most 100 entries
 */
export function getOrganisationHistory(): Promise<OrganisationHistoryEntry[]> {
  return apiRequest<OrganisationHistoryEntry[]>('GET', '/api/admin/organisation/history');
}

/**
 * Confirms that the administrator checked the details after a change by someone else (R-19).
 *
 * @param version the version the administrator saw
 */
export async function confirmOrganisationReview(version: number): Promise<void> {
  await apiRequest('POST', '/api/admin/organisation/review', { version });
}

/** VAT rates with version and last change for administrators (AdminVatRates, 008 FR-012). */
export type AdminVatRates = components['schemas']['AdminVatRates'];

/** Body of a change of the VAT rates with the version read before (VatRatesChange). */
export type VatRatesChange = components['schemas']['VatRatesChange'];

/**
 * Loads the VAT rates for the conversion preview with version and last change.
 *
 * @returns the rates; version 0 means the legal defaults were never changed
 */
export function getAdminVatRates(): Promise<AdminVatRates> {
  return apiRequest<AdminVatRates>('GET', '/api/admin/organisation/vat-rates');
}

/**
 * Changes the VAT rates (008 FR-012, FR-013); needs a renewed login and fails with
 * `STALE_VERSION` if someone changed them in the meantime.
 *
 * @param change the rates with the version read before
 * @returns the changed rates
 */
export function changeVatRates(change: VatRatesChange): Promise<AdminVatRates> {
  return apiRequest<AdminVatRates>('PUT', '/api/admin/organisation/vat-rates', change);
}

/** Highest share of the clearance costs with version and last change (AdminSumLimits, 013). */
export type AdminSumLimits = components['schemas']['AdminSumLimits'];

/**
 * Loads the highest share of the clearance costs with version and last change (013 FR-010).
 *
 * @returns the share; version 0 means the default of 15 % was never changed
 */
export function getAdminSumLimits(): Promise<AdminSumLimits> {
  return apiRequest<AdminSumLimits>('GET', '/api/admin/organisation/sum-limits');
}

/**
 * Changes the highest share of the clearance costs (013 FR-010, FR-011); needs a renewed login
 * and fails with `STALE_VERSION` if someone changed it in the meantime.
 *
 * @param change the share as the API carries it and the version read before
 * @returns the stored share
 */
export function changeSumLimits(
  change: components['schemas']['SumLimitsChange'],
): Promise<AdminSumLimits> {
  return apiRequest<AdminSumLimits>('PUT', '/api/admin/organisation/sum-limits', change);
}

/** Rules for single items with all periods, version and last change (AdminSingleItemRules, 019). */
export type AdminSingleItemRules = components['schemas']['AdminSingleItemRules'];

/** A change of the rules for single items (SingleItemRulesChange, 019). */
export type SingleItemRulesChange = components['schemas']['SingleItemRulesChange'];

/**
 * Loads the rules for single items with their periods (019 FR-014).
 *
 * @returns the rules; version 0 means the default was never changed
 */
export function getAdminSingleItemRules(): Promise<AdminSingleItemRules> {
  return apiRequest<AdminSingleItemRules>('GET', '/api/admin/organisation/single-item-rules');
}

/**
 * Replaces the rules for single items (019 FR-014, FR-015); needs a renewed login and fails with
 * `STALE_VERSION` if someone changed them in the meantime.
 *
 * @param change the periods as the API carries them and the version read before
 * @returns the stored rules
 */
export function changeSingleItemRules(
  change: SingleItemRulesChange,
): Promise<AdminSingleItemRules> {
  return apiRequest<AdminSingleItemRules>(
    'PUT',
    '/api/admin/organisation/single-item-rules',
    change,
  );
}

/** Letterhead and fixed texts of the insurance certificate with version (AdminLetterhead, 021). */
export type AdminLetterhead = components['schemas']['AdminLetterhead'];

/** A change of the letterhead (LetterheadChange, 021). */
export type LetterheadChange = components['schemas']['LetterheadChange'];

/**
 * Loads the letterhead of the insurance certificate (021 FR-011).
 *
 * @returns the letterhead; version 0 means the defaults were never changed
 */
export function getAdminLetterhead(): Promise<AdminLetterhead> {
  return apiRequest<AdminLetterhead>('GET', '/api/admin/organisation/letterhead');
}

/**
 * Changes the letterhead (021 FR-011); needs a renewed login and fails with `STALE_VERSION` if
 * someone changed it in the meantime.
 *
 * @param change the values and the version read before
 * @returns the stored letterhead
 */
export function changeLetterhead(change: LetterheadChange): Promise<AdminLetterhead> {
  return apiRequest<AdminLetterhead>('PUT', '/api/admin/organisation/letterhead', change);
}

/**
 * Downloads a sample certificate with invented data and the entered letterhead; nothing is stored
 * (021 FR-020). Fails with `TOO_LONG_FOR_DOCUMENT` at `documentHeader` or `documentFooter` if head
 * or foot do not fit on the page.
 *
 * @param change the entered letterhead
 * @returns the PDF
 */
export function sampleLetterheadDocument(change: LetterheadChange): Promise<DownloadedFile> {
  return apiDownload('/api/admin/organisation/letterhead/sample', change);
}
