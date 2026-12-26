/**
 * End-to-end tests of 031 US1 „Anmelden und Mandate überblicken“, acceptance scenarios 1 to 4: the
 * pages around the login, the header, the question before the logout and the warning before the end
 * of the session (031 tasks.md T018).
 *
 * Uses the seeded accounts `e2e.110` and `e2e.111`. Creating an account and resetting the access are
 * covered by us9 and us15; here only their pages are shown, with an invented session step, so no code
 * is used up. The organisation is invented too, because other tests change the real one.
 */
import { expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { addVirtualPasskey } from './support/passkey';
import { createMandate, loggedInAs, OWN_PASSWORD, START_PASSWORD } from './support/session';

/** Largest size of the logo in the header (contracts/ui.md „Kopfzeile“), in pixels. */
const LOGO = { width: 160, height: 40 };

/**
 * Shows an invented organisation.
 *
 * @param page the page
 * @param logo width and height of the logo of the application; without it there is none
 */
async function showOrganisation(page: Page, logo?: readonly [number, number]): Promise<void> {
  await page.unrouteAll();
  await page.route('**/api/organisation', (route) =>
    route.fulfill({
      json: {
        name: 'Musterverein Brandschutz',
        shortName: 'Musterverein',
        accessContact: { label: 'Geschäftsstelle', email: 'zugang@example.org' },
        ...(logo === undefined ? {} : { programLogo: 'a'.repeat(64) }),
      },
    }),
  );
  const [width, height] = logo ?? [1, 1];
  await page.route('**/api/organisation/logo?*', (route) =>
    route.fulfill({
      contentType: 'image/svg+xml',
      body: `<svg xmlns="http://www.w3.org/2000/svg" width="${String(width)}" height="${String(height)}">
        <rect width="100%" height="100%" fill="#336699"/></svg>`,
    }),
  );
}

/**
 * Finds fields whose label does not stand above them, or beside them for a checkbox or radio button
 * (FR-008). Fields behind an open dialog belong to another page.
 *
 * @param page the page
 * @returns the names of these fields
 */
async function misplacedLabels(page: Page): Promise<string[]> {
  return page.evaluate(() =>
    [...document.querySelectorAll('input')]
      .filter((field) => field.checkVisibility() && field.closest('[inert]') === null)
      .filter((field) => {
        const text = document
          .createTreeWalker(field.labels?.[0] ?? field, NodeFilter.SHOW_TEXT)
          .nextNode();
        if (text === null) {
          return true;
        }
        const range = document.createRange();
        range.selectNodeContents(text);
        const label = range.getBoundingClientRect();
        const box = field.getBoundingClientRect();
        return ['checkbox', 'radio'].includes(field.type)
          ? label.left < box.right
          : label.bottom > box.top + 1;
      })
      .map((field) => field.name),
  );
}

/**
 * Checks a page or dialog: labels, main action and appearance at every width.
 *
 * @param page the page
 * @param name name in the report
 * @param mainActions the buttons shown as main action
 */
async function checkPage(page: Page, name: string, mainActions: readonly string[]): Promise<void> {
  expect.soft(await misplacedLabels(page), `${name}: Beschriftungen`).toEqual([]);
  expect
    .soft(await page.locator('button.primary:visible').allTextContents(), `${name}: Hauptaktion`)
    .toEqual(mainActions);
  expect.soft(await appearanceProblems(page, name), `${name}: Aussehen`).toEqual([]);
}

/**
 * Sends the first factor.
 *
 * @param page the login page
 * @param username the account
 * @param password the password
 */
async function sendLogin(page: Page, username: string, password: string): Promise<void> {
  await page.getByLabel('Benutzerkennung').fill(username);
  await page.getByLabel('Passwort', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Weiter' }).click();
}

test('US1-1, US1-2: Anmeldeseite mit einer Hauptaktion, Fehler ohne Farbe erkennbar', async ({
  page,
}) => {
  const breaches = await watchProtection(page);
  await showOrganisation(page, [300, 100]);
  await page.goto('/anmelden');
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await checkPage(page, 'Anmelden', ['Weiter']);

  await sendLogin(page, 'gibt.es.nicht', 'ein falsches Passwort');

  const error = page.getByRole('alert');
  await expect(error).toHaveText(
    'Die Anmeldung war nicht möglich. Bitte die Angaben prüfen oder es später erneut versuchen. ' +
      'Wenn die Anmeldung wiederholt scheitert, wenden Sie sich an Ihren Administrator.',
  );
  const { sign, edge } = await error.evaluate((element) => ({
    sign: getComputedStyle(element, '::before').content,
    edge: getComputedStyle(element).borderLeftWidth,
  }));
  expect(sign).toContain('✕');
  expect(edge).toBe('5px');
  await checkPage(page, 'Anmelden fehlgeschlagen', ['Weiter']);

  await page.goto('/anmelden?grund=abgelaufen');
  await expect(page.getByText('Ihre Sitzung ist abgelaufen.')).toBeVisible();
  await checkPage(page, 'Sitzung abgelaufen', ['Weiter']);
  expect(breaches).toEqual([]);
});

test('US1-1: Seiten für Einladung, Zurücksetzen und ausstehende Freigabe', async ({ page }) => {
  test.slow();
  const breaches = await watchProtection(page);
  await showOrganisation(page);
  for (const [path, title] of [
    ['/konto-anlegen', 'Konto mit Einladungscode anlegen'],
    ['/zugang-zuruecksetzen', 'Zugang zurücksetzen'],
  ] as const) {
    await page.goto(path);
    await expect(page.getByRole('heading', { name: title })).toBeVisible();
    await checkPage(page, title, ['Code prüfen']);
  }

  let step = '';
  await page.route('**/api/auth/session', (route) =>
    route.fulfill({
      json: {
        step,
        username: 'vp-abcdefgh',
        roles: [],
        registrationExpiresAt: '2099-01-01T10:00:00Z',
        resetExpiresAt: '2099-01-01T10:00:00Z',
      },
    }),
  );
  for (const [shown, path, title, mainActions] of [
    ['REGISTRATION_PASSWORD', '/konto-anlegen/passwort', 'Eigenes Passwort festlegen', 1],
    ['REGISTRATION_PASSKEY', '/konto-anlegen/passkey', 'Passkey registrieren', 2],
    ['RESET_PASSWORD', '/zugang-zuruecksetzen/passwort', 'Neues Passwort festlegen', 1],
    ['RESET_PASSKEY', '/zugang-zuruecksetzen/passkey', 'Passkey registrieren', 2],
    ['AWAITING_APPROVAL', '/freigabe-ausstehend', 'Freigabe ausstehend', 0],
  ] as const) {
    step = shown;
    await page.goto(path);
    await expect(page.getByRole('heading', { name: title })).toBeVisible();
    const expected = [[], ['Passwort speichern'], ['Passkey registrieren']][mainActions] ?? [];
    await checkPage(page, shown, expected);
  }
  expect(breaches).toEqual([]);
});

test('US1-1, US1-3, US1-4: Erstanmeldung, Kopfzeile mit und ohne Logo, zweiter Faktor', async ({
  page,
}) => {
  test.slow();
  const breaches = await watchProtection(page);
  await addVirtualPasskey(page);
  await showOrganisation(page);
  await page.goto('/anmelden');
  await sendLogin(page, 'e2e.110', START_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Eigenes Passwort festlegen' })).toBeVisible();
  await checkPage(page, 'Erstanmeldung Passwort', ['Passwort speichern']);
  await page.getByLabel('Neues Passwort').fill(OWN_PASSWORD);
  await page.getByRole('button', { name: 'Passwort speichern' }).click();
  await expect(page.getByRole('heading', { name: 'Passkey registrieren' })).toBeVisible();
  await checkPage(page, 'Erstanmeldung Passkey', ['Passkey registrieren']);
  await page.getByRole('button', { name: 'Passkey registrieren' }).click();
  await expect(page.getByRole('heading', { name: 'Ersatzcodes sichern' })).toBeVisible();
  await page.getByLabel('Ich habe die Ersatzcodes sicher aufbewahrt.').check();
  await checkPage(page, 'Ersatzcodes', ['Weiter']);
  await page.getByRole('button', { name: 'Weiter' }).click();
  await expect(page.getByRole('heading', { name: 'Meine Mandate' })).toBeVisible();

  // Scenario 4: without a logo the title starts where the header does.
  const header = page.getByRole('banner');
  const title = page.locator('.app-title');
  await expect(title).toHaveText('VERA next – Musterverein');
  await expect(header.getByRole('img')).toHaveCount(0);
  const gap = await title.evaluate((element) => {
    const parent = element.parentElement ?? element;
    const start = parent.getBoundingClientRect().left;
    const padding = Number.parseFloat(getComputedStyle(parent).paddingLeft);
    return element.getBoundingClientRect().left - start - padding;
  });
  expect(gap).toBeCloseTo(0, 0);

  // Scenario 3: the current item is recognisable without colour, on pages below it too.
  const current = header.locator('[aria-current="page"]');
  await expect(current).toHaveText('Meine Mandate');
  await expect(current).toHaveCSS('border-bottom-width', '3px');
  await page.goto('/mandate/neu');
  await expect(current).toHaveText('Meine Mandate');
  await page.getByRole('link', { name: 'Zugang verwalten' }).click();
  await expect(current).toHaveText('Zugang verwalten');

  for (const logo of [
    [600, 50],
    [50, 600],
  ] as const) {
    await showOrganisation(page, logo);
    await page.goto('/mandate');
    const image = header.getByRole('img', { name: 'Musterverein Brandschutz' });
    await expect(image).toBeVisible();
    const box = await image.boundingBox();
    expect(box?.width).toBeLessThanOrEqual(LOGO.width);
    expect(box?.height).toBeLessThanOrEqual(LOGO.height);
    const edges = await header.evaluate((element) =>
      [...element.children].map((child) => {
        const { left, right } = child.getBoundingClientRect();
        return { left, right };
      }),
    );
    expect(edges).toHaveLength(4);
    for (const [index, { left }] of edges.entries()) {
      expect(left - (edges[index - 1]?.right ?? 0)).toBeGreaterThanOrEqual(8);
    }
  }
  expect(await appearanceProblems(page, 'Kopfzeile mit Logo')).toEqual([]);

  await page.getByRole('button', { name: 'Abmelden' }).click();
  await sendLogin(page, 'e2e.110', OWN_PASSWORD);
  await expect(page.getByRole('heading', { name: 'Zweiter Faktor' })).toBeVisible();
  await checkPage(page, 'Zweiter Faktor', ['Mit Passkey bestätigen']);
  expect(breaches).toEqual([]);
});

test('031 FR-011, FR-012: Rückfrage beim Abmelden, Sitzungswarnung über dem offenen Dialog', async ({
  page,
}) => {
  test.slow();
  await page.clock.install();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.111');
  const id = await createMandate(page, 'Hof Rückfrage');

  // A draft stays on the server, so nothing gets lost.
  await page.goto(`/mandate/${id}/bearbeiten`);
  await page.getByLabel(/^Ort/).fill('Musterstadt');
  await expect(page.getByText(/Entwurf gesichert um/)).toBeVisible({ timeout: 10_000 });
  const logout = page.getByRole('banner').getByRole('button', { name: 'Abmelden' });
  await logout.click();
  const question = page.getByRole('alertdialog', { name: 'Abmelden?' });
  const cancel = question.getByRole('button', { name: 'Abbrechen' });
  await expect(question).toContainText('1 Entwurf bleibt auf dem Server erhalten');
  await expect(cancel).toBeFocused();
  await checkPage(page, 'Abmelden mit Entwurf', ['Abmelden']);

  // Neither mouse nor keyboard reaches the page behind.
  const covered = await page.locator('header nav a').evaluateAll((links) =>
    links.every((link) => {
      const { left, top, width, height } = link.getBoundingClientRect();
      const hit = document.elementFromPoint(left + width / 2, top + height / 2);
      return hit?.closest('.modal-backdrop') !== null;
    }),
  );
  expect(covered).toBe(true);
  for (let step = 0; step < 6; step += 1) {
    await page.keyboard.press('Tab');
    await expect(page.locator(':is(header, main) :focus')).toHaveCount(0);
  }
  await page.keyboard.press('Escape');
  await expect(question).toBeVisible();
  await cancel.click();
  await expect(question).toHaveCount(0);
  await expect(logout).toBeFocused();
  await expect(page.getByLabel(/^Ort/)).toHaveValue('Musterstadt');

  // Settings have no drafts, so the logout is a final action.
  await page.goto('/einstellungen');
  await page.getByLabel('Name *').fill('Erika Mustermann');
  await logout.click();
  await expect(question).toContainText('sind nicht gespeichert und gehen verloren');
  const final = question.getByRole('button', { name: 'Abmelden' });
  await expect(final).toHaveClass('danger');
  await expect(final).toHaveCSS('border-top-width', '2px');
  await checkPage(page, 'Abmelden mit Verlust', []);

  // The warning lies above the question and can be used; afterwards everything is as before.
  await page.clock.fastForward('13:05');
  const warning = page.getByRole('alertdialog', { name: 'Sitzung endet bald' });
  const extend = warning.getByRole('button', { name: 'Sitzung verlängern' });
  await expect(extend).toBeFocused();
  await checkPage(page, 'Sitzungswarnung über der Rückfrage', ['Sitzung verlängern']);
  await extend.click();
  await expect(warning).toHaveCount(0);
  await expect(question).toBeVisible();
  await expect(cancel).toBeFocused();
  await cancel.click();
  await expect(page.getByLabel('Name *')).toHaveValue('Erika Mustermann');

  // Without a dialog the page beside the warning stays usable.
  await page.clock.fastForward('13:05');
  await expect(warning).toBeVisible();
  await page.getByLabel('Telefon *').fill('09123 4567');
  await expect(page.getByLabel('Telefon *')).toHaveValue('09123 4567');
  await extend.click();

  await logout.click();
  await final.click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Erika Mustermann')).toHaveCount(0);
  expect(breaches).toEqual([]);
});
