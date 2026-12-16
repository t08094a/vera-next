/**
 * End-to-end tests of 008 US2 "Nachträglich auf „optierend“ wechseln mit Vorschau" and US3
 * "Vorschau drucken oder als PDF sichern" (SC-003, SC-004).
 *
 * Uses the fresh test accounts `e2e.83` and `e2e.84`. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { createFarmMandate, field } from './support/mandates';
import { loggedInAs } from './support/session';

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
  await expect(field(page, 'Totes Inventar')).toHaveValue('119.000,00');

  await page.getByRole('button', { name: 'Umgerechnete Beträge übernehmen' }).click();
  await expect(field(page, 'Totes Inventar')).toHaveValue('100.000,00');
  await expect(field(page, 'Häusliches Inventar')).toHaveValue('50.000,00');
  expect(requests.filter((r) => !r.includes('/api/auth/session'))).toEqual([]);

  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));
  // 50.000 + (174.920 / 1,19 = 146.991,60)
  await expect(page.getByText('196.991,60').first()).toBeVisible();
  await expect(page.getByText('224.920,00').first()).toBeVisible();
  expect(requests.every((r) => r.split(' ')[1]?.startsWith(origin) === true)).toBe(true);
});

test('US3: Druckbild zeigt nur das Blatt, ohne Bankverbindung und Bemerkungen, eine Seite A4', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.84');
  const id = await createFarmMandate(page, 'Hof Druck');
  await switchToOptierend(page, id);
  await page.getByRole('radio', { name: /^7 %/ }).check();

  await page.emulateMedia({ media: 'print' });
  const sheet = page.locator('body > .print-sheet');
  await expect(sheet).toBeVisible();
  await expect(page.locator('#root')).toBeHidden();
  await expect(sheet).toContainText('Vorschau – noch nicht gespeichert');
  await expect(sheet).toContainText('Hof Druck');
  await expect(sheet).toContainText('10.000,00 €');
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
