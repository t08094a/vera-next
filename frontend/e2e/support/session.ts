/**
 * Login of a fresh seeded test account for end-to-end tests (quickstart.md: E2E).
 *
 * The accounts `e2e.NN` are created by the local seeder with the start password
 * `E2E_START_PASSWORD`; each test uses its own account because the initial setup changes it.
 */
import { expect, type Page } from '@playwright/test';
import { addVirtualPasskey } from './passkey';

/** Start password of the seeded accounts. */
export const START_PASSWORD = process.env.E2E_START_PASSWORD ?? '';

/** Own password chosen during the setup. */
export const OWN_PASSWORD = 'ein eigenes langes Passwort für die Tests';

/**
 * Completes the initial setup of a seeded account; the page is then logged in with both factors.
 *
 * @param page the page
 * @param username the seeded account
 */
export async function loggedInAs(page: Page, username: string): Promise<void> {
  expect(START_PASSWORD, 'E2E_START_PASSWORD must be set').not.toBe('');
  await addVirtualPasskey(page);
  await page.goto('/anmelden');
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(START_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByLabel('Neues Passwort').fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
}
