/**
 * End-to-end test of 017 „Summen nur aus Positionen“: the form shows the sums 1 to 4 only, a new
 * mandate with 0,00 € (US2), and the sums follow their positions when a position is moved or
 * deleted, alone, with a room or with a building (US1, SC-004).
 *
 * Uses the fresh test account `e2e.90`. All data is invented.
 */
import { expect, type Locator, type Page, test } from '@playwright/test';
import { field } from './support/mandates';
import { loggedInAs } from './support/session';

/**
 * The shown value of an entry of the mandate page.
 *
 * @param page the mandate page
 * @param label the label of the entry
 * @returns the value
 */
function entry(page: Page, label: string): Locator {
  return page
    .locator('.entry')
    .filter({ has: page.locator('dt', { hasText: new RegExp(`^${label}$`) }) })
    .locator('dd');
}

/**
 * Adds a position under a sum through the position dialog.
 *
 * @param page the mandate page
 * @param sum the field name of the sum
 * @param title the title
 * @param amount the amount per piece
 * @param room the room under 4, if any
 */
async function addPosition(
  page: Page,
  sum: string,
  title: string,
  amount: string,
  room?: string,
): Promise<void> {
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page.getByRole('combobox', { name: /^Versicherungssumme/ }).selectOption(sum);
  if (room !== undefined) {
    await page.getByRole('combobox', { name: 'Raum', exact: true }).selectOption({ label: room });
  }
  await page.getByLabel(/^Titel/).fill(title);
  await page.getByLabel(/^Betrag je Stück/).fill(amount);
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
}

test('US1/US2: Summen 1 bis 4 nur aus Positionen, 0,00 € nach dem Löschen', async ({ page }) => {
  await loggedInAs(page, 'e2e.90');

  // 033: the creation has no sums; they follow in the draft.
  await page.getByRole('link', { name: 'Neues Mandat' }).click();
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
  await field(page, 'Nachname').fill('Hof Summen');
  await field(page, 'Straße').fill('Feldweg');
  await field(page, 'Hausnummer').fill('2');
  await field(page, 'Postleitzahl').fill('84028');
  await field(page, 'Ort').fill('Landshut');
  await page.getByLabel('Nein').first().check();
  await field(page, 'Gültig ab').fill('2026-01-01');
  await page.getByRole('button', { name: 'Mandat anlegen' }).click();
  await expect(page).toHaveURL(/\/mandate\/[A-Za-z0-9_-]{22}$/);

  // US2: the edit form shows the sums 1 to 4 with 0,00 € and no field to type into.
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  for (const label of [
    '1. Erntewerte',
    '2a) Totes Inventar',
    '2b) Totes Inventar Gewerbebetrieb',
    '2c) Totes Inventar Einzelstücke',
    '3. Lebendes Inventar',
    '4. Häusliches Inventar',
  ]) {
    await expect(page.getByRole('status', { name: label })).toHaveText('0,00 €');
  }
  await expect(page.getByRole('textbox', { name: /Totes Inventar/ })).toHaveCount(0);
  await field(page, 'Vorsorgeversicherung').fill('10.000');
  await field(page, 'Feuerwehrkosten').fill('5.000');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(entry(page, 'Gesamte Versicherungssumme neu')).toHaveText('15.000,00');

  // US1 scenario 3: a position moved to another sum takes its amount with it.
  await addPosition(page, 'deadStock', 'Mähwerk', '1.000');
  await expect(entry(page, '2a\\) Totes Inventar')).toHaveText(/^1\.000,00/);
  const deadStock = page.getByRole('region', { name: /2a\) Totes Inventar/ });
  await deadStock.getByRole('button', { name: 'Ändern' }).click();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('deadStockCommercial');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(entry(page, '2a\\) Totes Inventar')).toHaveText(/^0,00/);
  await expect(entry(page, '2b\\) Totes Inventar Gewerbebetrieb')).toHaveText(/^1\.000,00/);

  // US1 scenario 1: deleting the last position leaves 0,00 €; the total falls.
  const commercial = page.getByRole('region', { name: /2b\) Totes Inventar Gewerbebetrieb/ });
  await commercial.getByRole('button', { name: 'Löschen' }).click();
  await page.getByRole('button', { name: 'Position löschen' }).click();
  await expect(entry(page, '2b\\) Totes Inventar Gewerbebetrieb')).toHaveText(/^0,00/);
  await expect(entry(page, 'Gesamte Versicherungssumme neu')).toHaveText('15.000,00');
  await expect(entry(page, 'Gesamte Versicherungssumme alt')).toHaveText('16.000,00');

  // US1 scenario 2: deleting a room with the last positions under 4 leaves 0,00 €.
  await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
  const roomDialog = page.getByRole('dialog', { name: 'Raum hinzufügen' });
  await roomDialog.getByLabel(/^Art/).selectOption('KITCHEN');
  await roomDialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(roomDialog).toHaveCount(0);
  await addPosition(page, 'householdContents', 'Herd', '800', 'Küche');
  await expect(entry(page, '4\\. Häusliches Inventar')).toHaveText(/^800,00/);
  await page.getByRole('button', { name: 'Raum „Küche“ löschen' }).click();
  await page.getByRole('button', { name: 'Raum löschen' }).click();
  await expect(entry(page, '4\\. Häusliches Inventar')).toHaveText(/^0,00/);

  // US1 scenario 2: deleting a building with the last positions under 4 leaves 0,00 €.
  await page.getByRole('button', { name: 'Gebäude hinzufügen' }).click();
  const buildingDialog = page.getByRole('dialog', { name: 'Gebäude hinzufügen' });
  await buildingDialog.getByLabel(/^Bezeichnung/).fill('Altenteil');
  await buildingDialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('region', { name: 'Altenteil' })).toBeVisible();
  await addPosition(page, 'householdContents', 'Schrank', '600');
  await expect(entry(page, '4\\. Häusliches Inventar')).toHaveText(/^600,00/);
  await page.getByRole('button', { name: 'Gebäude „Wohnhaus“ löschen' }).click();
  await page.getByRole('button', { name: 'Gebäude löschen' }).click();
  await expect(page.getByRole('region', { name: 'Wohnhaus' })).toHaveCount(0);
  await expect(entry(page, '4\\. Häusliches Inventar')).toHaveText(/^0,00/);
  await expect(entry(page, 'Gesamte Versicherungssumme neu')).toHaveText('15.000,00');

  // US2 scenario 2: the edit form shows the computed sums and lets only 5 to 7 be changed.
  await addPosition(page, 'livestock', 'Kühe', '20.000');
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  await expect(page.getByRole('status', { name: '3. Lebendes Inventar' })).toHaveText(
    '20.000,00 €',
  );
  await expect(field(page, 'Feuerwehrkosten')).toHaveValue('5.000,00');
});
