/**
 * End-to-end tests of the first step of 031 (tasks.md T018, T029 to T034): the pages around the login,
 * the header, the question before the logout, the warning before the end of the session and the
 * mandate list (US1), devices and aids (US4), and that all other pages still work (US5).
 *
 * Uses the seeded accounts `e2e.110`, `e2e.111`, `e2e.121`, `e2eadmin.23` and `e2eexport.07`; the
 * mandate list belongs to an invented account. Creating an account and resetting the access are
 * covered by us9 and us15; here only their pages are shown, with an invented session step, so no code
 * is used up. The organisation is invented too, because other tests change the real one.
 */
import { chromium, expect, test, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection } from './support/appearance';
import { OVERVIEW } from './support/contribution';
import { addWholeSumPositions, createFarmMandate } from './support/mandates';
import { listLine, showMandateList } from './support/mandateList';
import { addVirtualPasskey } from './support/passkey';
import {
  closeVersion,
  createMandate,
  loggedInAs,
  OWN_PASSWORD,
  START_PASSWORD,
} from './support/session';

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
  // Only headings are larger than the text (FR-023).
  await expect(page.locator('.recovery-codes > li').first()).toHaveCSS('font-size', '16px');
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

  // Without the appearance everything still works (spec „Edge Cases“).
  await page.route('**/*.css', (route) => route.abort());
  await page.goto('/anmelden');
  await expect(page.locator('body')).toHaveCSS('margin', '8px');
  await sendLogin(page, 'e2e.111', OWN_PASSWORD);
  await page.getByRole('button', { name: 'Mit Passkey bestätigen' }).click();
  await expect(page.getByRole('link', { name: 'Hof Rückfrage' })).toBeVisible();
  await logout.click();
  await question.getByRole('button', { name: 'Abmelden' }).click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  expect(breaches).toEqual([]);
});

test('US1-5: lange Mandatsliste mit stehender Kopfzeile, Beträgen und Statusmarken', async ({
  page,
}) => {
  test.slow();
  const breaches = await watchProtection(page);
  await showMandateList(page);
  await page.goto('/mandate');
  const rows = page.locator('.mandate-list tbody tr');
  await expect(rows).toHaveCount(40);
  await expect(page.locator('a.primary')).toHaveText('Neues Mandat');

  // The headings stay at the edge of the window, and the amounts end at the same place.
  await rows.last().scrollIntoViewIfNeeded();
  const headings = page.locator('.mandate-list thead th');
  await expect(headings).toHaveCount(7);
  for (const heading of await headings.all()) {
    await expect(heading).toBeInViewport({ ratio: 0.95 });
  }
  const amounts = page.locator('.mandate-list tbody .amount');
  await expect(amounts.first()).toHaveCSS('font-variant-numeric', 'tabular-nums');
  const ends = await amounts.evaluateAll((cells) =>
    cells.map((cell) => {
      const text = document.createRange();
      // Up to the sign of the currency; „(Entwurf)“ must not move the digits.
      const end = [...cell.childNodes].findLast((node) => node.textContent?.includes('€'));
      text.selectNodeContents(end ?? cell);
      return Math.round(text.getBoundingClientRect().right);
    }),
  );
  expect(new Set(ends).size).toBe(1);

  for (const [row, text, edge] of [
    [0, 'aktiv', 'solid'],
    [1, 'gekündigt zum 31.12.2026', 'dashed'],
    [2, 'archiviert', 'double'],
  ] as const) {
    const badge = rows.nth(row).locator('.badge');
    await expect(badge).toHaveText(text);
    await expect(badge).toHaveCSS('border-top-style', edge);
  }

  // Sorting works at the heading that stays.
  await page.getByRole('button', { name: 'Mandatsnummer' }).click();
  await expect(rows.first()).toContainText('Musterhof 40');
  expect(await appearanceProblems(page, 'Mandatsliste')).toEqual([]);

  // Just wide enough for all columns, also with long values.
  await page.setViewportSize({ width: 1024, height: 768 });
  const { scrollWidth, clientWidth } = await page.evaluate(() => {
    const { scrollWidth, clientWidth } = document.documentElement;
    return { scrollWidth, clientWidth };
  });
  expect(scrollWidth).toBe(clientWidth);

  const field = page.getByRole('textbox', { name: 'Mandate filtern' });
  await field.fill('x');
  await expect(page.getByText('Bitte mindestens 2 Zeichen eingeben.')).toBeVisible();
  expect(await appearanceProblems(page, 'Mandatsliste, Filter zu kurz')).toEqual([]);
  await field.fill('gibt es nicht');
  await expect(page.getByText('Kein Mandat passt zum Filter.')).toBeVisible();
  expect(await appearanceProblems(page, 'Mandatsliste ohne Treffer')).toEqual([]);

  let answer: (() => void) | undefined;
  const held = new Promise<void>((resolve) => {
    answer = resolve;
  });
  await page.route('**/api/mandates/list', async (route) => {
    await held;
    await route.fulfill({ status: 500, json: {} });
  });
  await page.goto('/mandate');
  await expect(page.getByText('Liste wird geladen')).toBeVisible();
  expect(await appearanceProblems(page, 'Mandatsliste lädt')).toEqual([]);
  answer?.();
  await expect(page.getByRole('alert')).toBeVisible();
  expect(await appearanceProblems(page, 'Mandatsliste mit Fehler')).toEqual([]);
  expect(breaches).toEqual([]);
});

