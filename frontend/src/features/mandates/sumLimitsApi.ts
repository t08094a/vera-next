/**
 * Request of the highest share of the clearance costs for form and detail page (013 FR-005,
 * FR-010; contracts/openapi.yaml: getSumLimits).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The highest share as the API carries it. */
export type SumLimits = components['schemas']['SumLimits'];

/**
 * Loads the highest share of the clearance costs.
 *
 * @returns the share, for example `{ clearanceMaxPercent: "15" }`
 */
export function getSumLimits(): Promise<SumLimits> {
  return apiRequest<SumLimits>('GET', '/api/organisation/sum-limits');
}
