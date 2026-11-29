/**
 * End-to-end tests of US3 "Eigene Mandate auflisten und öffnen", acceptance scenarios 1 to 5
 * (tasks.md T073).
 *
 * Uses the fresh test accounts `e2e.26` (A), `e2e.27` (B) and `e2e.28` (without mandates), each in
 * its own browser context. Scenario 5 checks that list and view are delivered; that the reads are
 * recorded with user, time and mandates before delivery is checked by `ReadMandatesIT.recordsReads`
 * and `ReadMandatesIT.noDataWithoutReadEvent`, because the log is not visible in the interface.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { loggedInAs } from './support/session';

/**
 * Opens a new browser context and logs in a seeded account.
 *
 * @param browser the browser
 * @param username the account
 * @returns the logged in page
 */
async function personPage(browser: Browser, username: string): Promise<Page> {
  const context = await browser.newContext();
  const page = await context.newPage();
  await loggedInAs(page, username);
  return page;
}

/**
 * Creates a mandate over the API of the logged in page.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function createMandate(page: Page, name: string): Promise<string> {
  return page.evaluate(async (policyholder) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const sums = Object.fromEntries(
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
      ].map((field) => [field, '100']),
    );
    const response = await fetch('/api/mandates', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: JSON.stringify({
        creationRequestId: crypto.randomUUID(),
        content: {
          policyholder: {
            name: policyholder,
            contact: { phone: null, mobile: null, email: 'test@example.org' },
          },
          address: { street: 'Musterweg', houseNumber: '1', postalCode: '80331', city: 'München' },
          directDebit: true,
          bankAccount: { accountHolder: policyholder, iban: 'DE89370400440532013000' },
          validFrom: '2026-01-01',
          publicNote: 'öffentliche Bemerkung',
          vatDeductible: true,
          insuredSums: sums,
        },
      }),
    });
    if (response.status !== 201) {
      throw new Error(`creation failed: ${String(response.status)}`);
    }
    return ((await response.json()) as { id: string }).id;
  }, name);
}

test('1 bis 3 und 5: jede Person sieht und öffnet nur eigene Mandate', async ({ browser }) => {
  const a = await personPage(browser, 'e2e.26');
  const b = await personPage(browser, 'e2e.27');
  const ownId = await createMandate(a, 'Anna Eigen');
  const foreignId = await createMandate(b, 'Bruno Fremd');

  await a.reload();
  await expect(a.getByRole('cell', { name: 'Anna Eigen' })).toBeVisible();
  await expect(a.getByText('Bruno Fremd')).toHaveCount(0);
  await expect(a.getByRole('cell', { name: 'aktiv' })).toBeVisible();

  await a
    .getByRole('row', { name: /Anna Eigen/ })
    .getByRole('link')
    .click();
  await expect(a).toHaveURL(new RegExp(`/mandate/${ownId}$`));
  await expect(a.getByText('DE89 3704 0044 0532 0130 00')).toBeVisible();
  await expect(a.getByText('test@example.org')).toBeVisible();
  await expect(a.getByText('öffentliche Bemerkung')).toBeVisible();
  await expect(a.getByText('900,00')).toBeVisible();

  await a.goto(`/mandate/${foreignId}`);
  const foreign = await a.getByRole('alert').textContent();
  await a.goto('/mandate/AAAAAAAAAAAAAAAAAAAAAA');
  const unknown = await a.getByRole('alert').textContent();
  expect(foreign).toMatch(/gibt es nicht/);
  expect(unknown).toBe(foreign);
  await expect(a.getByText('Bruno Fremd')).toHaveCount(0);
});

test('4: ohne Mandate Hinweis auf leere Liste und „Neues Mandat“', async ({ browser }) => {
  const page = await personPage(browser, 'e2e.28');

  await expect(page.getByText(/noch keine aktiven Mandate/)).toBeVisible();
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
});
