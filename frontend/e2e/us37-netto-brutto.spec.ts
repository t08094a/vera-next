/**
 * End-to-end test of 018 „Netto oder brutto bei optierenden Mandaten“: the notice before the
 * amount in the position form and in the mandate form (US1), and the marking „netto“/„brutto“ on
 * the mandate page, also in print (US2). Nothing of it for a mandate that is not optierend.
 *
 * Uses the fresh test account `e2e.91`. All data is invented.
 */
import { expect, type Locator, type Page, test } from '@playwright/test';
import { createFarmMandate, field } from './support/mandates';
import { createMandate, loggedInAs } from './support/session';

/** Notice for amounts without VAT. */
const NET = 'Optierendes Mandat: Betrag netto (ohne Umsatzsteuer) eingeben.';

/** Notice for the household contents. */
const GROSS =
  'Häusliches Inventar: Betrag immer brutto (mit Umsatzsteuer) eingeben, auch bei optierenden Mandaten.';

/**
 * The shown value of a sum on the mandate page.
 *
 * @param page the mandate page
 * @param label the label of the sum
 * @returns the value
 */
function sum(page: Page, label: string): Locator {
  return page
    .locator('.entry')
    .filter({ has: page.locator('dt', { hasText: new RegExp(`^${label}$`) }) })
    .locator('dd');
}

test('US1/US2: Hinweise und Kennzeichnung nur bei optierenden Mandaten', async ({ page }) => {
  await loggedInAs(page, 'e2e.91');

  // createMandate stores „optierend: Ja“.
  const optierend = await createMandate(page, 'Hof Netto');
  await page.goto(`/mandate/${optierend}`);

  // US1: the position form shows the notice before the amount, switching with the sum.
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('deadStock');
  await expect(page.getByText(NET)).toBeVisible();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('householdContents');
  await expect(page.getByText(GROSS)).toBeVisible();
  await expect(page.getByText(NET)).toHaveCount(0);
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('deadStock');
  await page.getByLabel(/^Titel/).fill('Mähwerk');
  await page.getByLabel(/^Betrag je Stück/).fill('10.000');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);

  // US2: the mandate page marks the sums, also in print.
  await expect(sum(page, '2a\\) Totes Inventar')).toContainText('netto');
  await expect(sum(page, '4\\. Häusliches Inventar')).toContainText('brutto');
  await expect(sum(page, '5\\. Vorsorgeversicherung \\(Einzelwert\\)')).toContainText('netto');
  await page.emulateMedia({ media: 'print' });
  await expect(sum(page, '2a\\) Totes Inventar')).toContainText('netto');
  await page.emulateMedia({ media: 'screen' });

  // US1: the mandate form names all areas.
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await expect(
    page.getByText(
      'Optierend: Alle Beträge außer Häuslichem Inventar netto (ohne Umsatzsteuer) eingeben, auch die Positionen auf der Mandatsseite. Häusliches Inventar immer brutto.',
    ),
  ).toBeVisible();
  await field(page, 'Optierend').selectOption('Nein');
  await expect(page.getByText(/^Optierend: Alle Beträge/)).toHaveCount(0);

  // A mandate without statement on „optierend“ shows neither notice nor marking.
  const other = await createFarmMandate(page, 'Hof Brutto');
  await page.goto(`/mandate/${other}`);
  await expect(sum(page, '2a\\) Totes Inventar')).not.toContainText('netto');
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await expect(page.getByText(NET)).toHaveCount(0);
  await expect(page.getByText(GROSS)).toHaveCount(0);
});
