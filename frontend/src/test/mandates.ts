/**
 * Invented mandate of the frontend tests.
 */
import type { Mandate } from '../features/mandates/mandateFormValues';

/** ID of the test mandate. */
export const MANDATE_ID = 'AAAAAAAAAAAAAAAAAAAAAA';

/**
 * A stored active mandate.
 *
 * @param extra fields to change
 * @returns the mandate
 */
export function testMandate(extra: Partial<Mandate> = {}): Mandate {
  return {
    id: MANDATE_ID,
    mandateNumber: 10042,
    status: 'ACTIVE',
    termination: null,
    pastTerminations: [],
    policyholderChanges: [],
    revocationUndo: null,
    lettersAddable: true,
    deletableUntil: null,
    objectionPossibleUntil: null,
    documentsHandedOverOn: null,
    version: 2,
    totalSumNew: '100.00',
    totalSumPrevious: '0.00',
    content: {
      policyholder: { firstName: 'Erika', lastName: 'Mustermann', contact: null },
      address: { street: 'Musterweg', houseNumber: '12a', postalCode: '80331', city: 'München' },
      directDebit: false,
      bankAccount: null,
      validFrom: '2026-01-01',
      memberSince: null,
      publicNote: null,
      internalNote: null,
      vatDeductible: null,
      insuredSums: {
        harvestValue: '100.00',
        deadStock: '0.00',
        deadStockCommercial: '0.00',
        deadStockSingleItems: '0.00',
        livestock: '0.00',
        householdContents: '0.00',
        precautionaryCover: '0.00',
        fireBrigadeCosts: '0.00',
        clearanceAndSalvageCosts: '0.00',
      },
    },
    ...extra,
  };
}

/** The closed version 1 of a mandate. */
export const CLOSED_VERSION: NonNullable<Mandate['lastVersion']> = {
  number: 1,
  validFrom: '2026-01-01',
  closedAt: '2026-01-02T09:00:00Z',
  kind: 'NEW',
};

/**
 * A farm transfer in version 2 (042).
 *
 * @param extra fields to change
 * @returns the change
 */
export function testChange(
  extra: Partial<Mandate['policyholderChanges'][number]> = {},
): Mandate['policyholderChanges'][number] {
  return {
    versionNumber: 2,
    reason: 'FARM_TRANSFER',
    effectiveOn: '2026-10-01',
    knownOn: null,
    closed: true,
    documentsHandedOverOn: null,
    previousPolicyholder: 'Altbauer Hof GbR',
    previousDirectDebit: false,
    ...extra,
  };
}
