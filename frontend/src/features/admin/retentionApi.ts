/**
 * Requests of the retention administration (004 contracts/openapi.yaml, tag admin).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** Deletion holds, open approval and restore state (RetentionOverview). */
export type RetentionOverview = components['schemas']['RetentionOverview'];

/** A deletion hold (Hold). */
export type Hold = components['schemas']['Hold'];

/** An approval of a retention run, with counts only (Approval). */
export type Approval = components['schemas']['Approval'];

/** The state after a restore of the database (RestoreState). */
export type RestoreState = components['schemas']['RestoreState'];

/** Body of a new deletion hold (HoldInput). */
export type HoldInput = components['schemas']['HoldInput'];

/**
 * Loads the overview of the retention administration.
 *
 * @returns holds, approval and restore state
 */
export function getRetentionOverview(): Promise<RetentionOverview> {
  return apiRequest<RetentionOverview>('GET', '/api/admin/retention');
}

/**
 * Approves the open approval of a retention run (FR-005a); needs a renewed login.
 *
 * @param id the approval
 * @returns the approved approval
 */
export function approveRetentionRun(id: string): Promise<Approval> {
  return apiRequest<Approval>('POST', `/api/admin/retention/approvals/${encodeURIComponent(id)}`);
}

/**
 * Confirms after a restore that the deletion holds are current (FR-016); needs a renewed login.
 *
 * @returns the state with the confirmation
 */
export function confirmRestoreHolds(): Promise<RestoreState> {
  return apiRequest<RestoreState>('POST', '/api/admin/retention/restore/confirmation');
}

/**
 * Sets a deletion hold (FR-011); needs a renewed login. The answer is the same whether or not a
 * mandate with the number exists (FR-011a).
 *
 * @param input scope, number, reason and note
 * @returns the hold
 */
export function setDeletionHold(input: HoldInput): Promise<Hold> {
  return apiRequest<Hold>('POST', '/api/admin/retention/holds', input);
}

/**
 * Requests the lifting of a hold; it takes effect at the earliest after 7 days.
 *
 * @param id `INSTANCE` or `M-<number>`
 * @returns the hold
 */
export function requestHoldLift(id: string): Promise<Hold> {
  return apiRequest<Hold>('POST', `/api/admin/retention/holds/${encodeURIComponent(id)}/lift`);
}

/**
 * Revokes a requested lifting; the hold stays.
 *
 * @param id `INSTANCE` or `M-<number>`
 * @returns the hold
 */
export function revokeHoldLift(id: string): Promise<Hold> {
  return apiRequest<Hold>('DELETE', `/api/admin/retention/holds/${encodeURIComponent(id)}/lift`);
}

/**
 * Tells whether the retention administration needs an action: an open approval, an unconfirmed
 * restore or a requested lifting of a hold (004 contracts/ui.md: Routen).
 *
 * @param overview the overview, possibly incomplete
 * @returns whether to show the attention mark
 */
export function needsAttention(overview: Partial<RetentionOverview>): boolean {
  const holds: readonly Hold[] = Array.isArray(overview.holds) ? overview.holds : [];
  return (
    overview.approval?.status === 'PENDING' ||
    (overview.restore !== undefined && overview.restore.holdsConfirmedAt === undefined) ||
    holds.some((hold) => hold.liftEffectiveAt !== undefined)
  );
}
