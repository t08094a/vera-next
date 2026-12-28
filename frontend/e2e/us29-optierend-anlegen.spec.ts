/**
 * End-to-end test of 008 US1 "„Optierend“ bei der Anlage verstehen und richtig wählen".
 *
 * Uses the fresh test account `e2e.82`. All data is invented.
 */
import { expect, test } from '@playwright/test';
import { field } from './support/mandates';
import { loggedInAs } from './support/session';

test('1–3: Erklärung, Hinweis auf Netto-Summen, Anlage ohne Umrechnung', async ({ page }) => {
  await loggedInAs(page, 'e2e.82');
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();

  await page.getByText('Was bedeutet „optierend“?').click();
  await expect(page.getByText(/§ 24 Abs\. 4 UStG\)\. Die Erklärung muss bis zum/)).toBeVisible();
  await expect(
    page.getByText('Häusliches Inventar bleibt immer mit Umsatzsteuer', { exact: false }),
  ).toBeVisible();

  await field(page, 'Nachname').fill('Hof Neuanlage');
  await field(page, 'Straße').fill('Hofweg');
  await field(page, 'Hausnummer').fill('3');
  await field(page, 'Postleitzahl').fill('84028');
  await field(page, 'Ort').fill('Landshut');
  await page.getByLabel('Nein').first().check();
  await field(page, 'Gültig ab').fill('2026-01-01');
  await field(page, 'Optierend').selectOption('Ja');
  await expect(page.getByRole('region', { name: /Vorschau/ })).toHaveCount(0);
  await page.getByRole('button', { name: 'Mandat anlegen' }).click();

  await expect(page).toHaveURL(/\/mandate\/[A-Za-z0-9_-]{22}$/);

  // The amounts follow in the draft, with the notice on net amounts (033 FR-001).
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await expect(
    page.getByText(
      /^Optierend: Alle Beträge außer Häuslichem Inventar netto \(ohne Umsatzsteuer\)/,
    ),
  ).toBeVisible();
  await field(page, 'Vorsorgeversicherung').fill('1.000,00');
  await field(page, 'Feuerwehrkosten').fill('1.000,00');
  await field(page, 'Aufräumungs- und Rettungskosten').fill('100,00');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page.getByText(/2\.100,00/).first()).toBeVisible();
});
