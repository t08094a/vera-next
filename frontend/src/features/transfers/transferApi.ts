/**
 * Transfers of mandates to another trusted person (contracts/openapi.yaml: listTransfers,
 * countTransfers, listTransferCandidates, offerTransfer, acceptTransfer, refuseTransfer,
 * withdrawTransfer; after an absence listAbsenceTransfers, listAbsenceTransferCandidates,
 * offerAbsenceTransfer, withdrawAbsenceTransfer; 049).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** A transfer as a trusted person sees it. */
export type MandateTransfer = components['schemas']['MandateTransfer'];

/** A transfer as the office and the administration see it. */
export type AbsenceTransfer = components['schemas']['AbsenceTransfer'];

/** Locked accounts with mandates and the transfers after an absence. */
export type AbsenceTransfers = components['schemas']['AbsenceTransfers'];

/** Mandates to choose from and who can take them over. */
export type TransferCandidates = components['schemas']['TransferCandidates'];

/** A mandate to choose. */
export type TransferCandidate = TransferCandidates['mandates'][number];

/** What an offer names. */
export type TransferOffer = components['schemas']['TransferOffer'];

/** Why mandates change hands. */
export type TransferReason = components['schemas']['TransferReason'];

/** Why a mandate does not change hands. */
export type TransferObstacle = components['schemas']['TransferObstacle'];

/** State of a transfer. */
export type TransferStatus = components['schemas']['TransferStatus'];

/** How a trusted person ends an open transfer, as in the path. */
export type Decision = 'acceptance' | 'refusal' | 'withdrawal';

/** Path of the own transfers. */
const TRANSFERS = '/api/mandates/transfers';

/** Path of the transfers after an absence. */
const ABSENCE_TRANSFERS = '/api/absence-transfers';

/**
 * Loads the own transfers, the newest first (049 FR-006, FR-011).
 *
 * @returns the transfers to and from the logged in person
 */
export async function listTransfers(): Promise<readonly MandateTransfer[]> {
  const answer = await apiRequest<components['schemas']['MandateTransfers']>('GET', TRANSFERS);
  return answer.transfers;
}

/**
 * Counts the offers that wait for a decision of the logged in person (049 FR-006).
 *
 * @returns the number
 */
export async function countIncoming(): Promise<number> {
  const answer = await apiRequest<components['schemas']['TransferCount']>(
    'GET',
    `${TRANSFERS}/count`,
  );
  return answer.incoming;
}

/**
 * Loads the own mandates and who can take them over (049 FR-001, FR-002, FR-004).
 *
 * @returns the selection
 */
export function listCandidates(): Promise<TransferCandidates> {
  return apiRequest<TransferCandidates>('GET', `${TRANSFERS}/candidates`);
}

/**
 * Offers own mandates (049 FR-001 to FR-005).
 *
 * @param offer person, reason and mandates
 * @returns the open transfer
 */
export function offerTransfer(offer: TransferOffer): Promise<MandateTransfer> {
  return apiRequest<MandateTransfer>('POST', TRANSFERS, offer);
}

/**
 * Accepts, refuses or withdraws an offer (049 FR-007, FR-011).
 *
 * @param id the transfer
 * @param decision what happens to it
 * @returns the closed transfer
 */
export function decideTransfer(id: string, decision: Decision): Promise<MandateTransfer> {
  return apiRequest<MandateTransfer>('POST', `${TRANSFERS}/${encodeURIComponent(id)}/${decision}`);
}

/**
 * Loads the locked accounts with mandates and the transfers after an absence (049 FR-013, FR-016).
 *
 * @returns people and transfers
 */
export function listAbsenceTransfers(): Promise<AbsenceTransfers> {
  return apiRequest<AbsenceTransfers>('GET', ABSENCE_TRANSFERS);
}

/**
 * Loads the mandates of a locked person and who can take them over (049 FR-014).
 *
 * @param from the locked person
 * @returns the selection
 */
export function listAbsenceCandidates(from: string): Promise<TransferCandidates> {
  return apiRequest<TransferCandidates>(
    'GET',
    `${ABSENCE_TRANSFERS}/candidates?from=${encodeURIComponent(from)}`,
  );
}

/**
 * Offers mandates of a locked person (049 FR-013 to FR-015).
 *
 * @param from the locked person
 * @param offer person, reason and mandates
 * @returns the open transfer
 */
export function offerAbsenceTransfer(from: string, offer: TransferOffer): Promise<AbsenceTransfer> {
  return apiRequest<AbsenceTransfer>('POST', ABSENCE_TRANSFERS, { from, ...offer });
}

/**
 * Takes an offer after an absence back (049 FR-016).
 *
 * @param id the transfer
 * @returns the closed transfer
 */
export function withdrawAbsenceTransfer(id: string): Promise<AbsenceTransfer> {
  return apiRequest<AbsenceTransfer>(
    'POST',
    `${ABSENCE_TRANSFERS}/${encodeURIComponent(id)}/withdrawal`,
  );
}
