/**
 * End-to-end tests of US1 "Sicher anmelden" (tasks.md T043, spec.md US1, quickstart.md).
 *
 * Runs against variant A of the quickstart with fresh test accounts `e2e.01` to `e2e.15`
 * (`VERA_SEED_EXTRA_ACCOUNTS`) and the start password `E2E_START_PASSWORD`. Passkeys use the
 * virtual authenticator of Chromium. Scenario 10 (8 hours) and 11 (account locked outside the
 * feature) need an adjustable clock or database access; they are covered by the automated
 * acceptance tests `SessionLifetimeIT.endsAfterEightHours` and
 * `SessionLifetimeIT.disabledAccountEndsSessions`.
 */
import { expect, test, type Page } from '@playwright/test';
import { addVirtualPasskey, type VirtualPasskey } from './support/passkey';
import { goBackAfterLogout } from './support/session';

/** Start password of the seeded accounts. */
const START_PASSWORD = process.env.E2E_START_PASSWORD ?? '';

/** Own password chosen during the setup. */
const OWN_PASSWORD = 'ein eigenes langes Passwort für die Tests';

/** Neutral message of every failed login (FR-002). */
const LOGIN_FAILED = /Die Anmeldung war nicht möglich/;

test.beforeAll(() => {
  expect(START_PASSWORD, 'E2E_START_PASSWORD must be set').not.toBe('');
});

/**
 * Sends user name and password on the login page.
 *
 * @param page the page
 * @param username the user name
 * @param password the password
 */
async function enterPassword(page: Page, username: string, password: string): Promise<void> {
  await page.goto('/anmelden');
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Weiter' }).click();
}

/**
 * Runs the whole initial setup.
 *
 * @param page the page with a virtual authenticator
 * @param username the seeded account
 * @returns the recovery codes
 */
