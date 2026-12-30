/** Invented notices to the office for tests (046). */
import type { OfficeNotice, OfficeNoticeDetails } from '../features/office/officeApi';
import type { StubAnswer } from './session';

/** ID of the notice of these tests. */
export const NOTICE_ID = 'NNNNNNNNNNNNNNNNNNNNNN';

/**
 * A new notice of an increase.
 *
 * @param extra fields to change
 * @returns the notice
 */
export function notice(extra: Partial<OfficeNotice> = {}): OfficeNotice {
  return {
    id: NOTICE_ID,
    kind: 'INCREASE',
    occurredAt: '2026-11-29T09:00:00Z',
    progress: { status: 'NEW', query: null, seen: null, done: null },
    mandateState: 'AVAILABLE',
    mandateNumber: 10001,
    policyholderName: 'Erika Beispiel',
    trustedPerson: 'Verena Vertrauen',
    totalSum: '3400.00',
    transfer: null,
    ...extra,
  };
}

/**
 * The details of a notice.
 *
 * @param about fields of the notice to change
 * @param extra other fields to change
 * @returns the details
 */
export function details(
  about: Partial<OfficeNotice> = {},
  extra: Partial<OfficeNoticeDetails> = {},
): OfficeNoticeDetails {
  return {
    notice: notice(about),
    version: {
      number: 2,
      validFrom: '2026-12-01',
      totalSumBefore: '3000.00',
      totalSumAfter: '3400.00',
      sums: [{ field: 'harvestValue', before: '1000.00', after: '1400.00' }],
      positions: { added: 1, changed: 2, removed: 0 },
      policyholderChanged: false,
      liftedAt: null,
    },
    certificate: true,
    signedCertificates: [],
    termination: null,
    queries: [],
    ...extra,
  };
}

/** Values of a notice that three mandates changed hands (049). */
export const TRANSFERRED: Partial<OfficeNotice> = {
  kind: 'TRANSFERRED',
  mandateState: 'UNAVAILABLE',
  mandateNumber: null,
  policyholderName: null,
  trustedPerson: null,
  totalSum: null,
  transfer: {
    from: 'Verena Vertrauen',
    to: 'Nora Nachfolgerin',
    reason: 'SUCCESSION',
    mandateNumbers: [10001, 10002, 10003],
  },
};

/**
 * Session of an account of the office.
 *
 * @param role its role
 * @returns the answer of the server
 */
export function officeSession(
  role: 'OFFICE_MANAGER' | 'OFFICE_CLERK' = 'OFFICE_MANAGER',
): Readonly<Record<string, StubAnswer>> {
  return {
    'GET /api/auth/session': {
      status: 200,
      body: { step: 'AUTHENTICATED', username: 'gf.a', roles: [role] },
    },
  };
}
