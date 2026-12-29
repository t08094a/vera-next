/** Invented proposals for templates and free positions for tests (048). */
import type { OtherPositionsRow } from '../features/office/otherPositionsApi';
import type { OfficeProposal } from '../features/office/proposalsApi';
import type { OwnProposal } from '../features/mandates/proposalsApi';

/** ID of the proposal of these tests. */
export const PROPOSAL_ID = 'P'.repeat(22);

/**
 * An open own proposal.
 *
 * @param extra fields to change
 * @returns the proposal
 */
export function ownProposal(extra: Partial<OwnProposal> = {}): OwnProposal {
  return {
    id: PROPOSAL_ID,
    insuredSum: 'deadStock',
    title: 'Hofkran',
    kind: 'GENERAL',
    status: 'OPEN',
    proposedAt: '2026-12-29T09:00:00Z',
    ...extra,
  };
}

/**
 * An open proposal as those who decide see it.
 *
 * @param extra fields to change
 * @returns the proposal
 */
export function officeProposal(extra: Partial<OfficeProposal> = {}): OfficeProposal {
  return { ...ownProposal(), proposedBy: 'Verena Vertrauen', ...extra };
}

/**
 * A row of the evaluation.
 *
 * @param title the title
 * @param extra fields to change
 * @returns the row
 */
export function otherRow(title: string, extra: Partial<OtherPositionsRow> = {}): OtherPositionsRow {
  return {
    insuredSum: 'deadStock',
    key: title.toLowerCase(),
    title,
    count: 2,
    total: '3000.00',
    smallest: '1000.00',
    largest: '2000.00',
    ...extra,
  };
}
