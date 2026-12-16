/**
 * Helpers for end-to-end tests of the mandate form and API (007 US1, US2). All data is invented.
 */
import type { Page } from '@playwright/test';

/** Answer of a request sent from the page. */
export interface PageAnswer {
  /** HTTP status. */
  readonly status: number;
  /** Body as text. */
  readonly body: string;
}

/**
 * Finds a field of the mandate form by its label without the required marker.
 *
 * @param page the page
 * @param label the label
 * @returns the field
 */
export function field(page: Page, label: string): ReturnType<Page['getByLabel']> {
  return page.getByLabel(new RegExp(`^(\\d[a-c]?[.)] )?${label}( \\(Einzelwert\\))?( \\*)?$`));
}

/**
 * Sends `createMandate` from the logged in page with an IBAN, bypassing the form.
 *
 * @param page the logged in page
 * @param iban the IBAN without spaces
 * @returns status and body of the answer
 */
export async function createMandateWithIban(page: Page, iban: string): Promise<PageAnswer> {
  return page.evaluate(async (value) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const content = {
      policyholder: { name: 'Erika Mustermann' },
      address: { street: 'Musterweg', houseNumber: '1', postalCode: '80331', city: 'München' },
      directDebit: true,
      bankAccount: { accountHolder: 'Erika Mustermann', iban: value },
      validFrom: '2026-01-01',
      insuredSums: Object.fromEntries(
        [
          'harvestValue',
          'deadStock',
          'deadStockCommercial',
          'deadStockSingleItems',
          'livestock',
          'householdContents',
          'precautionaryCover',
          'fireBrigadeCosts',
          'clearanceAndSalvageCosts',
        ].map((name) => [name, '0']),
      ),
    };
    const response = await fetch('/api/mandates', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: JSON.stringify({ creationRequestId: crypto.randomUUID(), content }),
    });
    return { status: response.status, body: await response.text() };
  }, iban);
}

/**
 * Creates a mandate of a farm with gross sums and without a statement on "Optierend" (008).
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
export async function createFarmMandate(page: Page, name: string): Promise<string> {
  return page.evaluate(async (policyholder) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const content = {
      policyholder: { name: policyholder },
      address: { street: 'Hofweg', houseNumber: '3', postalCode: '84028', city: 'Landshut' },
      directDebit: true,
      bankAccount: { accountHolder: policyholder, iban: 'DE89370400440532013000' },
      validFrom: '2026-01-01',
      publicNote: 'öffentliche Bemerkung',
      vatDeductible: null,
      insuredSums: {
        harvestValue: '10700.00',
        deadStock: '119000.00',
        deadStockCommercial: '0.00',
        deadStockSingleItems: '2380.00',
        livestock: '23800.00',
        householdContents: '50000.00',
        precautionaryCover: '11900.00',
        fireBrigadeCosts: '5950.00',
        clearanceAndSalvageCosts: '1190.00',
      },
    };
    const response = await fetch('/api/mandates', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: JSON.stringify({ creationRequestId: crypto.randomUUID(), content }),
    });
    if (response.status !== 201) {
      throw new Error(`creation failed: ${String(response.status)}`);
    }
    return ((await response.json()) as { id: string }).id;
  }, name);
}
