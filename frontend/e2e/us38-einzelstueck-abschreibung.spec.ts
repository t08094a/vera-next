/**
 * End-to-end test of 019 „Einzelstücke über 50.000 € mit jährlicher Abschreibung“: a single item in
 * 2c with its details (US1), the depreciation plan and the values of today on the mandate page,
 * also in print (US2), the hint „gehört nach 2c“ for an item in 2a, and the page „Einzelstücke“ of
 * the administration with the default rules (US3).
 *
 * Uses the fresh test accounts `e2e.92` and `e2eadmin.19`. All data is invented.
 */
import { expect, test } from '@playwright/test';
import { createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

test('US1/US2: Einzelstück in 2c mit Plan, Hinweis in 2a', async ({ page }) => {
  await loggedInAs(page, 'e2e.92');
  const id = await createFarmMandate(page, 'Hof Einzelstück');
  await page.goto(`/mandate/${id}`);

  // US1: the single item details appear above the value limit of the settings.
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('deadStockSingleItems');
  await page.getByLabel(/^Titel/).fill('Mähdrescher');
  await page.getByLabel(/^Betrag je Stück/).fill('140.000');
  const item = page.getByRole('group', { name: /Einzelstück über 50\.000 €/ });
  await expect(item).toBeVisible();
  await item
    .getByRole('group', { name: /außerhalb des Versicherungsbetriebs/ })
    .getByRole('radio', { name: 'Ja' })
    .check();
  await item.getByLabel(/^Erste Abschreibung zum/).fill('2022-01-01');
  await item.getByLabel(/^Preis in Euro/).fill('119.000');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);

  // US2: the plan of example 1 of issue #92 and the values of today.
  const plans = page.getByRole('region', { name: 'Abschreibung der Einzelstücke' });
  await expect(plans).toBeVisible();
  await expect(plans.getByRole('row', { name: /01\.01\.2028/ })).toContainText(
    '6.000,00 € (gekappt)',
  );
  await expect(plans.getByRole('row', { name: /01\.01\.2028/ })).toContainText('90.000,00 €');
  await expect(page.locator('.depreciation-today').first()).toContainText('heute:');
  await page.emulateMedia({ media: 'print' });
  await expect(plans).toBeVisible();
  await page.emulateMedia({ media: 'screen' });

  // FR-018: an item above the value limit in 2a with a condition belongs to 2c.
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('deadStock');
  await page.getByLabel(/^Titel/).fill('Lader');
  await page.getByLabel(/^Betrag je Stück/).fill('70.000');
  await page
    .getByRole('group', { name: /fremdarbeitenden Bruchteilsgemeinschaft/ })
    .getByRole('radio', { name: 'Ja' })
    .check();
  await expect(page.getByRole('dialog').getByText(/gehört nach 2c/)).toBeVisible();
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(page.getByText(/gehört nach 2c/)).toBeVisible();
});

test('US3: Administration zeigt die Regeln für Einzelstücke', async ({ page }) => {
  await loggedInAs(page, 'e2eadmin.19', 'Freigaben');
  await page.goto('/verwaltung/einzelstuecke');

  await expect(page.getByRole('heading', { name: 'Einzelstücke' })).toBeVisible();
  const first = page.getByRole('group', { name: 'Zeitraum 1' });
  await expect(first.getByLabel(/^Gültig ab/)).toHaveValue('1900-01-01');
  await expect(first.getByLabel(/^Wertgrenze/)).toHaveValue('50.000,00');
  await expect(first.getByLabel(/^Abschreibung je Kalenderjahr/)).toHaveValue('10');
});