test('US4-2: Mandatsliste mit dem Finger, Wischen öffnet kein Mandat', async ({ browser }) => {
  const context = await browser.newContext({
    viewport: { width: 390, height: 800 },
    hasTouch: true,
    isMobile: true,
  });
  const page = await context.newPage();
  const openings = await showMandateList(page);
  await page.goto('/mandate');
  const area = page.getByRole('region', { name: 'Tabelle der Mandate' });
  const name = page.getByRole('link', { name: 'Musterhof 3', exact: true });
  await area.evaluate((element) => {
    element.scrollIntoView({ block: 'start' });
  });

  // Every link is high enough and keeps away from its neighbours.
  const boxes = await page.locator('.mandate-list tbody a').evaluateAll((links) =>
    links.map((link) => {
      const { left, right, top, bottom } = link.getBoundingClientRect();
      return { left, right, top, bottom };
    }),
  );
  expect(boxes).toHaveLength(80);
  for (const [index, box] of boxes.entries()) {
    expect(box.bottom - box.top).toBeGreaterThanOrEqual(44);
    expect(box.right - box.left).toBeGreaterThanOrEqual(24);
    // The same column of the next row, and the name beside the number.
    expect(boxes[index + 2]?.top ?? Infinity).toBeGreaterThan(box.bottom);
    if (index % 2 === 0) {
      expect(boxes[index + 1]?.left ?? 0).toBeGreaterThan(box.right);
    }
  }

  // Sideways and down, each time starting on a name.
  const cdp = await context.newCDPSession(page);
  /**
   * Moves a finger that starts on the name.
   *
   * @param x way to the right
   * @param y way down
   */
  const swipe = async (x: number, y: number): Promise<void> => {
    const box = await name.boundingBox();
    const from = { x: (box?.x ?? 0) + 40, y: (box?.y ?? 0) + 20 };
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [from] });
    for (let step = 1; step <= 10; step += 1) {
      const point = { x: from.x + (x * step) / 10, y: from.y + (y * step) / 10 };
      await cdp.send('Input.dispatchTouchEvent', { type: 'touchMove', touchPoints: [point] });
    }
    await cdp.send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
  };
  const start = await area.boundingBox();
  /**
   * Reads how far the table has moved.
   *
   * @returns the way in pixels
   */
  const left = (): Promise<number> => area.evaluate((element) => element.scrollLeft);
  await swipe(-150, 0);
  await expect.poll(left).toBeGreaterThan(100);
  // The rest of the way, so the last column shows.
  await area.evaluate((element) => {
    element.scrollLeft = element.scrollWidth;
  });
  const cell = page.locator('.mandate-list tbody td.policyholder').nth(2);
  const held = await cell.boundingBox();
  expect(held?.x).toBeCloseTo(start?.x ?? 0, 0);
  expect(held?.width).toBeLessThanOrEqual(195);
  await expect(page.getByRole('columnheader', { name: 'Status' })).toBeInViewport({ ratio: 0.95 });
  await expect(page.getByRole('columnheader', { name: 'Versicherungsnehmer' })).toBeInViewport({
    ratio: 0.95,
  });
  await swipe(0, -150);
  await expect.poll(() => area.evaluate((element) => element.scrollTop)).toBeGreaterThan(100);
  await expect(page.getByRole('columnheader', { name: 'Status' })).toBeInViewport({ ratio: 0.95 });
  await expect(page).toHaveURL(/\/mandate$/);
  expect(openings).toEqual([]);
  await test.info().attach('Mandatsliste gewischt, 390', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  await page.getByRole('link', { name: 'Musterhof 7', exact: true }).tap();
  await expect(page).toHaveURL(new RegExp(`/mandate/${String(listLine(6).id)}$`));
  await context.close();
});

