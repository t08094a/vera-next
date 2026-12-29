/**
 * Change of the policyholder by farm transfer or inheritance (contracts/openapi.yaml:
 * changePolicyholder, withdrawPolicyholderChange; 042) with its German texts.
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';
import type { HolderInput, Mandate } from './mandateFormValues';
import { RESTORE_PROBLEMS } from './restoreProblem';
import { ZEROED_PROBLEM } from './versionsApi';

/** A change of the policyholder as stored. */
export type PolicyholderChange = components['schemas']['PolicyholderChange'];

/** Why the policyholder changes. */
export type ChangeReason = components['schemas']['PolicyholderChangeReason'];

/** Names of the reasons. */
export const REASON_NAMES: Readonly<Record<ChangeReason, string>> = {
  FARM_TRANSFER: 'Hofübergabe',
  INHERITANCE: 'Erbfall',
};

/** Reason and days of a change as typed. */
export interface ChangeFacts {
  /** Empty until chosen: the reason has no default. */
  readonly reason: ChangeReason | '';
  readonly effectiveOn: string;
  /** Sent only for a farm transfer; optional. */
  readonly knownOn: string;
}

/** Messages of the conflicts. */
const PROBLEMS: Readonly<Record<string, string>> = {
  ...RESTORE_PROBLEMS,
  ARCHIVED: 'Das Mandat ist archiviert und kann nicht mehr geändert werden.',
  FIRST_VERSION:
    'Ein Wechsel ist erst möglich, wenn Version 1 des Versicherungsscheins abgeschlossen ist.',
  TERMINATED:
    'Der Erwerber hat gekündigt. Der Wechsel lässt sich erst wieder ändern, wenn die Kündigung zurückgenommen oder entfernt ist.',
  ZEROED: ZEROED_PROBLEM,
  POLICYHOLDER_EDITED:
    'In der offenen Version steht schon ein anderer Name. Bitte dort zuerst wieder den bisherigen Versicherungsnehmer mit Adresse und Bankverbindung eintragen oder die Version abschließen, dann den Wechsel erfassen.',
  NO_POLICYHOLDER_CHANGE:
    'In der offenen Version gibt es keinen Wechsel des Versicherungsnehmers. Bitte die Seite neu laden.',
  STALE_VERSION: 'Das Mandat wurde inzwischen geändert. Bitte die Seite neu laden.',
  NOT_FOUND: 'Dieses Mandat gibt es nicht oder es gehört nicht zu Ihren Mandaten.',
  USAGE_LIMIT_EXCEEDED:
    'Heute wurden bereits zu viele Änderungen gespeichert. Weitere Änderungen sind ab morgen möglich.',
};

/**
 * Describes why a request failed.
 *
 * @param error the error
 * @returns the German message
 */
export function policyholderChangeProblem(error: unknown): string {
  return (
    (error instanceof ApiProblem ? PROBLEMS[error.code] : undefined) ??
    'Der Wechsel konnte nicht gespeichert werden. Bitte später erneut versuchen.'
  );
}

/**
 * Path of the change.
 *
 * @param mandate the mandate
 * @returns the path
 */
function path(mandate: Mandate): string {
  return `/api/mandates/${encodeURIComponent(mandate.id)}/policyholder-change`;
}

/**
 * Records or replaces the change in the open version; without one the next version opens (042
 * FR-001, FR-003).
 *
 * @param mandate the mandate as read
 * @param facts reason and days
 * @param holder the new policyholder
 * @returns the mandate with the change
 */
export function changePolicyholder(
  mandate: Mandate,
  facts: ChangeFacts,
  holder: HolderInput,
): Promise<Mandate> {
  return apiRequest<Mandate>('PUT', path(mandate), {
    version: mandate.version,
    // An empty choice or date goes as null, so the server names the missing field.
    reason: facts.reason === '' ? null : facts.reason,
    effectiveOn: facts.effectiveOn === '' ? null : facts.effectiveOn,
    knownOn: facts.reason === 'FARM_TRANSFER' && facts.knownOn !== '' ? facts.knownOn : null,
    ...holder,
  });
}

/**
 * Withdraws the change of the open version after the confirmation (042 FR-006).
 *
 * @param mandate the mandate as read
 * @returns the mandate with the previous policyholder
 */
export function withdrawPolicyholderChange(mandate: Mandate): Promise<Mandate> {
  return apiRequest<Mandate>('POST', `${path(mandate)}/withdrawal`, {
    version: mandate.version,
    confirmed: true,
  });
}

/**
 * The change of the open version, if it has one.
 *
 * @param mandate the mandate
 * @returns the change, or undefined
 */
export function openChange(mandate: Mandate): PolicyholderChange | undefined {
  return mandate.policyholderChanges.find((change) => !change.closed);
}

/**
 * Tells whether a termination by the acquirer counts (042 FR-011): the previous policyholder then
 * keeps paying (FR-014), and the change stays as it is (FR-016).
 *
 * @param mandate the mandate
 * @returns true if so
 */
export function terminatedByAcquirer(mandate: Mandate): boolean {
  const kind = mandate.termination?.kind;
  return kind === 'ACQUIRER_IMMEDIATE' || kind === 'ACQUIRER_YEAR_END';
}

/**
 * Tells whether the policyholder can be changed (042 FR-001, FR-016), not while the terminated
 * mandate is set to 0,00 € (045 FR-007); the server checks it again.
 *
 * @param mandate the mandate
 * @returns true if so
 */
export function policyholderChangeable(mandate: Mandate): boolean {
  return (
    mandate.status !== 'ARCHIVED' &&
    mandate.lastVersion !== undefined &&
    mandate.zeroVersion === undefined &&
    !terminatedByAcquirer(mandate)
  );
}
