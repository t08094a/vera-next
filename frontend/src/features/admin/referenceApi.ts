/**
 * Request of the state of the reference values for the page „Prüfgrenzen“ (014 FR-016, FR-019,
 * FR-021; contracts/openapi.yaml: getAdminReferenceValues).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** State, current values and price history. */
export type AdminReferenceValues = components['schemas']['AdminReferenceValues'];

/** State of one source. */
export type ReferenceSourceStatus = components['schemas']['ReferenceSourceStatus'];

/**
 * Loads the state of the reference values.
 *
 * @returns the state of both sources and the price history
 */
export function getAdminReferenceValues(): Promise<AdminReferenceValues> {
  return apiRequest<AdminReferenceValues>('GET', '/api/admin/reference-values');
}