async function setUp(page: Page, username: string): Promise<string[]> {
  await enterPassword(page, username, START_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();
  await page.getByLabel('Neues Passwort').fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await expect(page.getByRole('heading', { name: 'Passkey registrieren' })).toBeVisible();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await expect(page.getByRole('heading', { name: 'Ersatzcodes sichern' })).toBeVisible();
  const codes = (await page.locator('.recovery-codes code').allTextContents()).map((code) =>
    code.replaceAll(' ', ''),
  );
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  return codes;
}

/**
 * Logs in with password and passkey.
 *
 * @param page the page with the authenticator of the account
 * @param username the user name
 */
async function logIn(page: Page, username: string): Promise<void> {
  await enterPassword(page, username, OWN_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Zweiter Faktor' })).toBeVisible();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
}

/**
 * Logs out with the button of the page frame.
 *
 * @param page the page
 */
async function logOut(page: Page): Promise<void> {
  await page.getByRole('button', { name: 'Abmelden' }).click();
  // Exact name: the account page shows the heading "Erneut anmelden" before the logout ends.
  await expect(page).toHaveURL(/\/anmelden$/);
  await expect(page.getByRole('heading', { name: 'Anmelden', exact: true })).toBeVisible();
}

/**
 * Attaches a virtual authenticator.
 *
 * @param page the page
 * @returns the authenticator
 */
function passkey(page: Page): Promise<VirtualPasskey> {
  return addVirtualPasskey(page);
}

test('1: Passwort und Passkey führen zur Mandatsliste mit Hinweis auf die letzte Anmeldung', async ({
  page,
}) => {
  await passkey(page);
  await setUp(page, 'e2e.01');
  await logOut(page);

  await logIn(page, 'e2e.01');

  await expect(page.getByText(/Letzte Anmeldung:/)).toBeVisible();
  await expect(page.getByText(/Fehlgeschlagene Anmeldeversuche seitdem: 0/)).toBeVisible();
});

test('2: nur das Passwort erreicht keine Mandatsdaten', async ({ page }) => {
  await passkey(page);
  await setUp(page, 'e2e.02');
  await logOut(page);

  await enterPassword(page, 'e2e.02', OWN_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Zweiter Faktor' })).toBeVisible();
  await page.goto('/mandate');

  await expect(page).toHaveURL(/\/anmelden\/zweiter-faktor$/);
  const status = await page.evaluate(
    async () => (await fetch('/api/mandates/AAAAAAAAAAAAAAAAAAAAAA')).status,
  );
  expect(status).toBe(403);
});

test('3: falsche Angaben und unbekannte Kennung zeigen dieselbe neutrale Meldung', async ({
  page,
}) => {
  await enterPassword(page, 'e2e.03', 'falsches Passwort, lang genug');
  const wrong = await page.getByRole('alert').textContent();
  await enterPassword(page, 'e2e.gibt-es-nicht', 'falsches Passwort, lang genug');
  const unknown = await page.getByRole('alert').textContent();

  expect(wrong).toMatch(LOGIN_FAILED);
  expect(unknown).toBe(wrong);
});

test('4: nach drei Fehlversuchen Wartezeit, danach gelingt die Anmeldung', async ({ page }) => {
  test.setTimeout(90_000);
  for (let i = 0; i < 3; i++) {
    await enterPassword(page, 'e2e.04', 'falsches Passwort, lang genug');
    await expect(page.getByRole('alert')).toHaveText(LOGIN_FAILED);
  }

  await enterPassword(page, 'e2e.04', START_PASSWORD);
  await expect(page.getByRole('alert')).toHaveText(LOGIN_FAILED);
  await page.waitForTimeout(31_000);
  await enterPassword(page, 'e2e.04', START_PASSWORD);

  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();
});

test('5: nach dem Abmelden führen Zurück und gespeicherte Links zur Anmeldung', async ({
  page,
}) => {
  await passkey(page);
  await setUp(page, 'e2e.05');
  await page.goto('/konto');
  await logOut(page);

  await goBackAfterLogout(page);
  await expect(page).toHaveURL(/\/anmelden$/);
  await page.goto('/mandate');
  await expect(page).toHaveURL(/\/anmelden$/);
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toHaveCount(0);
});

test('6: Erstanmeldung vollständig, danach ist das Startpasswort ungültig', async ({ page }) => {
  await passkey(page);
  await setUp(page, 'e2e.06');
  await logOut(page);

  await enterPassword(page, 'e2e.06', START_PASSWORD);

  await expect(page.getByRole('alert')).toHaveText(LOGIN_FAILED);
});

test('7: begonnene Erstanmeldung führt zurück zur Einrichtung', async ({ page }) => {
  await enterPassword(page, 'e2e.07', START_PASSWORD);
  await page.getByLabel('Neues Passwort').fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await expect(page.getByRole('heading', { name: 'Passkey registrieren' })).toBeVisible();
  await logOut(page);

  await enterPassword(page, 'e2e.07', OWN_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Passkey registrieren' })).toBeVisible();
  await page.goto('/mandate');

  await expect(page).toHaveURL(/\/erstanmeldung\/passkey$/);
});

test('8: Ersatzcode statt Passkey, nur einmal verwendbar', async ({ page, browser }) => {
  await passkey(page);
  const codes = await setUp(page, 'e2e.08');
  const code = codes[0] ?? '';

  const otherDevice = await browser.newPage();
  await enterPassword(otherDevice, 'e2e.08', OWN_PASSWORD);
  await otherDevice.getByLabel('Ersatzcode').fill(code);
  await otherDevice.getByRole('button', { name: 'Mit Ersatzcode anmelden' }).click();
  await expect(otherDevice.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();
  await logOut(otherDevice);

  await enterPassword(otherDevice, 'e2e.08', OWN_PASSWORD);
  await otherDevice.getByLabel('Ersatzcode').fill(code);
  await otherDevice.getByRole('button', { name: 'Mit Ersatzcode anmelden' }).click();
  await expect(otherDevice.getByRole('alert')).toHaveText(LOGIN_FAILED);
  await otherDevice.close();
});

test('9: Passwortmanager können die Felder ausfüllen, Einfügen ist erlaubt', async ({ page }) => {
  await page.goto('/anmelden');
  await expect(page.getByLabel('Benutzerkennung')).toHaveAttribute('autocomplete', 'username');
  await expect(page.getByLabel('Passwort', { exact: true })).toHaveAttribute(
    'autocomplete',
    'current-password',
  );
  await page.getByLabel('Benutzerkennung').fill('e2e.09');
  await page.getByLabel('Passwort', { exact: true }).focus();
  await page.keyboard.insertText(START_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();

  await expect(page.getByLabel('Neues Passwort')).toHaveAttribute('autocomplete', 'new-password');
  await expect(page.locator('input[autocomplete="username"]')).toHaveValue('e2e.09');
});

test('12: ein bekanntes Gerät wird durch Fehlversuche von unbekannten Geräten nicht aufgehalten', async ({
  page,
  browser,
}) => {
  await passkey(page);
  await setUp(page, 'e2e.12');
  await logOut(page);

  for (let i = 0; i < 4; i++) {
    const attacker = await browser.newPage();
    await enterPassword(attacker, 'e2e.12', 'falsches Passwort, lang genug');
    await attacker.close();
  }

  await logIn(page, 'e2e.12');
});

test('13: Fehlversuche mehrerer unbekannter Geräte bremsen jedes weitere unbekannte Gerät', async ({
  browser,
}) => {
  for (let i = 0; i < 3; i++) {
    const attacker = await browser.newPage();
    await enterPassword(attacker, 'e2e.13', 'falsches Passwort, lang genug');
    await attacker.close();
  }

  const another = await browser.newPage();
  await enterPassword(another, 'e2e.13', START_PASSWORD);

  await expect(another.getByRole('alert')).toHaveText(LOGIN_FAILED);
  await another.close();
});
