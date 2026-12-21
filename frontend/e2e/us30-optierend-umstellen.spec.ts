/**
 * End-to-end tests of 008 US2 "Nachträglich auf „optierend“ wechseln mit Vorschau" and US3
 * "Vorschau drucken oder als PDF sichern" (SC-003, SC-004).
 *
 * Uses the fresh test accounts `e2e.83` and `e2e.84`. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { addWholeSumPositions, createFarmMandate, field } from './support/mandates';
import { loggedInAs } from './support/session';

/**
 * Gross amounts of the farm positions; the sums 1 to 4 follow them (017 FR-001). Totes Inventar
 * as 4 × 29.750 € = 119.000 €, below the value limit of single items (019).
 */
const FARM_POSITIONS = {
  deadStock: { amount: '29750.00', quantity: '4' },
  deadStockSingleItems: '2380.00',
  livestock: '23800.00',
  householdContents: '50000.00',
};

/**
 * Opens the edit page of a mandate and sets "Optierend" to "Ja".
 *
 * @param page the page
 * @param id the mandate
 */
async function switchToOptierend(page: Page, id: string): Promise<void> {
  await page.goto(`/mandate/${id}/bearbeiten`);
  await expect(page.getByRole('heading', { name: /bearbeiten$/ })).toBeVisible();
  await field(page, 'Optierend').selectOption('Ja');
  await expect(
    page.getByRole('region', { name: 'Vorschau: Summen ohne Umsatzsteuer' }),
  ).toBeVisible();
}

test('US2: Vorschau mit 19 %, Übernahme, Speichern; keine Anfrage außer dem Speichern', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.83');
  const id = await createFarmMandate(page, 'Hof Umstellung');
  await addWholeSumPositions(page, id, FARM_POSITIONS);
  const origin = new URL(page.url()).origin;
  await switchToOptierend(page, id);
  const requests: string[] = [];
  page.on('request', (request) => {
    requests.push(`${request.method()} ${request.url()}`);
  });

  const preview = page.getByRole('region', { name: 'Vorschau: Summen ohne Umsatzsteuer' });
  await expect(
    preview.getByRole('row', { name: /^2a\) Totes Inventar 119\.000,00 € 19 % 100\.000,00 €$/ }),
  ).toBeVisible();
  await expect(
    preview.getByRole('row', { name: /^4\. Häusliches Inventar 50\.000,00 € unverändert/ }),
  ).toBeVisible();
  await expect(preview.getByRole('radio', { name: /^19 %/ })).toBeChecked();
  const deadStock = page.getByRole('status', { name: '2a) Totes Inventar' });
  await expect(deadStock).toHaveText('119.000,00 €');

  await page.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }).click();
  await expect(deadStock).toHaveText('100.000,00 €');
  await expect(page.getByRole('status', { name: '4. Häusliches Inventar' })).toHaveText(
    '50.000,00 €',
  );
  expect(requests.filter((r) => !r.includes('/api/auth/session'))).toEqual([]);

  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
  // 50.000 + positions per piece rounded up to 50 € (100.000 + 2.000 + 20.000) + single values
  // 19.040 / 1,19 = 16.000; before 214.220
  await expect(page.getByText('188.000,00').first()).toBeVisible();
  await expect(page.getByText('214.220,00').first()).toBeVisible();
  expect(requests.every((r) => r.split(' ')[1]?.startsWith(origin) === true)).toBe(true);
});

test('US3: Druckbild zeigt nur das Blatt, ohne Bankverbindung und Bemerkungen, eine Seite A4', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.84');
  const id = await createFarmMandate(page, 'Hof Druck');
  await addWholeSumPositions(page, id, FARM_POSITIONS);
  await switchToOptierend(page, id);
  await page.getByRole('radio', { name: /^7 %/ }).check();

  await page.emulateMedia({ media: 'print' });
  const sheet = page.locator('body > .print-sheet');
  await expect(sheet).toBeVisible();
  await expect(page.locator('#root')).toBeHidden();
  await expect(sheet).toContainText('Vorschau – noch nicht gespeichert');
  await expect(sheet).toContainText('Hof Druck');
  // 29.750 / 1,07 = 27.803,74 per piece, rounded up to full 50 € = 27.850; × 4 = 111.400
  await expect(sheet).toContainText('111.400,00 €');
  await expect(sheet).toContainText('§ 24 Abs. 4 UStG');
  await expect(sheet).not.toContainText('DE89');
  await expect(sheet).not.toContainText('Hofweg');
  await expect(sheet).not.toContainText('öffentliche Bemerkung');

  const pdf = await page.pdf({ format: 'A4', preferCSSPageSize: true });
  const pages = pdf.toString('latin1').match(/\/Type\s*\/Page[^s]/g) ?? [];
  expect(pages).toHaveLength(1);

  await page.emulateMedia({ media: 'screen' });
  await expect(sheet).toBeHidden();
  await expect(page.locator('#root')).toBeVisible();
});
