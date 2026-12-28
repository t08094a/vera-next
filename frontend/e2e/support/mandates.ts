/**
 * Helpers for end-to-end tests of the mandate form and API (007 US1, US2). All data is invented.
 */
import type { Locator, Page } from '@playwright/test';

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
 * Closes version 1 in its dialog with today as the day the documents were handed over (033 FR-006).
 *
 * @param dialog the open dialog „Version 1 abschließen“
 */
export async function confirmFirstVersion(dialog: Locator): Promise<void> {
  await dialog
    .getByLabel('Unterlagen ausgehändigt am')
    .fill(new Intl.DateTimeFormat('sv-SE', { timeZone: 'Europe/Berlin' }).format(new Date()));
  await dialog.getByRole('button', { name: 'Abschließen' }).click();
}

/**
 * Reads „Mandat 30001“ from the heading of the mandate page, without the name behind it
 * (033 FR-012).
 *
 * @param page the open mandate page
 * @returns the beginning of the heading
 */
export async function numberTitle(page: Page): Promise<string> {
  const heading = page.getByRole('heading', { name: /^Mandat \d{5} – / });
  return /^Mandat \d{5}/.exec((await heading.textContent()) ?? '')?.[0] ?? '';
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
      policyholder: { lastName: 'Erika Mustermann' },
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
 * Creates a mandate of a farm with gross single values and without a statement on "Optierend" (008).
 * The sums 1 to 4 are 0.00 until positions are added (017 FR-001, FR-002).
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
export async function createFarmMandate(page: Page, name: string): Promise<string> {
  return page.evaluate(async (policyholder) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const content = {
      policyholder: { lastName: policyholder },
      address: { street: 'Hofweg', houseNumber: '3', postalCode: '84028', city: 'Landshut' },
      directDebit: true,
      bankAccount: { accountHolder: policyholder, iban: 'DE89370400440532013000' },
      validFrom: '2026-01-01',
      publicNote: 'öffentliche Bemerkung',
      vatDeductible: null,
      insuredSums: {
        harvestValue: '0.00',
        deadStock: '0.00',
        deadStockCommercial: '0.00',
        deadStockSingleItems: '0.00',
        livestock: '0.00',
        householdContents: '0.00',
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

/**
 * Adds one general position per given sum over the API of the logged in page, so that the sum
 * shows amount × quantity (017 FR-001: the sums 1 to 4 follow their positions). In the dead stock
 * an amount per piece above the value limit (019) would need single item details, so larger sums
 * there are given as several pieces.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param amounts amount per piece, or amount and quantity, per field name of a sum 1 to 4, for
 *   example `{ livestock: '23800.00', deadStock: { amount: '29750.00', quantity: '4' } }`
 */
export async function addWholeSumPositions(
  page: Page,
  id: string,
  amounts: Readonly<
    Record<string, string | { readonly amount: string; readonly quantity: string }>
  >,
): Promise<void> {
  const entries = Object.entries(amounts).map(
    ([insuredSum, value]) =>
      [
        insuredSum,
        typeof value === 'string' ? value : value.amount,
        typeof value === 'string' ? '1' : value.quantity,
      ] as const,
  );
  await page.evaluate(
    async ([mandateId, entries]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      const path = `/api/mandates/${mandateId}`;
      let version = ((await (await fetch(path)).json()) as { version: number }).version;
      for (const [insuredSum, amount, quantity] of entries) {
        const response = await fetch(`${path}/positions`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(token),
          },
          body: JSON.stringify({
            version,
            position: { kind: 'GENERAL', insuredSum, title: 'Bestand', amount, quantity },
          }),
        });
        if (response.status !== 200) {
          throw new Error(`position failed: ${String(response.status)}`);
        }
        version = ((await response.json()) as { version: number }).version;
      }
    },
    [id, entries] as const,
  );
}

/**
 * Adds positions „Gerät 1“, „Gerät 2“ and so on over the API of the logged in page.
 *
 * @param page the logged in page
 * @param id the mandate
 * @param count how many
 */
export async function addPositions(page: Page, id: string, count: number): Promise<void> {
  await page.evaluate(
    async ([path, count]) => {
      const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
      let { version } = (await (await fetch(path)).json()) as { version: number };
      for (let index = 1; index <= count; index += 1) {
        const title = `Gerät ${String(index)}`;
        const response = await fetch(`${path}/positions`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': decodeURIComponent(token),
          },
          body: JSON.stringify({
            version,
            position: {
              kind: 'GENERAL',
              insuredSum: 'livestock',
              title,
              amount: '10.00',
              quantity: '1',
            },
          }),
        });
        if (response.status !== 200) {
          throw new Error(`position failed: ${String(response.status)}`);
        }
        ({ version } = (await response.json()) as { version: number });
      }
    },
    [`/api/mandates/${id}`, count] as const,
  );
}
