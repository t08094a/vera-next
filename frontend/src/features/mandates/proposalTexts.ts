/** German texts of proposals for templates (048 contracts/ui.md). */
import type { OwnProposal } from './proposalsApi';

/** Names of the states. */
export const PROPOSAL_STATES: Readonly<Record<OwnProposal['status'], string>> = {
  OPEN: 'offen',
  ACCEPTED: 'angenommen',
  MERGED: 'zusammengeführt',
  REJECTED: 'abgelehnt',
};

/**
 * What a decision led to.
 *
 * @param proposal the proposal
 * @returns the title of the template, the reason of a rejection or a dash
 */
export function proposalResult(proposal: Pick<OwnProposal, 'templateTitle' | 'reason'>): string {
  if (proposal.reason !== undefined) {
    return proposal.reason;
  }
  return proposal.templateTitle === undefined ? '–' : `Vorlage „${proposal.templateTitle}“`;
}
