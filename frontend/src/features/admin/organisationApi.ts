/**
 * Requests of the organisation administration (006 contracts/openapi.yaml, tag organisation).
 */
import type { components } from '../../shared/api/schema';
import { apiDownload, apiRequest, apiUpload, type DownloadedFile } from '../../shared/api/client';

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

/** Rule for the handover of the documents with all entries (AdminHandoverRules, 033). */
export type AdminHandoverRules = components['schemas']['AdminHandoverRules'];

/**
 * Loads the rule for the handover of the documents (033 FR-010).
 *
 * @returns the rule; version 0 means the default of 20 days was never changed
 */
export function getAdminHandoverRules(): Promise<AdminHandoverRules> {
  return apiRequest<AdminHandoverRules>('GET', '/api/admin/organisation/handover-rules');
}

/**
 * Replaces the rule for the handover of the documents (033 FR-010); needs a renewed login and fails
 * with `STALE_VERSION` if someone changed it in the meantime.
 *
 * @param change the entries and the version read before
 * @returns the stored rule
 */
export function changeHandoverRules(
  change: components['schemas']['HandoverRulesChange'],
): Promise<AdminHandoverRules> {
  return apiRequest<AdminHandoverRules>('PUT', '/api/admin/organisation/handover-rules', change);
}

/** Rules for the review of the insured sums with all entries (AdminSumReviewRules, 040). */
export type AdminSumReviewRules = components['schemas']['AdminSumReviewRules'];

/**
 * Loads the rules for the review of the insured sums (040 FR-010).
 *
 * @returns the rules; version 0 means the default was never changed
 */
export function getAdminSumReviewRules(): Promise<AdminSumReviewRules> {
  return apiRequest<AdminSumReviewRules>('GET', '/api/admin/organisation/review-rules');
}

/**
 * Replaces the rules for the review of the insured sums (040 FR-010); needs a renewed login and
 * fails with `STALE_VERSION` if someone changed them in the meantime.
 *
 * @param change the entries and the version read before
 * @returns the stored rules
 */
export function changeSumReviewRules(
  change: components['schemas']['SumReviewRulesChange'],
): Promise<AdminSumReviewRules> {
  return apiRequest<AdminSumReviewRules>('PUT', '/api/admin/organisation/review-rules', change);
}

/** Period of a termination by the acquirer with all entries (AdminAcquirerTerminationRules, 042). */
export type AdminAcquirerTerminationRules = components['schemas']['AdminAcquirerTerminationRules'];

/**
 * Loads the period of a termination by the acquirer (042 FR-018).
 *
 * @returns the rule; version 0 means the default of one month was never changed
 */
export function getAdminAcquirerTerminationRules(): Promise<AdminAcquirerTerminationRules> {
  return apiRequest<AdminAcquirerTerminationRules>(
    'GET',
    '/api/admin/organisation/acquirer-termination-rules',
  );
}

/**
 * Replaces the period of a termination by the acquirer (042 FR-018); needs a renewed login and
 * fails with `STALE_VERSION` if someone changed it in the meantime.
 *
 * @param change the entries and the version read before
 * @returns the stored rule
 */
export function changeAcquirerTerminationRules(
  change: components['schemas']['AcquirerTerminationRulesChange'],
): Promise<AdminAcquirerTerminationRules> {
  return apiRequest<AdminAcquirerTerminationRules>(
    'PUT',
    '/api/admin/organisation/acquirer-termination-rules',
    change,
  );
}

/** Frequently asked questions with version and last change (AdminFaq, 038). */
export type AdminFaq = components['schemas']['AdminFaq'];

/**
 * Loads the frequently asked questions for their administration (038 FR-005).
 *
 * @returns the questions; version 0 means the shipped questions were never changed
 */
export function getAdminFaq(): Promise<AdminFaq> {
  return apiRequest<AdminFaq>('GET', '/api/admin/organisation/faq');
}

/**
 * Replaces the frequently asked questions (038 FR-005, FR-008); needs a renewed login and fails with
 * `STALE_VERSION` if someone changed them in the meantime.
 *
 * @param change all entries and the version read before
 * @returns the stored questions
 */
