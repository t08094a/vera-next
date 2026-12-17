/**
 * Request of the reference values for the form of harvest values (014 FR-014, FR-020;
 * contracts/openapi.yaml: getReferenceValues).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The current reference values as the API carries them. */
export type ReferenceValues = components['schemas']['ReferenceValues'];

/** A yield per hectare of a crop. */
export type ReferenceYield = components['schemas']['ReferenceYield'];

/** An issue of the LfL-Preistelegramm. */
export type ReferencePriceIssue = components['schemas']['ReferencePriceIssue'];

/**
 * Loads the current reference values.
 *
 * @returns yields and the newest price issue
 */
export function getReferenceValues(): Promise<ReferenceValues> {
  return apiRequest<ReferenceValues>('GET', '/api/reference-values');
}
