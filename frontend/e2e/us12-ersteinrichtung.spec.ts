/**
 * End-to-end tests of 002 US5 "Ersteinrichtung", acceptance scenarios 1 to 4 (002 tasks.md T044),
 * and of 006 US1 "Organisation anlegen" (006 tasks.md T022).
 *
 * Runs only against a fresh stack without test data (`npm run e2e:setup`: VERA_SEED=none, own
 * database volume), because the first setup is possible only once per instance. The organisation
 * test continues in the same page as the first administrator, whose virtual passkey exists only
 * there; so both tests run in order on one page.
 */
import { expect, test, type Page } from '@playwright/test';
import { maintenance, setupCode } from './support/maintenance';
import { addVirtualPasskey } from './support/passkey';

test.skip(process.env.E2E_FIRST_SETUP !== '1', 'nur mit npm run e2e:setup (leere Instanz)');
test.describe.configure({ mode: 'serial' });

/** Own password of the first administrator. */
const FIRST_PASSWORD = 'ein eigenes langes Passwort der Ersteinrichtung';

/** The page of the first administrator, shared by both tests. */
let page: Page;

test.beforeAll(async ({ browser }) => {
  page = await browser.newPage();
});

test.afterAll(async () => {
  await page.close();
});

test('US5: der Erste mit Einrichtungscode wird Administrator, danach kein Einrichtungscode', async () => {
  const earlier = setupCode();
  const code = setupCode();
  await addVirtualPasskey(page);

  await page.goto('/konto-anlegen');
  await expect(page.getByRole('complementary', { name: 'Fragen zum Zugang' })).toHaveCount(0);
  await page.getByLabel('Einladungscode').fill(earlier);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  await expect(page.getByRole('alert')).toBeVisible();

  await page.getByLabel('Einladungscode').fill(code);
  await page.getByRole('button', { name: 'Code prüfen' }).click();
  await page.getByLabel('Neues Passwort').fill(FIRST_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await page.getByRole('button', { name: 'Weiter' }).click();

  await expect(page).toHaveURL(/\/verwaltung\/einladungen\?ersteinrichtung=1$/);
  await expect(page.getByText(/zweiten Administrator/)).toBeVisible();
  expect(() => maintenance()).toThrow();
});

test('006 US1: ohne Organisation keine Einladung; nach der Anlage sind Codes möglich', async () => {
  await expect(page.getByText(/Zuerst die Organisation anlegen/)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Neuen Code erzeugen' })).toBeDisabled();
  await expect(page.locator('.app-title')).toHaveText('VERA next');
  const blocked = await page.evaluate(async () => {
    const token = /XSRF-TOKEN=([^;]+)/.exec(document.cookie)?.[1] ?? '';
    const answer = await fetch('/api/admin/invitations', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
      body: JSON.stringify({ note: 'Ohne Organisation' }),
    });
    return [answer.status, ((await answer.json()) as { code?: string }).code];
  });
  expect(blocked).toEqual([409, 'ORGANISATION_MISSING']);

  await page.getByRole('link', { name: 'Organisation anlegen' }).click();
  await expect(page.getByRole('heading', { name: 'Organisation', exact: true })).toBeVisible();
  await page.getByLabel('Passwort', { exact: true }).fill(FIRST_PASSWORD);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(page.getByText(/Erneut angemeldet bis/)).toBeVisible();

  await page.getByLabel('Name der Organisation').fill('Förderverein der Freiwilligen Feuerwehr');
  await page.getByLabel('Kurzname').fill('FV FF');
  await page.getByLabel(/Bezeichnung/).fill('Geschäftsstelle');
  await page.getByLabel('E-Mail-Adresse').fill('zugang@example.org');
  await page.getByRole('button', { name: 'Organisation anlegen' }).click();

  await expect(page.getByRole('status')).toContainText('Die Organisation wurde angelegt.');
  await expect(page.locator('.app-title')).toHaveText('VERA next – FV FF');
  await expect(page).toHaveTitle('VERA next – FV FF');

  await page.getByRole('link', { name: 'Einladungscodes' }).click();
  await expect(page.getByText(/Zuerst die Organisation anlegen/)).toHaveCount(0);
  await page.getByLabel('Vermerk zur vorgesehenen Person').fill('Erste Vertrauensperson');
  await page.getByRole('button', { name: 'Neuen Code erzeugen' }).click();
  await expect(page.locator('output.code-display')).toBeVisible();
});
