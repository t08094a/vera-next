import type { components } from '../api/schema';
import { checkIban, normalizeIban } from '../format/iban';

/** One bank of the directory (007 contracts/openapi.yaml: Bank). */
export type Bank = components['schemas']['Bank'];

/** The bank sort code directory in use (007 contracts/openapi.yaml: BankDirectory). */
export type BankDirectory = components['schemas']['BankDirectory'];

/** Result of a lookup: the bank, unknown bank code, or nothing to show. */
export type BankLookup =
  | { readonly kind: 'bank'; readonly bank: Bank }
  | { readonly kind: 'unknown' }
  | { readonly kind: 'none' };

/**
 * Loads the whole directory. The browser revalidates with the ETag, so an unchanged directory
 * costs only a short request. The IBAN never leaves the browser for a lookup (007 FR-012).
 *
 * @returns the directory
 * @throws {Error} if it cannot be loaded
 */
export async function fetchBankDirectory(): Promise<BankDirectory> {
  const response = await fetch('/api/bank-directory', {
    headers: { Accept: 'application/json' },
    credentials: 'same-origin',
    redirect: 'error',
    cache: 'no-cache',
  });
  if (!response.ok) {
    throw new Error(`Bank directory not available (${String(response.status)})`);
  }
  return (await response.json()) as BankDirectory;
}

/**
 * Finds the bank of a valid German IBAN; characters 5 to 12 are the bank code.
 *
 * @param directory the directory
 * @param iban the IBAN as typed
 * @returns the bank, `unknown` for a bank code not listed, `none` for other IBANs
 */
export function lookupBank(directory: BankDirectory, iban: string): BankLookup {
  const normalized = normalizeIban(iban);
  if (!normalized.startsWith('DE') || !checkIban(normalized).valid) {
    return { kind: 'none' };
  }
  const bank = Object.hasOwn(directory.banks, normalized.slice(4, 12))
    ? directory.banks[normalized.slice(4, 12)]
    : undefined;
  return bank === undefined ? { kind: 'unknown' } : { kind: 'bank', bank };
}
