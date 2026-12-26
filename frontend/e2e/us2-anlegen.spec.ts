/**
 * End-to-end tests of US2 "Neues Mandat anlegen", acceptance scenarios 1 to 5 (tasks.md T062).
 *
 * Uses the fresh test accounts `e2e.21` to `e2e.25`. All data is invented.
 */
import { expect, test, type Page, type Response } from '@playwright/test';
import { loggedInAs } from './support/session';

/**
 * Typed amounts of the single values 5 to 7; the sums 1 to 4 are only shown with 0,00 € (017
 * FR-005), and the clearance costs (1 Euro) stay below their highest share (feature 013).
 */
const SINGLE_VALUES: readonly (readonly [string, string])[] = [
  ['Vorsorgeversicherung', '9,00'],
  ['Feuerwehrkosten', '8,00'],
  ['Aufräumungs- und Rettungskosten', '1,00'],
];

/**
 * Finds a field of the mandate form by its label without the required marker.
 *
 * @param page the page
 * @param label the label
 * @returns the field
 */
function field(page: Page, label: string): ReturnType<Page['getByLabel']> {
  return page.getByLabel(new RegExp(`^(\\d[a-c]?[.)] )?${label}( \\(Einzelwert\\))?( \\*)?$`));
}

/**
 * Opens the creation form from the mandate list.
 *
 * @param page the logged in page
 */
async function openForm(page: Page): Promise<void> {
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
}

/**
 * Fills every required field validly; only the single values 5 to 7 are typed.
 *
 * @param page the page with the form
 */
async function fillRequired(page: Page): Promise<void> {
  await field(page, 'Nachname').fill('Erika Mustermann');
  await field(page, 'Straße').fill('Musterweg');
  await field(page, 'Hausnummer').fill('12a');
  await field(page, 'Postleitzahl').fill('80331');
  await field(page, 'Ort').fill('München');
  await field(page, 'Kontoinhaber').fill('Erika Mustermann');
  await field(page, 'IBAN').fill('DE89 3704 0044 0532 0130 00');
  await field(page, 'Gültig ab').fill('2026-01-01');
  for (const [label, amount] of SINGLE_VALUES) {
    await field(page, label).fill(amount);
  }
}

/**
 * Submits the form and waits for the answer of the server.
 *
 * @param page the page with the form
 * @returns the answer of `createMandate`
 */
async function submit(page: Page): Promise<Response> {
  const answer = page.waitForResponse(
    (response) =>
      response.url().endsWith('/api/mandates') && response.request().method() === 'POST',
  );
  await page.getByRole('button', { name: 'Mandat anlegen' }).click();
  return answer;
}

test('1 und 3: gültiges Mandat wird angelegt; Nummer und Summen setzt das System', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.21');
  await openForm(page);
  await fillRequired(page);

  const answer = await submit(page);

  expect(answer.status()).toBe(201);
  const mandate = (await answer.json()) as {
    id: string;
    mandateNumber: number;
    totalSumNew: string;
    totalSumPrevious: string;
  };
  expect(String(mandate.mandateNumber)).toMatch(/^\d{5}$/);
  // 9 + 8 + 1 from the single values; the sums 1 to 4 are 0.00 (017)
  expect(mandate.totalSumNew).toBe('18.00');
  expect(mandate.totalSumPrevious).toBe('0.00');
  await expect(page).toHaveURL(new RegExp(`/mandate/${mandate.id}$`));

  await test.step('028: Firma und Person einzeln erfasst, überall zusammen gezeigt', async () => {
    await page.goto('/mandate');
    await openForm(page);
    await fillRequired(page);
    await field(page, 'Firma').fill('Huber GbR');
    await field(page, 'Vorname').fill('Hans');
    await field(page, 'Nachname').fill('Huber');

    expect((await submit(page)).status()).toBe(201);

    await expect(page.getByText('Huber GbR, Hans Huber').first()).toBeVisible();
    await page.goto('/mandate');
    await expect(page.getByRole('row', { name: /Huber GbR, Hans Huber/ })).toBeVisible();
  });
});

test('2: unvollständiges Formular legt nichts an, benennt Felder und behält Eingaben', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.22');
  await openForm(page);
  await fillRequired(page);
  await field(page, 'Straße').fill('');
  await field(page, 'Postleitzahl').fill('8033');

  const answer = await submit(page);

  expect(answer.status()).toBe(422);
  await expect(field(page, 'Straße')).toHaveAttribute('aria-invalid', 'true');
  await expect(field(page, 'Postleitzahl')).toHaveAccessibleDescription(/fünf Ziffern/);
  await expect(field(page, 'Nachname')).toHaveValue('Erika Mustermann');
  await expect(page.getByRole('alert')).toContainText('Es wurde nichts gespeichert.');
  await expect(page).toHaveURL(/\/mandate\/neu$/);
});

test('4: vorgegebene Zuständigkeit, Nummer oder Summe wird abgewiesen', async ({ page }) => {
  await loggedInAs(page, 'e2e.23');
  await openForm(page);

  const statuses = await page.evaluate(async () => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const content = {
      policyholder: { lastName: 'Erika Mustermann' },
      address: { street: 'Musterweg', houseNumber: '1', postalCode: '80331', city: 'München' },
      directDebit: false,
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
    const results: number[] = [];
    for (const extra of [{ ownerId: 'x' }, { mandateNumber: 10000 }, { totalSumNew: '1.00' }]) {
      const response = await fetch('/api/mandates', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
        body: JSON.stringify({
          creationRequestId: crypto.randomUUID(),
          content: { ...content, ...extra },
        }),
      });
      results.push(response.status);
    }
    return results;
  });

  expect(statuses).toEqual([400, 400, 400]);
});

test('5a: ohne Einzugsermächtigung wird ohne Bankverbindung angelegt', async ({ page }) => {
  await loggedInAs(page, 'e2e.24');
  await openForm(page);
  await fillRequired(page);
  await page.getByRole('radio', { name: 'Nein' }).check();

  const answer = await submit(page);

  expect(answer.status()).toBe(201);
  expect(
    ((await answer.json()) as { content: { bankAccount: unknown } }).content.bankAccount,
  ).toBeNull();
});

test('5b: mit Einzugsermächtigung ohne Kontoinhaber und IBAN wird abgewiesen', async ({ page }) => {
  await loggedInAs(page, 'e2e.25');
  await openForm(page);
  await fillRequired(page);
  await field(page, 'Kontoinhaber').fill('');
  await field(page, 'IBAN').fill('');

  const answer = await submit(page);

  expect(answer.status()).toBe(422);
  await expect(field(page, 'Kontoinhaber')).toHaveAttribute('aria-invalid', 'true');
  await expect(field(page, 'IBAN')).toHaveAttribute('aria-invalid', 'true');
});
