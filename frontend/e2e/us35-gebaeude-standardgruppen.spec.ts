/**
 * End-to-end test of 016 „Standardgruppen, Räume und Gebäude“: the two standard groups of every
 * mandate (US1), rooms beside them ordered by drag and drop and „Nach unten“ (US2), a second
 * building, its order, a room dragged into it and deleting a building (US3), and the print of
 * „4. Häusliches Inventar“ without empty parts.
 *
 * Uses the fresh test account `e2e.89`. All data is invented.
 */
import { expect, type Locator, type Page, test } from '@playwright/test';
import { createFarmMandate } from './support/mandates';
import { loggedInAs } from './support/session';

/**
 * The buildings and groups under „4. Häusliches Inventar“ in their order.
 *
 * @param page the page
 * @returns the accessible names of the building and group sections
 */
async function householdHeadings(page: Page): Promise<string[]> {
  return page
    .getByRole('region', { name: /Häusliches Inventar/ })
    .locator('section.position-building, section.position-subgroup')
    .evaluateAll((sections) => sections.map((section) => section.getAttribute('aria-label') ?? ''));
}

/**
 * Adds a room of a kind.
 *
 * @param page the page
 * @param kind the kind
 */
async function addRoom(page: Page, kind: string): Promise<void> {
  await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
  const dialog = page.getByRole('dialog', { name: 'Raum hinzufügen' });
  await dialog.getByLabel(/^Art/).selectOption(kind);
  await dialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(dialog).toHaveCount(0);
}

/**
 * Drags a room onto another one. The target is brought into view first, because the browser does not
 * scroll on its own during this drag.
 *
 * @param room the section of the dragged room
 * @param target the section where it is dropped
 * @param position the point inside the target, default its centre
 * @param position.x distance from its left edge
 * @param position.y distance from its upper edge
 */
async function dragRoom(
  room: Locator,
  target: Locator,
  position?: { x: number; y: number },
): Promise<void> {
  await target.evaluate((element) => {
    element.scrollIntoView({ block: 'center' });
  });
  await room
    .getByTitle('Zum Verschieben ziehen')
    .dragTo(target, position === undefined ? {} : { targetPosition: position });
}

test('US1–US3: Standardgruppen, Räume ziehen, Gebäude anlegen, ordnen und löschen', async ({
  page,
}) => {
  // High enough for both ends of every drag.
  await page.setViewportSize({ width: 1280, height: 1600 });
  await loggedInAs(page, 'e2e.89');
  const id = await createFarmMandate(page, 'Hof Gebäude');
  await page.goto(`/mandate/${id}`);

  // US1: the standard groups are there without any action, a position without room goes there.
  await expect(page.getByRole('region', { name: 'Sonstiges häusliches Inventar' })).toBeVisible();
  await expect(
    page.getByRole('region', { name: 'Nicht Hauseigent. o. häusliches Inventar' }),
  ).toBeVisible();
  await expect(page.getByRole('button', { name: /„Sonstiges häusliches Inventar“/ })).toHaveCount(
    0,
  );
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  await page
    .getByRole('combobox', { name: /^Versicherungssumme/ })
    .selectOption('householdContents');
  await expect(page.getByRole('combobox', { name: 'Raum', exact: true })).toHaveValue(/.+/);
  await page.getByLabel(/^Titel/).fill('Kleider');
  await page.getByLabel(/^Betrag je Stück/).fill('400');
  await page.getByRole('button', { name: 'Speichern' }).click();
  await expect(
    page.getByRole('region', { name: 'Sonstiges häusliches Inventar' }).getByText('Kleider'),
  ).toBeVisible();

  // US2: rooms come last before the standard groups; drag and drop and „Nach unten“.
  await addRoom(page, 'KITCHEN');
  await addRoom(page, 'LIVING_ROOM');
  expect(await householdHeadings(page)).toEqual([
    'Küche',
    'Wohnzimmer',
    'Sonstiges häusliches Inventar',
    'Nicht Hauseigent. o. häusliches Inventar',
  ]);
  await dragRoom(
    page.getByRole('region', { name: 'Wohnzimmer', exact: true }),
    page.getByRole('region', { name: 'Küche', exact: true }),
    { x: 40, y: 4 },
  );
  await expect.poll(async () => (await householdHeadings(page))[0]).toContain('Wohnzimmer');
  await page.getByRole('button', { name: 'Raum „Wohnzimmer“ nach unten' }).click();
  await expect.poll(async () => (await householdHeadings(page))[0]).toContain('Küche');

  // US3: a second building comes last; order by „Nach oben“; drag a room into it.
  await page.getByRole('button', { name: 'Gebäude hinzufügen' }).click();
  const buildingDialog = page.getByRole('dialog', { name: 'Gebäude hinzufügen' });
  await expect(buildingDialog.getByText(/Das bisherige Gebäude heißt „Wohnhaus“/)).toBeVisible();
  await buildingDialog.getByLabel(/^Bezeichnung/).fill('Altenteil');
  await buildingDialog.getByRole('button', { name: 'Speichern' }).click();
  await expect(page.getByRole('region', { name: 'Altenteil' })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Wohnhaus' })).toBeVisible();

  await page.getByRole('button', { name: 'Gebäude „Altenteil“ nach oben' }).click();
  await expect.poll(async () => (await householdHeadings(page))[0]).toContain('Altenteil');

  const altenteil = page.getByRole('region', { name: 'Altenteil' });
  await dragRoom(
    page.getByRole('region', { name: 'Küche', exact: true }),
    altenteil.getByRole('region', { name: 'Sonstiges häusliches Inventar' }),
  );
  await expect(altenteil.getByRole('region', { name: 'Küche', exact: true })).toBeVisible();

  // Print: empty rooms, standard groups and buildings are not printed (FR-010).
  await page.emulateMedia({ media: 'print' });
  await expect(altenteil).toBeHidden();
  await expect(
    page.getByRole('region', { name: 'Wohnhaus' }).getByRole('region', {
      name: 'Sonstiges häusliches Inventar',
    }),
  ).toBeVisible();
  await page.emulateMedia({ media: 'screen' });

  // Deleting the building without positions; the building level goes away.
  await page.getByRole('button', { name: 'Gebäude „Altenteil“ löschen' }).click();
  await expect(page.getByText('Das Gebäude „Altenteil“ wird gelöscht.')).toBeVisible();
  await page.getByRole('button', { name: 'Gebäude löschen' }).click();
  await expect(page.getByRole('region', { name: 'Altenteil' })).toHaveCount(0);
  await expect(page.getByRole('region', { name: 'Wohnhaus' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: /Gebäude „Wohnhaus“/ })).toHaveCount(0);
});
