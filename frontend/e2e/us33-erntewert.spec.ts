/**
 * End-to-end test of 014 "Erntewert-Berechnung": a harvest value calculated from area, yield and
 * price (US1-1), only the kind „Erntewert“ under sum 1 (US1-7) and the hint on the share of the
 * clearance work (US2-1).
 *
 * Uses the fresh test account `e2e.87`. All data is invented. The reference values are not fetched
 * in CI (switched off), so the form shows no reference hints.
 */
import { expect, test } from '@playwright/test';
import { createFarmMandate, field } from './support/mandates';
import { loggedInAs } from './support/session';

test('US1/US2: Erntewert berechnen, nur Erntewert unter Summe 1, Hinweis Aufräumarbeiten', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.87');
  const id = await createFarmMandate(page, 'Hof Erntewert');
  await page.goto(`/mandate/${id}`);

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('harvestValue');
  await expect(page.getByLabel(/^Art/)).toHaveCount(0);
  await expect(page.getByText('Erntewert', { exact: true })).toBeVisible();
  await page.getByLabel(/^Fruchtart/).selectOption('GRAIN');
  await expect(field(page, 'Titel')).toHaveValue('Getreide');
  await page.getByLabel(/^Fläche \(ha\)/).fill('70');
  await page.getByLabel(/^Ertrag \(dt je ha\)/).fill('80');
  await page.getByLabel(/^Preis \(€ je dt\)/).fill('20');
  await expect(page.getByRole('status').filter({ hasText: 'Betrag:' })).toHaveText(
    'Betrag: 112.000,00 €',
  );
  await expect(page.locator('.reference-hint')).toHaveCount(0);
  await page.getByRole('button', { name: 'Speichern' }).click();

  const group = page.getByRole('region', { name: /Erntewerte/ });
  await expect(group.getByText('70 ha × 80 dt/ha × 20,00 €/dt')).toBeVisible();
  const clearanceHint = page
    .locator('.limit-hint')
    .filter({ hasText: 'Aufräumarbeiten in der Regel zwischen' });
  // no clearance work yet counts as 0 %, so the hint already shows (spec, edge cases)
  await expect(clearanceHint).toContainText('aktuell 0,0 %');

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption('harvestValue');
  await page.getByLabel(/^Fruchtart/).selectOption('CLEARANCE_WORK');
  await page.getByLabel(/^Betrag \(€\)/).fill('5.000');
  await page.getByRole('button', { name: 'Speichern' }).click();

  await expect(group.getByText(/darunter Aufräumarbeiten: 5\.000,00 €/)).toBeVisible();
  await expect(clearanceHint).toContainText('Aufräumarbeiten in der Regel zwischen 7,5 % und 30 %');
});