/**
 * Goes through the page with the keyboard and checks each stop: a visible outline, and not hidden
 * behind something that stays while the page scrolls (WCAG 2.4.7, 2.4.11).
 *
 * @param page the page
 * @param key `Tab` or `Shift+Tab`
 * @param stops the number of stops
 * @returns the problems, and the names of the stops
 */
async function walk(
  page: Page,
  key: string,
  stops: number,
): Promise<{ readonly problems: string[]; readonly names: string[] }> {
  const problems: string[] = [];
  const names: string[] = [];
  for (let stop = 0; stop < stops; stop += 1) {
    await page.keyboard.press(key);
    const { name, outline, shown } = await page.evaluate(async () => {
      // The warning before the end of the session makes room in the next frame.
      await new Promise((resolve) => {
        requestAnimationFrame(() => requestAnimationFrame(resolve));
      });
      const element = document.activeElement ?? document.body;
      const { left, top, width, height } = element.getBoundingClientRect();
      const style = getComputedStyle(element);
      const shown = [0.1, 0.5, 0.9].some((x) =>
        [0.1, 0.5, 0.9].some((y) => {
          const hit = document.elementFromPoint(left + width * x, top + height * y);
          return hit !== null && (element.contains(hit) || hit.contains(element));
        }),
      );
      const label = (element as HTMLInputElement).labels?.[0]?.textContent;
      return {
        name: element.getAttribute('aria-label') ?? label ?? element.textContent,
        outline: `${style.outlineStyle} ${style.outlineWidth}`,
        shown,
      };
    });
    names.push(name);
    if (outline !== 'solid 3px') {
      problems.push(`${name}: Fokus nicht sichtbar (${outline})`);
    }
    if (!shown) {
      problems.push(`${name}: Fokus verdeckt`);
    }
  }
  return { problems, names };
}

test('US4-3: nur mit der Tastatur, Fokus sichtbar und nie verdeckt', async ({ page }) => {
  test.slow();
  await showMandateList(page, { lines: Array.from({ length: 25 }, (_, index) => listLine(index)) });
  for (const [width, height] of [
    [1280, 500],
    [320, 700],
  ] as const) {
    await page.setViewportSize({ width, height });
    await page.goto('/mandate');
    await expect(page.locator('.mandate-list tbody tr')).toHaveCount(25);
    // Menu 4, logout, new mandate, search 4, filter 2, area, headings 7, links 50.
    const stops = 70;
    const down = await walk(page, 'Tab', stops);
    expect(down.names[0]).toBe('Meine Mandate');
    expect(down.names.at(-1)).toBe('Musterhof 25');
    const up = await walk(page, 'Shift+Tab', stops - 1);
    expect(up.names.at(-1)).toBe('Meine Mandate');
    expect([...down.problems, ...up.problems], String(width)).toEqual([]);
  }

  // The keyboard scrolls the table in its own area, and Enter opens the mandate.
  const area = page.getByRole('region', { name: 'Tabelle der Mandate' });
  await area.focus();
  await page.keyboard.press('ArrowRight');
  await expect.poll(() => area.evaluate((element) => element.scrollLeft)).toBeGreaterThan(0);
  await page.getByRole('link', { name: 'Musterhof 3', exact: true }).press('Enter');
  await expect(page).toHaveURL(new RegExp(`/mandate/${String(listLine(2).id)}$`));
});

