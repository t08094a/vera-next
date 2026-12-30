/**
 * Own proposals of positions for the list of all trusted persons (048 contracts/api.md, tag
 * position-proposals).
 */
import { ApiProblem, apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** Template and proposal of a stored position. */
export type PositionTemplateState = components['schemas']['PositionTemplateState'];

/** An own proposal with what was decided. */
export type OwnProposal = components['schemas']['OwnProposal'];

/** Path of the own proposals. */
const BASE = '/api/position-proposals';

/**
 * Loads whether a stored position has a template or an open proposal (048 FR-003, FR-019).
 *
 * @param mandateId the mandate
 * @param positionId the position
 * @returns the state
 */
export function getPositionTemplateState(
  mandateId: string,
  positionId: string,
): Promise<PositionTemplateState> {
  return apiRequest(
    'GET',
    `/api/mandates/${encodeURIComponent(mandateId)}/positions/${encodeURIComponent(positionId)}/template`,
  );
}

/**
 * Loads the own proposals (048 FR-004).
 *
 * @returns the proposals, newest first
 */
export async function listOwnProposals(): Promise<readonly OwnProposal[]> {
  const answer = await apiRequest<components['schemas']['OwnProposals']>('GET', BASE);
  return answer.proposals;
}

/**
 * Counts the decisions the trusted person has not seen yet (048 FR-011).
 *
 * @returns the number
 */
export async function countUnseenProposals(): Promise<number> {
  const answer = await apiRequest<components['schemas']['UnseenProposalCount']>(
    'GET',
    `${BASE}/unseen-count`,
  );
  return answer.unseen;
}

/**
 * Marks all decisions made so far as seen (048 FR-011).
 *
 * @returns nothing
 */
export function markProposalsSeen(): Promise<undefined> {
  return apiRequest('POST', `${BASE}/seen`);
}

/**
 * Withdraws an open proposal; the server deletes it (048 FR-004).
 *
 * @param id the proposal
 * @returns nothing
 */
export function withdrawProposal(id: string): Promise<undefined> {
  return apiRequest('DELETE', `${BASE}/${encodeURIComponent(id)}`);
}

/**
 * Describes why a proposal could not be withdrawn.
 *
 * @param error the error
 * @returns the German message
 */
export function withdrawalProblemText(error: unknown): string {
  if (error instanceof ApiProblem) {
    if (error.code === 'PROPOSAL_DECIDED') {
      return 'Über diesen Vorschlag wurde inzwischen entschieden.';
    }
    if (error.code === 'NOT_FOUND') {
      return 'Diesen Vorschlag gibt es nicht mehr.';
    }
  }
  return 'Der Vorschlag konnte nicht zurückgezogen werden. Bitte erneut versuchen.';
}