export function changeFaq(change: components['schemas']['FaqChange']): Promise<AdminFaq> {
  return apiRequest<AdminFaq>('PUT', '/api/admin/organisation/faq', change);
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

/** Both logos without image and the maximum size (AdminLogos, 022). */
export type AdminLogos = components['schemas']['AdminLogos'];

/** One logo without image (AdminLogo, 022). */
export type AdminLogo = components['schemas']['AdminLogo'];

/** Result of a successful check (LogoCheck, 022). */
export type LogoCheck = components['schemas']['LogoCheck'];

/** The two usages of a logo (022 FR-001). */
export type LogoUsage = 'program' | 'certificate';

/** A selected logo for the sample certificate (LetterheadSample.certificateLogo, 022 FR-004). */
export type SelectedLogo = NonNullable<
  components['schemas']['LetterheadSample']['certificateLogo']
>;

/**
 * Loads both logos and the maximum size (022 FR-001, FR-008).
 *
 * @returns the logos
 */
export function getAdminLogos(): Promise<AdminLogos> {
  return apiRequest<AdminLogos>('GET', '/api/admin/organisation/logos');
}

/**
 * The address of a stored logo for administrators; the checksum makes a new logo a new address.
 *
 * @param usage program or certificate
 * @param logo the stored logo
 * @returns the address, or `undefined` without logo
 */
export function adminLogoUrl(usage: LogoUsage, logo: AdminLogo): string | undefined {
  return logo.sha256 === undefined
    ? undefined
    : `/api/admin/organisation/logos/${usage}?v=${logo.sha256}`;
}

/**
 * Checks a selected file without storing it (022 FR-001); fails with field errors at `logo`.
 *
 * @param usage program or certificate
 * @param file the file with its type
 * @returns type and size of the file
 */
export function checkLogo(usage: LogoUsage, file: Blob): Promise<LogoCheck> {
  return apiUpload<LogoCheck>(`/api/admin/organisation/logos/${usage}/check`, file, 'POST');
}

/**
 * Stores a logo (022 FR-001); needs a renewed login and fails with `STALE_VERSION` if someone
 * changed it in the meantime.
 *
 * @param usage program or certificate
 * @param file the file with its type
 * @param version the version read before
 * @returns the logos
 */
export function saveLogo(usage: LogoUsage, file: Blob, version: number): Promise<AdminLogos> {
  return apiUpload<AdminLogos>(
    `/api/admin/organisation/logos/${usage}?version=${String(version)}`,
    file,
  );
}

/**
 * Removes a logo (022 FR-001); needs a renewed login.
 *
 * @param usage program or certificate
 * @param version the version read before
 * @returns the logos
 */
export function removeLogo(usage: LogoUsage, version: number): Promise<AdminLogos> {
  return apiRequest<AdminLogos>(
    'DELETE',
    `/api/admin/organisation/logos/${usage}?version=${String(version)}`,
  );
}

/**
 * Changes the maximum size of logos (022 FR-008); needs a renewed login.
 *
 * @param maxBytes the maximum size in bytes
 * @param version the version read before
 * @returns the logos
 */
export function changeLogoSettings(maxBytes: number, version: number): Promise<AdminLogos> {
  return apiRequest<AdminLogos>('PUT', '/api/admin/organisation/logo-settings', {
    maxBytes,
    version,
  });
}

/**
 * Downloads a sample certificate with the stored letterhead and the selected, not yet stored logo
 * (022 FR-004); nothing is stored.
 *
 * @param letterhead the letterhead to show
 * @param logo the selected logo
 * @returns the PDF
 */
export function sampleWithLogo(
  letterhead: LetterheadChange,
  logo: SelectedLogo,
): Promise<DownloadedFile> {
  return apiDownload('/api/admin/organisation/letterhead/sample', {
    ...letterhead,
    certificateLogo: logo,
  });
}

/** The switch of the import from the old system (LegacyImportSetting, 024). */
export type LegacyImportSetting = components['schemas']['LegacyImportSetting'];

/**
 * Loads the switch of the import from the old system (024 FR-001).
 *
 * @returns state, whether a key is configured, version and last change
 */
export function getLegacyImportSetting(): Promise<LegacyImportSetting> {
  return apiRequest<LegacyImportSetting>('GET', '/api/admin/organisation/legacy-import');
}

/**
 * Switches the import from the old system on or off; needs a renewed login (024 FR-001).
 *
 * @param enabled the new state
 * @param version the version read before
 * @returns the stored switch
 */
export function changeLegacyImportSetting(
  enabled: boolean,
  version: number,
): Promise<LegacyImportSetting> {
  return apiRequest<LegacyImportSetting>('PUT', '/api/admin/organisation/legacy-import', {
    enabled,
    version,
  });
}

/** The licence number of the insurer with version and last change (LicenceNumber, 043). */
export type LicenceNumber = components['schemas']['LicenceNumber'];

/** Path of the licence number. */
const LICENCE = '/api/admin/organisation/licence';

/**
 * Loads the licence number of the insurer (043 FR-020).
 *
 * @returns the number, `null` without one; version 0 means it was never changed
 */
export function getLicenceNumber(): Promise<LicenceNumber> {
  return apiRequest<LicenceNumber>('GET', LICENCE);
}

/**
 * Changes or removes the licence number (043 FR-020 to FR-022); needs a renewed login and fails
 * with `STALE_VERSION` if someone changed it in the meantime.
 *
 * @param number the number, `null` to remove it
 * @param version the version read before
 * @returns the stored number
 */
export function changeLicenceNumber(
  number: string | null,
  version: number,
): Promise<LicenceNumber> {
  return apiRequest<LicenceNumber>('PUT', LICENCE, { number, version });
}
