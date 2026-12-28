/**
 * End-to-end test of 013 "Prüfgrenzen der Einzelwerte": hints, cap of the clearance costs,
 * suggestion of the precaution (US1, US2) and the highest share set by an administrator (US3).
 *
 * Uses the fresh test accounts `e2e.86` and `e2eadmin.18`. All data is invented. The share is
 * changed only at the end of the administrator test and back to 15 % before it ends.
 */
import { expect, test } from '@playwright/test';
import { field } from './support/mandates';
import { loggedInAs, renewOnPage } from './support/session';

test('US1/US2: Hinweise, Deckel der Aufräumungskosten und Vorsorge-Vorschlag', async ({ page }) => {
  await loggedInAs(page, 'e2e.86');
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await field(page, 'Nachname').fill('Hof Prüfgrenze');
  await field(page, 'Straße').fill('Feldweg');
  await field(page, 'Hausnummer').fill('7');
  await field(page, 'Postleitzahl').fill('84028');
  await field(page, 'Ort').fill('Landshut');
  await page.getByLabel('Nein').first().check();
  await field(page, 'Gültig ab').fill('2026-01-01');
  await page.getByRole('button', { name: 'Mandat anlegen' }).click();
  await expect(page).toHaveURL(/\/mandate\/[A-Za-z0-9_-]{22}$/);
  // The sums 5 to 7 follow in the draft (033); without positions only they count.
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await field(page, 'Vorsorgeversicherung').fill('0');
  await field(page, 'Feuerwehrkosten').fill('0');
  await expect(page.getByText('In der Regel mindestens 5.000 €.')).toBeVisible();
  await field(page, 'Feuerwehrkosten').fill('850.000');

  // Others 850,000 €: at 15 % the highest amount is 150,000 €.
  await field(page, 'Aufräumungs- und Rettungskosten').fill('200.000');
  await field(page, 'Aufräumungs- und Rettungskosten').blur();
  await expect(field(page, 'Aufräumungs- und Rettungskosten')).toHaveValue('150.000,00');
  await expect(
    page.getByText('Gedeckelt auf 15,0 % der Gesamtsumme: Höchstbetrag 150.000,00 € eingesetzt.'),
  ).toBeVisible();

  // Others 1,000,000 €: total 1,177,000 €, precaution 177,000 €.
  await page.getByRole('button', { name: 'Vorsorge vorschlagen' }).click();
  await expect(
    page.getByText(/Vorschlag: 177\.000,00 € \(Gesamtsumme 1\.177\.000,00 €\)/),
  ).toBeVisible();
  await page.getByRole('button', { name: 'Übernehmen' }).click();
  await expect(field(page, 'Vorsorgeversicherung')).toHaveValue('177.000,00');

  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page).toHaveURL(/\/mandate\/[A-Za-z0-9_-]{22}$/);
  await expect(page.getByText(/1\.177\.000,00/).first()).toBeVisible();
  await expect(page.locator('.limit-hint')).toHaveCount(0);
});

test('US3: Administrator setzt den Höchstanteil, Verlauf zeigt die Änderung', async ({ page }) => {
  await loggedInAs(page, 'e2eadmin.18', 'Freigaben');
  await page.goto('/verwaltung/pruefgrenzen');
  await renewOnPage(page);
  const share = page.getByLabel(/^Höchstanteil Aufräumungs- und Rettungskosten/);
  await expect(share).toHaveValue('15');

  await share.fill('51');
  await page.getByRole('button', { name: 'Prüfgrenzen speichern' }).click();
  await expect(page.getByText('Der Höchstanteil muss zwischen 1 und 50 % liegen.')).toBeVisible();

  await share.fill('12,5');
  await page.getByRole('button', { name: 'Prüfgrenzen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Prüfgrenzen wurden gespeichert.');
  await expect(page.getByText(/Zuletzt geändert am .* von e2eadmin\.18\./)).toBeVisible();

  await page.goto('/verwaltung/organisation');
  await expect(page.getByText(/Höchstanteil Aufräumungskosten \(%\): vorher „15“/)).toBeVisible();

  // Back to the default, so other tests see 15 %.
  await page.goto('/verwaltung/pruefgrenzen');
  await share.fill('15');
  await page.getByRole('button', { name: 'Prüfgrenzen speichern' }).click();
  await expect(page.getByRole('status')).toContainText('Die Prüfgrenzen wurden gespeichert.');
});
