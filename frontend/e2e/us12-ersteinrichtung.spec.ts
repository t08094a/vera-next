/**
 * End-to-end tests of 002 US5 "Ersteinrichtung", acceptance scenarios 1 to 4 (002 tasks.md T044).
 *
 * Runs only against a fresh stack without test data (`npm run e2e:setup`: VERA_SEED=none, own
 * database volume), because the first setup is possible only once per instance.
 */
import { expect, test } from '@playwright/test';
import { maintenance, setupCode } from './support/maintenance';
import { addVirtualPasskey } from './support/passkey';

test.skip(process.env.E2E_FIRST_SETUP !== '1', 'nur mit npm run e2e:setup (leere Instanz)');

test('US5: der Erste mit Einrichtungscode wird Administrator, danach kein Einrichtungscode', async ({
  page,
}) => {
  const earlier = setupCode();
  const code = setupCode();
  await addVirtualPasskey(page);

  await page.goto('/konto-anlegen');
  await page.getByLabel('Einladungscode').fill(earlier);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  await expect(page.getByRole('alert')).toBeVisible();

  await page.getByLabel('Einladungscode').fill(code);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  await page.getByLabel('Neues Passwort').fill('ein eigenes langes Passwort der Ersteinrichtung');
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();

  await expect(page).toHaveURL(/\/verwaltung\/einladungen\?ersteinrichtung=1$/);
  await expect(page.getByText(/zweiten Administrator/)).toBeVisible();
  expect(() => maintenance()).toThrow();
});