test('US4-3: die Sitzungswarnung verdeckt den Fokus nie', async ({ page }) => {
  test.slow();
  await page.clock.install();
  await showMandateList(page, { lines: Array.from({ length: 25 }, (_, index) => listLine(index)) });
  // The hard end: a key extends the session, so the warning about inactivity would disappear.
  const sessionEndsAt = new Date(Date.now() + 10 * 60 * 1000).toISOString();
  await page.route('**/api/auth/session', (route) =>
    route.fulfill({
      json: {
        step: 'AUTHENTICATED',
        username: 'vp-abcdefgh',
        roles: ['TRUSTED_PERSON'],
        sessionEndsAt,
      },
    }),
  );
  await page.setViewportSize({ width: 320, height: 640 });
  await page.goto('/mandate');
  await expect(page.locator('.mandate-list tbody tr')).toHaveCount(25);
  await page.clock.fastForward('08:00');
  const warning = page.getByRole('alertdialog', { name: 'Sitzung endet bald' });
  await expect(warning).toBeVisible();

  // The menu stands at the upper edge, where the page cannot scroll any further.
  await page.getByRole('link', { name: 'Musterhof 25', exact: true }).focus();
  const up = await walk(page, 'Shift+Tab', 69);
  expect(up.names.at(-1)).toBe('Meine Mandate');
  await test.info().attach('Sitzungswarnung ausgewichen, 320', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });
  const down = await walk(page, 'Tab', 69);
  expect(down.names.at(-1)).toBe('Musterhof 25');
  await expect(warning).toBeVisible();
  expect([...up.problems, ...down.problems]).toEqual([]);
});

test('US4-1: doppelt so große Schrift bei 320 Bildpunkten', async ({ baseURL }) => {
  // The setting of the browser, not a zoom: it also changes the widths in rem.
  const browser = await chromium.launch({ args: ['--blink-settings=defaultFontSize=32'] });
  const page = await browser.newPage({
    ...(baseURL === undefined ? {} : { baseURL }),
    viewport: { width: 320, height: 800 },
  });
  /**
   * Checks that only the table scrolls sideways and that the text is large.
   *
   * @param name name in the report
   */
  const check = async (name: string): Promise<void> => {
    await expect(page.locator('h1')).toBeVisible();
    const { size, scrollWidth, clientWidth } = await page.evaluate(() => ({
      size: getComputedStyle(document.body).fontSize,
      scrollWidth: document.documentElement.scrollWidth,
      clientWidth: document.documentElement.clientWidth,
    }));
    await test.info().attach(`${name}, Schrift 200 %`, {
      body: await page.screenshot({ fullPage: true }),
      contentType: 'image/png',
    });
    expect.soft(size, name).toBe('32px');
    expect.soft(scrollWidth, `${name}: scrollt seitlich`).toBe(clientWidth);
  };
  await showOrganisation(page);
  for (const path of ['/anmelden', '/konto-anlegen', '/zugang-zuruecksetzen']) {
    await page.goto(path);
    await check(path);
  }
  await showMandateList(page);
  await page.goto('/mandate');
  await expect(page.locator('.mandate-list tbody tr')).toHaveCount(40);
  await check('Mandatsliste');
  await page.getByRole('link', { name: 'Musterhof 2', exact: true }).click();
  await expect(page).toHaveURL(/\/mandate\/0{8}-/);
  await browser.close();
});

