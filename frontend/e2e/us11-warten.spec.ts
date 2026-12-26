/**
 * End-to-end tests of 002 US4 "Warten auf Freigabe", acceptance scenarios 1 to 3 (002 tasks.md
 * T059). That every refused request is recorded is checked by `AwaitingApprovalIT`.
 *
 * Uses the fixed code `waiting` and the seeded administrator `e2eadmin.04`.
 */
import { expect, test } from '@playwright/test';
import { INVITATION_CODES } from './support/codes.mjs';
import { addVirtualPasskey } from './support/passkey';
import { loggedInAs, renewOnPage } from './support/session';

test('US4: Hinweis, keine Mandate, Zugang verwalten, nach Freigabe ohne neue Anmeldung weiter', async ({
  browser,
  page,
}) => {
  await addVirtualPasskey(page);
  await page.goto('/konto-anlegen');
  await page.getByLabel('Einladungscode').fill(INVITATION_CODES.waiting);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  const username = (await page.locator('output.username-display').textContent()) ?? '';
  await page.getByLabel('Neues Passwort').fill('ein eigenes langes Passwort beim Warten');
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();

  await expect(page.getByRole('heading', { name: 'Freigabe ausstehend' })).toBeVisible();
  await page.goto('/mandate');
  await expect(page).toHaveURL(/\/freigabe-ausstehend$/);
  const status = await page.evaluate(
    async () => (await fetch('/api/mandates/AAAAAAAAAAAAAAAAAAAAAA')).status,
  );
  expect(status).toBe(403);
  await page.getByRole('link', { name: 'Zugang verwalten' }).first().click();
  await expect(page.getByRole('heading', { name: 'Zugang verwalten' })).toBeVisible();

  const admin = await (await browser.newContext()).newPage();
  await loggedInAs(admin, 'e2eadmin.04', 'Freigaben');
  await renewOnPage(admin);
  await admin
    .getByRole('row', { name: new RegExp(username) })
    .getByRole('button', { name: 'Freischalten' })
    .click();
  await admin.getByRole('alertdialog').getByRole('button', { name: 'Konto freischalten' }).click();
  await expect(admin.getByRole('status')).toContainText('ist freigeschaltet');

  await page.goto('/freigabe-ausstehend');
  await expect(page).toHaveURL(/\/mandate$/);
});
