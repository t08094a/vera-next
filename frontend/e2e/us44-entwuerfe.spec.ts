/**
 * End-to-end tests of 025 „Eingaben als Entwurf auf dem Server sichern“ (tasks.md T032,
 * quickstart.md). The trusted person `e2e.97` changes a mandate without saving; her session ends
 * without logout (the browser loses its cookies, as after a crash); after the next login VERA opens
 * the form with the draft, she continues and saves, and deletes the draft. `e2e.98` sees the warning
 * before the end of the session with the clock of the browser. All data is invented.
 */
import { expect, test, type Page } from '@playwright/test';
import { createMandate, loggedInAs, OWN_PASSWORD } from './support/session';

/**
 * Logs in again with password and the passkey of the page.
 *
 * @param page the page with its virtual authenticator
 * @param username the account
 */
async function logInAgain(page: Page, username: string): Promise<void> {
  await page.goto('/anmelden');
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('heading', { name: 'Zweiter Faktor' })).toBeVisible();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
}

/**
 * Tells whether the browser keeps anything of the page (Web Storage, IndexedDB).
 *
 * @param page the page
 * @returns the number of stored entries and databases
 */
async function storedInBrowser(page: Page): Promise<number> {
  return page.evaluate(async () => {
    const databases = await indexedDB.databases();
    return localStorage.length + sessionStorage.length + databases.length;
  });
}

test('025: Entwurf übersteht das Sitzungsende, wird fortgesetzt, gespeichert und gelöscht', async ({
  page,
}) => {
  await loggedInAs(page, 'e2e.97');
  const id = await createMandate(page, 'Hof Entwurf');
  await page.goto(`/mandate/${id}/bearbeiten`);
  await expect(page.getByRole('heading', { name: /bearbeiten/ })).toBeVisible();

  await page.getByLabel(/^Ort/).fill('Augsburg');
  await expect(page.getByText(/Entwurf gesichert um/)).toBeVisible({ timeout: 10_000 });
  expect(await storedInBrowser(page)).toBe(0);

  // The session ends without logout, as after a crash or a closed browser.
  await page.context().clearCookies();
  await logInAgain(page, 'e2e.97');

  const proceed = page.getByRole('button', { name: 'Entwurf fortsetzen' });
  await expect(proceed).toBeVisible();
  await proceed.click();
  await expect(page.getByLabel(/^Ort/)).toHaveValue('Augsburg');
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  // After the save (and the note „saved“ of the draft) the page of the mandate opens.
  await expect(page).toHaveURL(new RegExp(`/mandate/${id}$`));

  await page.getByRole('link', { name: /^Meine Entwürfe/ }).click();
  const row = page.getByRole('row', { name: /Mandat bearbeiten/ });
  await expect(row).toContainText('gespeichert');
  await row.getByRole('button', { name: 'Löschen' }).click();
  await page
    .getByRole('alertdialog', { name: 'Entwurf löschen' })
    .getByRole('button', { name: 'Entwurf löschen' })
    .click();
  await expect(page.getByText('Sie haben keine Entwürfe.')).toBeVisible();
  expect(await storedInBrowser(page)).toBe(0);
});

test('025: Warnung zwei Minuten vor dem Sitzungsende, Sitzung verlängern', async ({ page }) => {
  await page.clock.install();
  await loggedInAs(page, 'e2e.98');

  await page.clock.fastForward('13:05');

  const warning = page.getByRole('alertdialog', { name: 'Sitzung endet bald' });
  await expect(warning).toBeVisible();
  await expect(warning).toContainText('Eingaben in Mandatsformularen sind als Entwurf gesichert.');
  await warning.getByRole('button', { name: 'Sitzung verlängern' }).click();
  await expect(warning).toBeHidden();
});
