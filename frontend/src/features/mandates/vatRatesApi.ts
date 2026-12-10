/**
 * Request of the VAT rates for the conversion preview (008 FR-012; contracts/openapi.yaml:
 * getVatRates).
 */
import { apiRequest } from '../../shared/api/client';
import type { components } from '../../shared/api/schema';

/** The rates the administrators offer, in their order. */
export type VatRates = components['schemas']['VatRates'];

/**
 * Loads the VAT rates.
 *
 * @returns the rates, exactly one of them preselected
 */
export function getVatRates(): Promise<VatRates> {
  return apiRequest<VatRates>('GET', '/api/organisation/vat-rates');
}
