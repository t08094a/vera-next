/**
 * End-to-end tests of US6 "Eigenen Zugang verwalten", acceptance scenarios 1 to 5 (tasks.md T095).
 *
 * Uses the fresh test accounts `e2e.38` to `e2e.42`. Passkeys use the virtual authenticator of
 * Chromium, which belongs to one browser context; a second session of the same account logs in
 * with a recovery code. A second passkey is registered on a second virtual authenticator, as on
 * another device, because an authenticator refuses a second passkey of the same account. That each change is recorded is checked by `AccountManagementIT`.
 */
import { expect, test, type Browser, type Page } from '@playwright/test';
import { addVirtualPasskey, type VirtualPasskey } from './support/passkey';
import { loggedInAs, OWN_PASSWORD } from './support/session';

/** A new own password. */
const NEW_PASSWORD = 'ein ganz neues langes Passwort für später';

/**
 * Opens a new context with a virtual authenticator and completes the setup of an account.
 *
 * @param browser the browser
 * @param username the account
 * @returns the page, the recovery codes and the virtual authenticator
 */
async function person(
  browser: Browser,
  username: string,
): Promise<{ page: Page; codes: string[]; passkey: VirtualPasskey }> {
  const context = await browser.newContext();
  const page = await context.newPage();
  const setup = await loggedInAs(page, username);
  return { page, ...setup };
}

/**
 * Opens the account page and logs in again with password and passkey.
 *
 * @param page the page
 */
async function renew(page: Page): Promise<void> {
  await page.getByRole('link', { name: 'Zugang verwalten' }).click();
  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(page.getByText(/Erneut angemeldet bis/)).toBeVisible();
}

/**
 * Logs in with password and recovery code on a new page without passkey.
 *
 * @param browser the browser
 * @param username the account
 * @param password the password
 * @param code the recovery code
 * @returns the page
 */
async function logInWithCode(
  browser: Browser,
  username: string,
  password: string,
  code: string,
): Promise<Page> {
  const page = await (await browser.newContext()).newPage();
  await page.goto('/anmelden');
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByLabel('Ersatzcode').fill(code);
  await page.getByRole('button', { name: 'Mit Ersatzcode anmelden' }).click();
  return page;
}

test('1: Passwort ändern nach erneuter Anmeldung; nur das neue gilt', async ({ browser }) => {
  const { page, codes } = await person(browser, 'e2e.38');
  await renew(page);

  await page.getByLabel('Aktuelles Passwort').fill(OWN_PASSWORD);
  await page.getByLabel('Neues Passwort').fill(NEW_PASSWORD);
  await page.getByRole('button', { name: 'Passwort ändern' }).click();

  await expect(page.getByText('Das Passwort wurde geändert.')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Andere Sitzungen beenden' })).toBeVisible();
  const withOld = await (await browser.newContext()).newPage();
  await withOld.goto('/anmelden');
  await withOld.getByLabel('Benutzerkennung').fill('e2e.38');
  await withOld.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await withOld.getByRole('button', { name: 'Weiter' }).click();
  await expect(withOld.getByRole('alert')).toContainText(/nicht möglich/);
  const withNew = await logInWithCode(browser, 'e2e.38', NEW_PASSWORD, codes[1] ?? '');
  await expect(withNew.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
});

test('2: ohne erneute Anmeldung keine Änderung', async ({ browser }) => {
  const { page } = await person(browser, 'e2e.39');
  await page.getByRole('link', { name: 'Zugang verwalten' }).click();

  await expect(page.getByRole('heading', { name: 'Erneut anmelden' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Passwort ändern' })).toBeDisabled();
  await expect(page.getByRole('button', { name: 'Neue Ersatzcodes erzeugen' })).toBeDisabled();
  const status = await page.evaluate(async (current) => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const response = await fetch('/api/account/password', {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: JSON.stringify({
        currentPassword: current,
        newPassword: 'ein anderes langes Passwort',
      }),
    });
    return response.status;
  }, OWN_PASSWORD);
  expect(status).toBe(403);
});

test('3: Passkey hinzufügen und entfernen, der letzte bleibt', async ({ browser }) => {
  const { page, passkey } = await person(browser, 'e2e.40');
  await renew(page);
  await passkey.remove();
  await addVirtualPasskey(page);

  await page.getByLabel('Name des neuen Passkeys').fill('Zweitgerät');
  await page.getByRole('button', { name: 'Passkey hinzufügen' }).click();
  await expect(page.getByText('Der Passkey wurde hinzugefügt.')).toBeVisible();
  await expect(page.getByText('Zweitgerät')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Entfernen' })).toHaveCount(2);

  await page.getByRole('button', { name: 'Entfernen' }).first().click();
  await expect(page.getByText('Der Passkey wurde entfernt.')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Entfernen' })).toHaveCount(0);
  await expect(page.getByText('Der letzte Passkey kann nicht entfernt werden.')).toBeVisible();
});

test('4: neue Ersatzcodes werden einmal angezeigt, frühere sind ungültig', async ({ browser }) => {
  const { page, codes } = await person(browser, 'e2e.41');
  await renew(page);

  await page.getByRole('button', { name: 'Neue Ersatzcodes erzeugen' }).click();
  await expect(page.getByText(/nur jetzt angezeigt/)).toBeVisible();
  const fresh = (await page.locator('.recovery-codes code').allTextContents()).map((code) =>
    code.replaceAll(' ', ''),
  );
  expect(fresh).toHaveLength(10);

  const withOld = await logInWithCode(browser, 'e2e.41', OWN_PASSWORD, codes[0] ?? '');
  await expect(withOld.getByRole('alert')).toContainText(/nicht möglich/);
  const withNew = await logInWithCode(browser, 'e2e.41', OWN_PASSWORD, fresh[0] ?? '');
  await expect(withNew.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
});

test('5: andere Sitzung nach Bestätigung mit einem Faktor beenden', async ({ browser }) => {
  const { page, codes } = await person(browser, 'e2e.42');
  const other = await logInWithCode(browser, 'e2e.42', OWN_PASSWORD, codes[0] ?? '');
  await expect(other.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  await page.getByRole('link', { name: 'Zugang verwalten' }).click();
  await expect(page.getByText(/Andere Sitzung/)).toBeVisible();

  await page.getByLabel('Passwort', { exact: true }).fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('button', { name: 'Mit Passkey bestätigen' })).toBeVisible();
  await page.getByRole('button', { name: 'Beenden', exact: true }).click();
  await expect(page.getByText('Die Sitzung wurde beendet.')).toBeVisible();

  await other.reload();
  await expect(other.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText(/Andere Sitzung/)).toHaveCount(0);
});