test('US4-5, US4-6: Kontrast, Bewegung und dunkles Betriebssystem', async ({ page }) => {
  await showMandateList(page);
  await page.emulateMedia({ forcedColors: 'active' });
  await page.goto('/mandate');
  await expect(page.locator('.mandate-list tbody tr')).toHaveCount(40);
  /**
   * Reads the lower edge, which every surface with a meaning needs in this mode.
   *
   * @param selector the element
   * @returns style and width
   */
  const edge = (selector: string): Promise<string> =>
    page
      .locator(selector)
      .first()
      .evaluate((element) => {
        const { borderBottomStyle, borderBottomWidth } = getComputedStyle(element);
        return `${borderBottomStyle} ${borderBottomWidth}`;
      });
  expect(await edge('input[type="text"]')).toBe('solid 1px');
  expect(await edge('a.primary')).toBe('solid 1px');
  expect(await edge('header [aria-current="page"]')).toBe('solid 3px');
  expect(await edge('.badge')).toBe('solid 1px');
  expect(await edge('.badge.terminated')).toBe('dashed 1px');
  expect(await edge('.badge.archived')).toBe('double 3px');
  await page.getByRole('button', { name: 'Suchen' }).focus();
  await page.keyboard.press('Shift+Tab');
  await expect(page.locator(':focus')).toHaveCSS('outline-style', 'solid');
  await test.info().attach('Kontrastmodus, 1280', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  /**
   * Reads the ground, the text and the times of transitions.
   *
   * @returns the values
   */
  const look = (): Promise<Record<string, string>> =>
    page.evaluate(() => {
      const { backgroundColor, color, colorScheme } = getComputedStyle(document.documentElement);
      const button = document.querySelector('button') ?? document.body;
      return {
        backgroundColor,
        color,
        colorScheme,
        transition: getComputedStyle(button).transitionDuration,
      };
    });
  await page.emulateMedia({ forcedColors: 'none', colorScheme: 'light' });
  const light = await look();
  expect(light.transition).toContain('0.12s');
  await page.emulateMedia({ colorScheme: 'dark' });
  expect(await look()).toEqual(light);
  await page.emulateMedia({ colorScheme: 'light', reducedMotion: 'reduce' });
  expect(await look()).toEqual({ ...light, transition: '0s' });
});

test('031 Grenzfälle: sehr lange Namen und ein Konto mit allen Rollen', async ({ page }) => {
  test.slow();
  const roles = ['TRUSTED_PERSON', 'ADMINISTRATOR', 'EXPORT', 'DIRECT_DEBIT'];
  const company = 'Landwirtschaftsgesellschaft '.repeat(4);
  await showMandateList(page, {
    roles,
    lines: [
      listLine(0, {
        policyholderName: `${company}mbH & Co. KG`,
        city: 'Neustadt an der Musterach',
      }),
      listLine(1, { policyholderName: 'Muster'.repeat(30), city: 'Musterstadt'.repeat(4) }),
      listLine(2, { policyholderName: 'M' }),
    ],
  });
  await page.route('**/api/organisation', (route) =>
    route.fulfill({
      json: {
        name: 'Verein',
        shortName: `${'Musterbrandversicherungsverein'.repeat(2)} ${company}`,
        accessContact: { label: 'Geschäftsstelle', email: 'zugang@example.org' },
      },
    }),
  );
  await page.goto('/mandate');
  await expect(page.locator('.mandate-list tbody tr')).toHaveCount(3);
  await expect(page.locator('header nav a')).toHaveCount(7);
  expect(await appearanceProblems(page, 'Lange Namen, alle Rollen')).toEqual([]);
  await page.setViewportSize({ width: 1024, height: 768 });
  const { scrollWidth, clientWidth } = await page.evaluate(() => {
    const { scrollWidth, clientWidth } = document.documentElement;
    return { scrollWidth, clientWidth };
  });
  expect(scrollWidth).toBe(clientWidth);
});

/**
 * Opens pages of the later steps and checks that they can be read at every width (FR-019).
 *
 * @param page the logged in page
 * @param pages address and main heading of each page
 */
async function checkOtherPages(
  page: Page,
  pages: readonly (readonly [string, string | RegExp])[],
): Promise<void> {
  for (const [path, title] of pages) {
    await page.goto(path);
    await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
    await page.waitForLoadState('networkidle');
    expect.soft(await appearanceProblems(page, path.replace(/[\w-]{22}/, 'id')), path).toEqual([]);
  }
  const stored = await page.evaluate(
    async () => localStorage.length + sessionStorage.length + (await indexedDB.databases()).length,
  );
  expect(stored).toBe(0);
}

test('031 FR-018, FR-019: übrige Seiten einer Vertrauensperson, Druck einer früheren Version', async ({
  page,
}) => {
  test.setTimeout(180_000);
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.121');
  const id = await createFarmMandate(page, 'Hof Übersicht');
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    householdContents: '50000.00',
  });
  await closeVersion(page, id);
  const other = await createMandate(page, 'Hof Fehlanlage');
  await page.route('**/api/legacy-import/status', (route) =>
    route.fulfill({ json: { enabled: true } }),
  );
  await checkOtherPages(page, [
    ['/mandate/neu', 'Neues Mandat'],
    ['/mandate/uebernahme', /Altsystem/],
    [`/mandate/${id}`, /Mandat/],
    [`/mandate/${id}/bearbeiten`, /Mandat/],
    [`/mandate/${id}/version/1`, 'Version 1 des Versicherungsscheins'],
    ['/entwuerfe', 'Meine Entwürfe'],
    ['/einstellungen', 'Einstellungen'],
    ['/konto', 'Zugang verwalten'],
  ]);

  // A question that is not redesigned yet works as before.
  await page.goto(`/mandate/${other}`);
  await page.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
  const question = page.getByRole('alertdialog');
  await expect(question).toBeVisible();
  await question.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(question).toHaveCount(0);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

  // In print an earlier version keeps content, order and the plain look of the browser (FR-017).
  await page.goto(`/mandate/${id}/version/1`);
  await expect(page.getByText('Hof Übersicht').first()).toBeVisible();
  /**
   * Reads headings and terms from top to bottom.
   *
   * @returns their texts
   */
  const read = (): Promise<string[]> => page.locator('main :is(h1, h2, h3, dt)').allTextContents();
  const order = await read();
  await page.emulateMedia({ media: 'print' });
  expect(await read()).toEqual(order);
  await expect(page.locator('.position-search')).toBeHidden();
  const printed = await page.evaluate(() => {
    /**
     * Reads the look of an element.
     *
     * @param selector the element
     * @returns the values in use
     */
    const style = (selector: string): CSSStyleDeclaration =>
      getComputedStyle(document.querySelector(selector) ?? document.body);
    return {
      ground: style('html').backgroundColor,
      ink: style('body').color,
      margin: style('body').margin,
      width: style('main').maxWidth,
      padding: style('main').padding,
      term: style('main dt').fontWeight,
      value: style('main dd').marginLeft,
    };
  });
  expect(printed).toEqual({
    ground: 'rgba(0, 0, 0, 0)',
    ink: 'rgb(0, 0, 0)',
    margin: '8px',
    width: 'none',
    padding: '0px',
    term: '400',
    value: '40px',
  });
  expect(breaches).toEqual([]);
});

