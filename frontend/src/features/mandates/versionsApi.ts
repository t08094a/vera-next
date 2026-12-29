/**
 * Requests of the versions of the insurance certificate (spec 020 contracts/api.md) and the German
 * texts of their answers.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { OutputDocument, OutputKind } from '../settings/outputProfilesApi';
import type { Mandate } from './mandateFormValues';
import { RESTORE_PROBLEMS } from './restoreProblem';

/** Net changes of a version (FR-011). */
export type VersionSummary = components['schemas']['VersionSummary'];
/** A closed version with summary. */
export type VersionListEntry = components['schemas']['VersionListEntry'];
/** The state of a closed version. */
export type VersionState = components['schemas']['VersionState'];
/** The history of all elements. */
export type VersionHistory = components['schemas']['VersionHistory'];
/** The total at the cutoff for reductions of one fiscal year (027 FR-013). */
export type ContributionFloor = components['schemas']['ContributionFloor'];
/** Kind of a version. */
export type VersionKind = components['schemas']['VersionKind'];
/** Kind of an element that can be reset. */
export type ResetKind = 'POSITION' | 'GROUP' | 'BUILDING';

/** A new version or policyholder while the terminated mandate is set to 0,00 € (045 FR-007). */
export const ZEROED_PROBLEM =
  'Das gekündigte Mandat ist auf 0,00 € gesetzt. Änderungen sind erst nach einer Rücknahme der Kündigung möglich.';

/** Messages of field errors and conflicts. */
const MESSAGES: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  'validFrom:REQUIRED': 'Bitte angeben, ab wann die Version gilt.',
  'validFrom:FORMAT': 'Bitte ein gültiges Datum angeben.',
  'validFrom:DATE_RANGE':
    '„Gültig ab“ darf nicht vor heute, nicht nach der Grenze der Einstellungen und nicht vor „gültig ab“ der vorigen Version liegen.',
  TERMINATED:
    'Der Erwerber hat gekündigt. Die Version mit dem Wechsel lässt sich erst verwerfen, wenn die Kündigung zurückgenommen oder entfernt ist.',
  'version:NO_CHANGES':
    'Diese Version enthält keine Änderung. Sie kann nicht abgeschlossen, nur verworfen werden.',
  'itemId:NOT_CHANGED': 'Dieses Element ist in dieser Version unverändert.',
  DOCUMENT_FAILED:
    'Das Dokument konnte nicht erzeugt werden, bitte später erneut versuchen. Die Version ist noch nicht abgeschlossen.',
  SETTINGS_INCOMPLETE:
    'Die Version lässt sich erst abschließen, wenn ein Administrator den Briefkopf des Versicherungsscheins unter „Organisation“ vollständig gepflegt hat.',
  TRUSTED_PERSON_INCOMPLETE:
    'Die Version lässt sich erst abschließen, wenn Sie Ihren Namen und Ihre Telefonnummer in den Einstellungen eingetragen haben.',
  VERSION_NOT_OPEN: 'Es ist keine Version in Bearbeitung. Bitte die Seite neu laden.',
  ZEROED: ZEROED_PROBLEM,
  VERSION_ALREADY_OPEN: 'Es ist bereits eine Version in Bearbeitung.',
  FIRST_VERSION:
    'Version 1 kann nicht verworfen werden. Ein Mandat ohne Abschluss lässt sich als Fehlanlage löschen.',
  STALE_VERSION: 'Das Mandat wurde inzwischen geändert. Bitte die Seite neu laden.',
  ARCHIVED: 'Das Mandat ist archiviert und kann nicht mehr geändert werden.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits zu viele Änderungen gespeichert. Weitere Änderungen sind ab morgen möglich.',
};

/** Names of the kinds of a version (FR-009). */
export const KIND_NAMES: Readonly<Record<VersionKind, string>> = {
  NEW: 'Neuaufnahme',
  INCREASE: 'Erhöhung',
  DECREASE: 'Reduzierung',
  DATA_CHANGE: 'Datenänderung',
};

/** Why a version was lifted (045 FR-014). */
const LIFT_REASONS: Readonly<Record<NonNullable<VersionListEntry['liftedReason']>, string>> = {
  REVOKED: 'Rücknahme der Kündigung',
  RECORDED_IN_ERROR: 'Kündigung irrtümlich erfasst',
};

/**
 * Tells that a version no longer counts (045 FR-014).
 *
 * @param version the version
 * @returns for example „aufgehoben am 05.12.2026 (Rücknahme der Kündigung)“, or undefined
 */
export function liftedText(version: VersionListEntry): string | undefined {
  return version.liftedAt === undefined || version.liftedReason === undefined
    ? undefined
    : `aufgehoben am ${berlinDate(version.liftedAt)} (${LIFT_REASONS[version.liftedReason]})`;
}

/**
 * The calendar day of a time in Europe/Berlin.
 *
 * @param iso the time of the server
 * @returns the day as `TT.MM.JJJJ`
 */
export function berlinDate(iso: string): string {
  return new Intl.DateTimeFormat('de-DE', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    timeZone: 'Europe/Berlin',
  }).format(new Date(iso));
}

/**
 * Describes why a request failed.
 *
 * @param error the error
 * @returns the German message
 */
