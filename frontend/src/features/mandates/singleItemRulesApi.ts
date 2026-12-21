/**
 * Request of the rules for single items above the value limit for the position form (019 FR-002,
 * FR-014; contracts/openapi.yaml: getSingleItemRules).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The rules valid today as the API carries them. */
export type SingleItemRules = components['schemas']['SingleItemRules'];

/**
 * Loads the rules for single items valid today.
 *
 * @returns the rules, for example `{ valueLimit: "50000.00", outsideSharePercent: "50", … }`
 */
export function getSingleItemRules(): Promise<SingleItemRules> {
  return apiRequest<SingleItemRules>('GET', '/api/organisation/single-item-rules');
}