test('031 FR-018, FR-019: Seiten von Verwaltung, Export und Beitragseinzug', async ({
  browser,
  page,
}) => {
  test.setTimeout(180_000);
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2eadmin.23', 'Freigaben');
  await checkOtherPages(page, [
    ['/verwaltung/freigaben', 'Freigaben'],
    ['/verwaltung/einladungen', 'Einladungscodes'],
    ['/verwaltung/konten', 'Konten und Rollen'],
    ['/verwaltung/aufbewahrung', 'Aufbewahrung'],
    ['/verwaltung/organisation', 'Organisation'],
    ['/verwaltung/steuersaetze', 'Umsatzsteuersätze'],
    ['/verwaltung/pruefgrenzen', 'Prüfgrenzen'],
    ['/verwaltung/einzelstuecke', 'Einzelstücke'],
    ['/verwaltung/beitragseinzug', 'Beitragseinzug'],
  ]);

  const exporter = await (await browser.newContext()).newPage();
  const exporterBreaches = await watchProtection(exporter);
  await loggedInAs(exporter, 'e2eexport.07');
  await checkOtherPages(exporter, [['/export', 'Export']]);
  // The role „Lastschrift“ only in the browser, with an invented answer.
  await exporter.route('**/api/auth/session', (route) =>
    route.fulfill({
      json: { step: 'AUTHENTICATED', username: 'e2eexport.07', roles: ['DIRECT_DEBIT'] },
    }),
  );
  await exporter.route('**/api/contribution', (route) => route.fulfill({ json: OVERVIEW }));
  await checkOtherPages(exporter, [['/beitragseinzug', 'Beitragseinzug']]);
  expect([...breaches, ...exporterBreaches]).toEqual([]);
});
