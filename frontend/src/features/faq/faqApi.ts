/**
 * Request of the frequently asked questions for trusted persons (038 contracts/api.md).
 */
import type { components } from '../../shared/api/schema';
import { apiRequest } from '../../shared/api/client';

/** A question with its topic and answer (FaqEntry). */
export type FaqEntry = components['schemas']['FaqEntry'];

/**
 * Loads the questions in the order of the administrators (038 FR-002).
 *
 * @returns the entries; empty if the administrators removed all
 */
export async function getFaq(): Promise<readonly FaqEntry[]> {
  const faq = await apiRequest<components['schemas']['Faq']>('GET', '/api/organisation/faq');
  return faq.entries;
}
