/**
 * End-to-end tests of 002 US2 "Konto mit Einladungscode anlegen", acceptance scenarios 1, 2, 3
 * and 5 (002 tasks.md T034). Scenario 4 (parallel use of one code) is checked by
 * `RegistrationConcurrencyIT`.
 *
 * Uses the fixed seeded codes of `support/codes.mjs`; each code is redeemed by one test only.
 */
import { expect, test, type Page } from '@playwright/test';
import { INVITATION_CODES } from './support/codes.mjs';
import { addVirtualPasskey } from './support/passkey';

/** Own password chosen in the account creation. */
const PASSWORD = 'ein eigenes langes Passwort der Kontoanlage';

/**
 * Enters a code on the page of the account creation.
 *
 * @param page the page
 * @param code the code as typed
 */
async function enterCode(page: Page, code: string): Promise<void> {
  await page.getByLabel('Einladungscode').fill(code);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
}

test('US2-1: Kontoanlage mit gültigem Code endet in „Freigabe ausstehend“', async ({ page }) => {
  await addVirtualPasskey(page);
  await page.goto('/anmelden');
  await page.getByRole('link', { name: 'Konto mit Einladungscode anlegen' }).click();
  await expect(page.getByRole('heading', { name: 'Datenschutzhinweise' })).toBeVisible();

  await enterCode(page, INVITATION_CODES.create.toLowerCase().replaceAll('-', ' '));
  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();
  await expect(page.locator('output.username-display')).toHaveText(/^vp-[a-km-np-z2-9]{8}$/);
  await page.getByLabel('Neues Passwort').fill(PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await expect(page.getByRole('heading', { name: 'Ersatzcodes sichern' })).toBeVisible();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();

  await expect(page).toHaveURL(/\/freigabe-ausstehend$/);
});

test('US2-2: benutzter Code wird neutral abgewiesen', async ({ page }) => {
  await page.goto('/konto-anlegen');

  await enterCode(page, INVITATION_CODES.create);

  await expect(page.getByRole('alert')).toHaveText(
    'Der Code ist nicht gültig. Bitte prüfen Sie die Eingabe oder wenden Sie sich an Ihren Administrator.',
  );
  await expect(page).toHaveURL(/\/konto-anlegen$/);
});

test('US2-3: nach drei falschen Codes wird auch ein gültiger abgewiesen', async ({ page }) => {
  await page.goto('/konto-anlegen');
  for (let i = 0; i < 3; i++) {
    await enterCode(page, 'AAAA-AAAA-AAA9');
    await expect(page.getByRole('alert')).toBeVisible();
  }

  await enterCode(page, INVITATION_CODES.throttle);

  await expect(page.getByRole('alert')).toContainText('Zu viele Versuche');
});

test('US2-5: Abbruch lässt den Code gültig', async ({ page }) => {
  await page.goto('/konto-anlegen');
  await enterCode(page, INVITATION_CODES.abort);
  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();

  await page.getByRole('button', { name: 'Kontoanlage abbrechen' }).click();
  await expect(page).toHaveURL(/\/konto-anlegen$/);
  await enterCode(page, INVITATION_CODES.abort);

  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();
});
