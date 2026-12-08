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
