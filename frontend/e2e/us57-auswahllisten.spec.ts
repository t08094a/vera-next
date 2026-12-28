/**
 * End-to-end tests of 037 „Auswahllisten für Versicherungspositionen“: administrators maintain the
 * catalog and adopt the list of the old system (US2, US3), trusted persons add a position from a
 * template with the keyboard (US1), changes take effect at once and leave positions as they are
 * (SC-003), a continued draft keeps its template, and free positions stay possible.
 *
 * Uses the fresh accounts `e2eadmin.27`, `e2e.129` and `e2e.130`. All data is invented. The catalog
 * belongs to the whole instance; the own template gets a new title in every run.
 */
import { expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { createFarmMandate } from './support/mandates';
import { loggedInAs, personPage } from './support/session';

/** Address of the administration of the catalog. */
const ADMINISTRATION = '/verwaltung/positionsvorlagen';

/**
 * Opens the form for a new position of the shown mandate.
 *
 * @param page the page of the mandate
 * @returns the form
 */
async function openForm(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const form = page.getByRole('dialog', { name: 'Position hinzufügen' });
  await expect(form.getByText('Auswahlliste wird geladen …')).toHaveCount(0);
  return form;
}

/**
 * Adopts the list of the old system unless an earlier run already did.
 *
 * @param page the page of the administration
 */
async function adoptLegacyList(page: Page): Promise<void> {
  const button = page.getByRole('button', { name: 'Liste des Altsystems übernehmen' });
  await expect(page.getByRole('heading', { name: 'Vorlagen', exact: true })).toBeVisible();
  if ((await button.count()) === 0) {
    return;
  }
  await button.click();
  await page.getByRole('button', { name: 'Liste übernehmen' }).click();
  await expect(page.getByText(/^\d+ Vorlagen wurden übernommen\.$/)).toBeVisible();
  await expect(button).toHaveCount(0);
}

test('US1–US3: Katalog pflegen und eine Position aus der Liste anlegen', async ({
  browser,
  page: admin,
}) => {
  test.setTimeout(180_000);
  const title = `Melkroboter ${String(Date.now())}`;
  const adminBreaches = await watchProtection(admin);
  await loggedInAs(admin, 'e2eadmin.27', 'Freigaben');
  await admin.goto(ADMINISTRATION);
  await adoptLegacyList(admin);

  await admin.getByRole('button', { name: 'Vorlage hinzufügen' }).click();
  const dialog = admin.getByRole('dialog', { name: 'Vorlage hinzufügen' });
  await dialog.getByLabel('Raum oder Stall').selectOption('CATTLE_STABLE');
  await dialog.getByLabel(/^Titel/).fill(title);
  await dialog.getByLabel(/^Art/).selectOption('MACHINE');
  expect(await appearanceProblems(admin, 'Vorlage hinzufügen')).toEqual([]);
  await dialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(admin.getByText(`Die Vorlage „${title}“ wurde gespeichert.`)).toBeVisible();
  await admin.getByLabel('Vorlage suchen').fill('Melkroboter');
  expect(await appearanceProblems(admin, 'Positionsvorlagen')).toEqual([]);

  const person = await personPage(browser, 'e2e.129');
  const personBreaches = await watchProtection(person);
  const mandate = await createFarmMandate(person, 'Hof Auswahlliste');
  await person.goto(`/mandate/${mandate}`);
  const form = await openForm(person);
  await form.getByLabel('Vorlage suchen').fill('grubb');
  const hit = form.getByRole('button', { name: /^Grubber/ }).first();
  await expect(hit).toBeVisible();
  expect(await appearanceProblems(person, 'Vorlage suchen')).toEqual([]);
  // Only with the keyboard (FR-008): from the search over the area to the first hit.
  await form.getByLabel('Vorlage suchen').press('Tab');
  await person.keyboard.press('Tab');
  await expect(hit).toBeFocused();
  await person.keyboard.press('Enter');
  await expect(form.getByLabel(/^Titel/)).toBeFocused();
  await expect(form.getByLabel(/^Titel/)).toHaveValue('Grubber');
  await expect(form.getByLabel(/^Art/)).toHaveValue('MACHINE');
  await form.getByLabel(/^Fabrikat/).fill('Musterbau');
  await form.getByLabel(/^Betrag je Stück/).fill('4.000');
  await form.getByRole('button', { name: 'Speichern' }).click();
  await expect(form).toHaveCount(0);

  const begun = await openForm(person);
  await begun.getByLabel('Vorlage suchen').fill(title);
  await begun.getByRole('button', { name: new RegExp(`^${title}`) }).click();
  await expect(begun.getByText(/noch keinen Stall „Rinderstall“/)).toBeVisible();
  await expect(begun.getByText(/Entwurf gesichert um/)).toBeVisible({ timeout: 10_000 });
  // A continued draft (025) still knows its template.
  await person.reload();
  const second = await openForm(person);
  await second.getByRole('button', { name: 'Entwurf fortsetzen' }).click();
  await expect(second.locator('strong', { hasText: title })).toBeVisible();
  await second.getByLabel(/^Fabrikat/).fill('Musterbau');
  await second.getByLabel(/^Betrag je Stück/).fill('40.000');
  await second.getByRole('button', { name: 'Speichern' }).click();
  await expect(second).toHaveCount(0);
  await expect(person.getByRole('heading', { name: title })).toBeVisible();

  await admin.getByRole('button', { name: `Vorlage „${title}“ zurückziehen` }).click();
  await expect(admin.getByText(`Die Vorlage „${title}“ wurde zurückgezogen.`)).toBeVisible();

  const third = await openForm(person);
  await third.getByLabel('Vorlage suchen').fill(title);
  await expect(third.getByText(/^Keine passende Vorlage/)).toBeVisible();
  await third.getByRole('button', { name: 'Abbrechen' }).click();
  await person.reload();
  await expect(person.getByRole('heading', { name: title })).toBeVisible();
  await person
    .getByRole('listitem')
    .filter({ hasText: title })
    .getByRole('button', { name: 'Ändern' })
    .click();
  // The saved draft now belongs to the position and is offered instead of the form (025 FR-007).
  await person.getByRole('button', { name: 'Entwurf fortsetzen' }).click();
  await expect(
    person.getByText(`Aus der Vorlage „${title}“ (nicht mehr in der Liste)`),
  ).toBeVisible();

  const refused = await person.request.get('/api/admin/position-templates');
  expect(refused.status()).toBe(403);
  expect([...adminBreaches, ...personBreaches]).toEqual([]);
});

test('US1: ohne ladbare Auswahlliste bleibt die freie Position möglich', async ({ page }) => {
  await loggedInAs(page, 'e2e.130');
  const mandate = await createFarmMandate(page, 'Hof Ohne Liste');
  await page.route('**/api/position-templates', (route) => route.abort());
  await page.goto(`/mandate/${mandate}`);

  const form = await openForm(page);
  await expect(form.getByText(/^Die Auswahlliste konnte nicht geladen werden\./)).toBeVisible();
  await form.getByLabel(/^Titel/).fill('Sonderanfertigung');
  await form.getByLabel(/^Betrag je Stück/).fill('700');
  await form.getByRole('button', { name: 'Speichern' }).click();

  await expect(form).toHaveCount(0);
  await expect(page.getByRole('heading', { name: 'Sonderanfertigung' })).toBeVisible();
});
