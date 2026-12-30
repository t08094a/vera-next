/** Invented transfers of mandates for tests (049). */
import type {
  AbsenceTransfer,
  MandateTransfer,
  TransferCandidates,
} from '../features/transfers/transferApi';
import type { StubAnswer } from './session';

/** ID of the transfer of these tests. */
export const TRANSFER_ID = 'TTTTTTTTTTTTTTTTTTTTTT';

/** The person who can take over mandates. */
export const RECIPIENT = {
  id: '11111111-1111-4111-8111-111111111111',
  name: 'Nora Nachfolgerin',
  phone: '0999 123',
} as const;

/** An account that is locked. */
export const LOCKED_PERSON = {
  id: '22222222-2222-4222-8222-222222222222',
  name: 'Verena Vertrauen',
  mandateCount: 2,
} as const;

/** What both views of an open transfer have in common. */
const OPEN = {
  id: TRANSFER_ID,
  from: 'Verena Vertrauen',
  to: 'Nora Nachfolgerin',
  byStaff: false,
  reason: 'SUCCESSION',
  status: 'OPEN',
  offeredAt: '2026-11-29T09:00:00Z',
  decidedAt: null,
  mandateNumbers: [10001, 10002, 10003],
  keptBack: [],
} as const;

/**
 * An open transfer to the logged in person.
 *
 * @param extra fields to change
 * @returns the transfer
 */
export function transfer(extra: Partial<MandateTransfer> = {}): MandateTransfer {
  return {
    ...OPEN,
    mandateNumbers: [...OPEN.mandateNumbers],
    keptBack: [],
    direction: 'INCOMING',
    ...extra,
  };
}

/**
 * An open transfer after an absence.
 *
 * @param extra fields to change
 * @returns the transfer
 */
export function absenceTransfer(extra: Partial<AbsenceTransfer> = {}): AbsenceTransfer {
  return {
    ...OPEN,
    mandateNumbers: [...OPEN.mandateNumbers],
    keptBack: [],
    byStaff: true,
    reason: 'ABSENCE',
    ...extra,
  };
}

/**
 * ID of an invented mandate.
 *
 * @param letter its letter
 * @returns the ID
 */
export function mandateId(letter: string): string {
  return letter.repeat(22);
}

/**
 * A mandate that can be handed over.
 *
 * @param letter the letter of its ID; the number follows from it
 * @param extra fields to change
 * @returns the mandate
 */
export function candidate(
  letter: string,
  extra: Partial<TransferCandidates['mandates'][number]> = {},
): TransferCandidates['mandates'][number] {
  return {
    id: mandateId(letter),
    number: 10001 + letter.charCodeAt(0) - 'A'.charCodeAt(0),
    policyholderName: `Mitglied ${letter}`,
    status: 'RUNNING',
    obstacles: [],
    ...extra,
  };
}

/**
 * The session of an account with a renewed login.
 *
 * @param roles its roles
 * @param reauthenticatedUntil end of the renewed login, or null
 * @returns the answer of the server
 */
export function transferSession(
  roles: readonly string[] = ['TRUSTED_PERSON'],
  reauthenticatedUntil: string | null = '2099-01-01T00:00:00Z',
): Readonly<Record<string, StubAnswer>> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'konto.a', roles, reauthenticatedUntil },
    },
  };
}