export function versionProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    const field = error.fieldErrors[0];
    const key = field === undefined ? error.code : `${field.field}:${field.code}`;
    const message = MESSAGES[key];
    if (message !== undefined) {
      return message;
    }
  }
  return 'Die Aktion konnte nicht ausgeführt werden. Bitte später erneut versuchen.';
}

/**
 * The path of the versions of a mandate.
 *
 * @param mandate the mandate
 * @returns the path
 */
function base(mandate: Pick<Mandate, 'id'>): string {
  return `/api/mandates/${encodeURIComponent(mandate.id)}`;
}

/**
 * Opens a new version: „Versicherungsschein aktualisieren“ (FR-002).
 *
 * @param mandate the mandate as read
 * @returns the mandate with the open version
 */
export function openVersion(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>('POST', `${base(mandate)}/versions`, { version: mandate.version });
}

/**
 * Loads the totals at the cutoffs for reductions, for the note in the closing dialog (027 FR-013).
 *
 * @param mandateId the mandate with its open version
 * @returns one entry per fiscal year the valid-from date may fall into
 */
export async function getContributionFloors(
  mandateId: string,
): Promise<readonly ContributionFloor[]> {
  const path = `${base({ id: mandateId })}/versions/open/contribution-floors`;
  const answer = await apiRequest<components['schemas']['ContributionFloors']>('GET', path);
  return answer.floors;
}

/**
 * The date a version is closed with: the handover of the documents for version 1 (033 FR-006),
 * nothing for version 1 of a mandate of the old system (033 FR-013), from when the version applies for
 * every later one, with the handover if it changes the policyholder (042 FR-009).
 */
export interface ClosingDate {
  readonly documentsHandedOverOn?: string;
  readonly validFrom?: string;
}

/**
 * Closes the open version (FR-005).
 *
 * @param mandate the mandate as read
 * @param date the date of the version
 * @returns the mandate after closing
 */
export function closeVersion(mandate: Mandate, date: ClosingDate): Promise<Mandate> {
  return apiRequest<Mandate>('POST', `${base(mandate)}/versions/open/close`, {
    version: mandate.version,
    ...date,
  });
}

/**
 * Discards the open version from version 2 (FR-017).
 *
 * @param mandate the mandate as read
 * @returns the mandate after discarding
 */
export function discardVersion(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>('POST', `${base(mandate)}/versions/open/discard`, {
    version: mandate.version,
  });
}

/**
 * Resets one element of the open version to its state at the beginning (FR-010).
 *
 * @param mandate the mandate as read
 * @param kind the kind of element
 * @param itemId its ID
 * @returns the mandate after the reset
 */
export function resetVersionItem(
  mandate: Mandate,
  kind: ResetKind,
  itemId: string,
): Promise<Mandate> {
  return apiRequest<Mandate>('POST', `${base(mandate)}/versions/open/reset`, {
    version: mandate.version,
    kind,
    itemId,
  });
}

/**
 * The closed versions with summaries (US3, US5).
 *
 * @param mandate the mandate
 * @returns the versions, oldest first
 */
export async function listVersions(
  mandate: Pick<Mandate, 'id'>,
): Promise<readonly VersionListEntry[]> {
  const list = await apiRequest<components['schemas']['VersionList']>(
    'GET',
    `${base(mandate)}/versions`,
  );
  return list.items;
}

/**
 * The state of a closed version (FR-012).
 *
 * @param mandateId the mandate
 * @param number the number
 * @returns the state
 */
export function getVersion(mandateId: string, number: number): Promise<VersionState> {
  return apiRequest<VersionState>('GET', `${base({ id: mandateId })}/versions/${String(number)}`);
}

/**
 * The history of every position, group, room and building (FR-008).
 *
 * @param mandate the mandate
 * @returns the history
 */
export function getHistory(mandate: Pick<Mandate, 'id'>): Promise<VersionHistory> {
  return apiRequest<VersionHistory>('GET', `${base(mandate)}/history`);
}

/**
 * The path of the PDF stored at closing a version (021 FR-013); a plain link downloads it.
 *
 * @param mandateId the mandate
 * @param number the version number
 * @returns the path
 */
export function documentPath(mandateId: string, number: number): string {
  return `${base({ id: mandateId })}/versions/${String(number)}/document`;
}

/**
 * The path of the stored PDF put together by an own profile (036 contracts/api.md).
 *
 * @param mandateId the mandate
 * @param number the version number
 * @param kind for printing or as PDF
 * @param profileId the profile
 * @returns the path
 */
export function outputPath(
  mandateId: string,
  number: number,
  kind: OutputKind,
  profileId: string,
): string {
  const query = new URLSearchParams({ kind, profile: profileId });
  return `${base({ id: mandateId })}/versions/${String(number)}/output?${query.toString()}`;
}

/**
 * The path of a single document of a version (041 contracts/api.md).
 *
 * @param mandateId the mandate
 * @param number the version number
 * @param document the document
 * @returns the path
 */
export function singleOutputPath(
  mandateId: string,
  number: number,
  document: OutputDocument,
): string {
  return `${base({ id: mandateId })}/versions/${String(number)}/output/${document}`;
}
