/**
 * Invented hits of the search for positions (026) for the frontend tests.
 */
import type { PositionHit } from '../features/search/searchApi';
import { MANDATE_ID } from './mandates';

/** ID of the found position. */
export const POSITION_ID = 'PPPPPPPPPPPPPPPPPPPPPP';

/**
 * A hit that is insured today.
 *
 * @param extra fields to change
 * @returns the hit
 */
export function testHit(extra: Partial<PositionHit> = {}): PositionHit {
  return {
    mandateId: MANDATE_ID,
    mandateNumber: 10042,
    policyholderName: 'Huber, Anna',
    archived: false,
    terminationKind: null,
    terminationEndsOn: null,
    versionNumber: null,
    positionId: POSITION_ID,
    title: 'Vario 724',
    amount: '45000.00',
    quantity: '1',
    insuredSum: 'deadStock',
    groupName: 'Maschinenhalle',
    buildingName: null,
    matches: [{ field: 'vehicle.registrationPlate', text: 'NEA-AB 123' }],
    state: 'CURRENT',
    stateVersion: null,
    stateDate: null,
    ...extra,
  };
}
