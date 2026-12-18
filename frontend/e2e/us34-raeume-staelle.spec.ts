/**
 * End-to-end test of 015 "Räume und Ställe": a room under „4. Häusliches Inventar“ with a
 * position and its subtotal (US1), positions without room (US1), a stable under „2a) Totes
 * Inventar“ (US2), and deleting a room together with its positions (US3).
 *
 * Uses the fresh test account `e2e.88`. All data is invented.
 */
import { expect, test } from '@playwright/test';
import { createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

test('US1–US3: Räume und Ställe anlegen, Positionen zuordnen, Raum löschen', async ({ page }) => {
  await loggedInAs(page, 'e2e.88');
  const id = await createFarmMandate(page, 'Hof Räume');
  await page.goto(`/mandate/${id}`);

  await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
  const roomDialog = page.getByRole('dialog', { name: 'Raum hinzufügen' });
  await roomDialog.getByLabel(/^Art/).selectOption('KITCHEN');
  await expect(roomDialog.getByLabel(/^Bezeichnung/)).toHaveValue('Küche');
  await roomDialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('region', { name: 'Küche', exact: true })).toBeVisible();

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('householdContents');
  await page.getByRole('combobox', { name: 'Raum', exact: true }).selectOption({ label: 'Küche' });
  await page.getByLabel(/^Titel/).fill('Einbauküche');
  await page.getByLabel(/^Betrag je Stück/).fill('8.000');
  await page.getByRole('button', { name: 'Speichern' }).click();
  // The answer of the save closes the dialog; wait for it before opening the next one.
  await expect(page.getByRole('dialog')).toHaveCount(0);

  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('householdContents');
  await page.getByLabel(/^Titel/).fill('Teppich');
  await page.getByLabel(/^Betrag je Stück/).fill('500');
  await page.getByRole('button', { name: 'Speichern' }).click();

  const kitchen = page.getByRole('region', { name: 'Küche', exact: true });
  await expect(kitchen.getByText('Küche: Zwischensumme 8.000,00 €')).toBeVisible();
  await expect(kitchen.getByText('Einbauküche')).toBeVisible();
  await expect(
    page.getByRole('region', { name: 'Sonstiges häusliches Inventar' }).getByText('Teppich'),
  ).toBeVisible();

  await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
  const stableDialog = page.getByRole('dialog', { name: /hinzufügen/ });
  await stableDialog.getByLabel(/^Versicherungssumme/).selectOption('deadStock');
  await stableDialog.getByLabel(/^Art/).selectOption('CATTLE_STABLE');
  await stableDialog.getByLabel(/^Bezeichnung/).fill('Rinderstall Nord');
  await stableDialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('region', { name: 'Rinderstall Nord (Rinderstall)' })).toBeVisible();

  await page.getByRole('button', { name: 'Raum „Küche“ löschen' }).click();
  await expect(
    page.getByText('Der Raum und seine Position werden gelöscht, auch die Fotos.'),
  ).toBeVisible();
  await page.getByRole('button', { name: 'Raum löschen' }).click();

  await expect(page.getByRole('region', { name: 'Küche', exact: true })).toHaveCount(0);
  const householdContents = page.getByRole('region', { name: /Häusliches Inventar/ });
  await expect(householdContents.getByText('Einbauküche')).toHaveCount(0);
  await expect(householdContents.getByText('Teppich')).toBeVisible();
});
