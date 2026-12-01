/**
 * End-to-end tests of 002 US1 "Einladungscode erzeugen", acceptance scenarios 1 to 3 (002
 * tasks.md T025). Scenario 4 (daily limit) is checked by `InvitationIT`.
 *
 * Uses the seeded administrators `e2eadmin.01` and `e2eadmin.02` and the trusted person
 * `e2e.61` (VERA_SEED_EXTRA_ADMINS, VERA_SEED_EXTRA_ACCOUNTS). That creation and revocation are
 * recorded without the value of the code is checked by `InvitationIT`.
 */
import { expect, test } from '@playwright/test';
import { loggedInAs, renewOnPage } from './support/session';

/** Pattern of a displayed code. */
const CODE = /^[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}-[A-HJKMNP-Z2-9]{4}$/;

test('US1-1: Code wird einmal angezeigt und erscheint danach ohne Wert in der Liste', async ({
  page,
}) => {
  await loggedInAs(page, 'e2eadmin.01', 'Freigaben');
  await page.getByRole('link', { name: 'Verwaltung' }).click();
  await page.goto('/verwaltung/einladungen');
  await renewOnPage(page);

  await page.getByLabel('Vermerk zur vorgesehenen Person').fill('E2E Bezirk Nord');
  await page.getByRole('button', { name: 'Neuen Code erzeugen' }).click();

  const shown = page.locator('output.code-display');
  await expect(shown).toHaveText(CODE);
  const code = (await shown.textContent()) ?? '';
  expect(page.url()).not.toContain(code);
  expect(
    await page.evaluate(() =>
      JSON.stringify([Object.entries(localStorage), Object.entries(sessionStorage)]),
    ),
  ).not.toContain(code);
  await page.getByRole('button', { name: 'Code übergeben, schließen' }).click();
  await expect(page.getByText(code)).toHaveCount(0);
  await expect(page.getByRole('cell', { name: 'E2E Bezirk Nord' })).toBeVisible();

  await page.reload();
  await expect(page.getByRole('cell', { name: 'E2E Bezirk Nord' })).toBeVisible();
  await expect(page.getByText(code)).toHaveCount(0);
});

test('US1-2: offener Code wird nach Nachfrage widerrufen', async ({ page }) => {
  await loggedInAs(page, 'e2eadmin.02', 'Freigaben');
  await page.goto('/verwaltung/einladungen');
  await renewOnPage(page);
  await page.getByLabel('Vermerk zur vorgesehenen Person').fill('E2E Widerruf');
  await page.getByRole('button', { name: 'Neuen Code erzeugen' }).click();
  await page.getByRole('button', { name: 'Code übergeben, schließen' }).click();

  const row = page.getByRole('row', { name: /E2E Widerruf/ });
  await row.getByRole('button', { name: 'Widerrufen' }).click();
  await page.getByRole('alertdialog').getByRole('button', { name: 'Code widerrufen' }).click();

  await expect(page.getByRole('status')).toContainText('wurde widerrufen');
  await expect(page.getByRole('cell', { name: 'E2E Widerruf' })).toHaveCount(0);
});

test('US1-3: Vertrauensperson erreicht die Verwaltung nicht', async ({ page }) => {
  await loggedInAs(page, 'e2e.61');

  await page.goto('/verwaltung/einladungen');

  await expect(page).toHaveURL(/\/mandate$/);
  await expect(page.getByRole('link', { name: 'Verwaltung' })).toHaveCount(0);
  const status = await page.evaluate(async () => (await fetch('/api/admin/invitations')).status);
  expect(status).toBe(403);
});
