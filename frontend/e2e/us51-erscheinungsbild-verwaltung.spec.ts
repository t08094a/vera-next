/**
 * End-to-end tests of the third step of 031 (tasks.md T062, US3): the navigation of the
 * administration beside or above the content, its open actions, and the pages „Organisation“,
 * „Freigaben“, „Einladungscodes“, „Konten und Rollen“ and „Aufbewahrung“ with their dialogs.
 *
 * Uses the seeded administrator `e2eadmin.22`. The states come from invented answers of the server
 * ({@link showStates}), so nothing is changed; what the actions do is covered by us8 to us19 and us41.
 */
import { chromium, expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection, wholePage } from './support/appearance';
import { walk } from './support/keyboard';
import { loggedInAs } from './support/session';

/** The administrator. */
const ADMINISTRATOR = 'e2eadmin.22';

/** Names of all pages in the navigation, in their order. */
const PAGES = [
  'Organisation',
  'Freigaben',
  'Einladungscodes',
  'Konten und Rollen',
  'Aufbewahrung',
  'Umsatzsteuersätze',
  'Prüfgrenzen',
  'Einzelstücke',
  'Beitragseinzug',
] as const;

/** Addresses of the pages of this step. */
const PATHS = [
  '/verwaltung/organisation',
  '/verwaltung/freigaben',
  '/verwaltung/einladungen',
  '/verwaltung/konten',
  '/verwaltung/aufbewahrung',
] as const;

/** Smallest distance between a final action and „Abbrechen“ (FR-012), in pixels. */
const DISTANCE = 24;

/** An invented logo. */
const LOGO =
  '<svg xmlns="http://www.w3.org/2000/svg" width="300" height="120" viewBox="0 0 300 120"><rect width="300" height="120" fill="#446688"/></svg>';

/** A long note of an invented person, so tables get wide and long words break. */
const NOTE = 'Vertretung Gemeinschaftspraxis Musterstadt-Obermusterhausen';

/** Answers to the addresses below `/api/admin`, with every kind of open action. */
const STATES: Readonly<Record<string, unknown>> = {
  retention: {
    holds: [
      {
        id: 'INSTANCE',
        scope: 'INSTANCE',
        reasonKind: 'TAX_AUDIT',
        note: NOTE,
        setBy: 'admin.muster',
        setAt: '2041-01-15T09:00:00Z',
      },
      {
        id: 'M-12345',
        scope: 'MANDATE',
        mandateNumber: 12345,
        reasonKind: 'CLAIM',
        note: 'Rechtsstreit',
        setBy: 'admin.muster',
        setAt: '2041-01-15T09:00:00Z',
        liftRequestedBy: 'admin.muster',
        liftRequestedAt: '2041-02-01T09:00:00Z',
        liftEffectiveAt: '2041-02-08T09:00:00Z',
      },
    ],
    approval: {
      id: 'lauf',
      createdAt: '2041-02-01T09:00:00Z',
      firstRun: true,
      status: 'PENDING',
      counts: { mandates: 12, reduce: 5, restrict: 2, erase: 4, eraseResidue: 1 },
    },
    restore: { startedAt: '2041-02-01T09:00:00Z' },
  },
  'pending-accounts': [
    {
      id: 'wartend',
      username: 'vp-abcdefgh',
      registeredAt: '2041-01-15T09:00:00Z',
      decisionDeadline: '2041-02-14T09:00:00Z',
      invitationNote: NOTE,
    },
  ],
  invitations: [
    {
      id: 'code',
      note: NOTE,
      createdAt: '2041-01-15T09:00:00Z',
      expiresAt: '2041-01-29T09:00:00Z',
      createdBy: 'admin.muster',
    },
  ],
  accounts: [
    {
      id: 'eigenes',
      username: ADMINISTRATOR,
      roles: ['ADMINISTRATOR'],
      status: 'ACTIVE',
      locked: false,
    },
    {
      id: 'aktiv',
      username: 'vp-abcdefgh',
      roles: ['TRUSTED_PERSON'],
      status: 'ACTIVE',
      locked: false,
      contactName: 'Erika Mustermann-Beispielhausen',
      contactPhone: '089 1234567',
    },
    {
      id: 'gesperrt',
      username: 'vp-gesperrt',
      roles: ['TRUSTED_PERSON'],
      status: 'ACTIVE',
      locked: true,
      lockedAt: '2041-01-15T09:00:00Z',
      lockedBy: 'admin.muster',
      lockNote: 'Gerät verloren',
    },
    {
      id: 'ruecksetzen',
      username: 'vp-ruecksetzen',
      roles: ['TRUSTED_PERSON', 'EXPORT'],
      status: 'RESET_PENDING',
      locked: false,
      resetCodeExpiresAt: '2099-01-15T09:00:00Z',
    },
  ],
  'bank-directory/notices': {
    notices: [
      {
        id: 'geaendert',
        kind: 'CHANGED',
        createdAt: '2041-03-01T04:30:00Z',
        lastOccurredAt: '2041-03-01T04:30:00Z',
        occurrences: 1,
        reason: null,
        validFrom: '2041-03-08',
        validUntil: '2041-06-06',
        changedCount: 22,
        changes: [
          { bankCode: '10000000', field: 'NAME', before: 'Musterbank', after: 'Musterbank Nord' },
          { bankCode: '10000001', field: 'BIC', before: '', after: 'MUSTDEFFXXX' },
        ],
      },
    ],
  },
  'organisation/logos': {
    program: { version: 0 },
    certificate: {
      type: 'SVG',
      width: 300,
      height: 120,
      bytes: 160,
      sha256: 'muster',
      version: 1,
      lastChangedAt: '2041-01-15T09:00:00Z',
      lastChangedBy: 'admin.muster',
    },
    settings: { maxBytes: 1048576, version: 0 },
  },
  'organisation/logos/program/check': { type: 'SVG', width: 300, height: 120, bytes: 160 },
  'organisation/logos/certificate/check': { type: 'SVG', width: 300, height: 120, bytes: 160 },
};

/**
 * Shows the pages in the states of {@link STATES} and with a valid renewed login, which only
 * unlocks the buttons; the server still asks for a real one.
 *
 * @param page the page
 */
async function showStates(page: Page): Promise<void> {
  await page.route('**/api/auth/session', async (route) => {
    const response = await route.fetch();
    const session = (await response.json()) as object;
    await route.fulfill({
      response,
      json: { ...session, reauthenticatedUntil: '2099-01-01T10:00:00Z' },
    });
  });
  for (const [path, json] of Object.entries(STATES)) {
    await page.route(`**/api/admin/${path}`, (route) => route.fulfill({ json }));
  }
  await page.route('**/api/admin/organisation/logos/certificate?v=muster', (route) =>
    route.fulfill({ contentType: 'image/svg+xml', body: LOGO }),
  );
  await page.route('**/api/admin/organisation', async (route) => {
    const response = await route.fetch();
    const organisation = (await response.json()) as object;
    await route.fulfill({ response, json: { ...organisation, reviewPending: true } });
  });
}

/**
 * Opens a page of the administration and waits for its content.
 *
 * @param page the page
 * @param path the address
 */
async function open(page: Page, path: string): Promise<void> {
  await page.goto(path);
  await expect(page.locator('h1')).toBeVisible();
  await expect(page.getByRole('note').first()).toBeVisible();
  await expect(page.locator('main [aria-busy="true"]')).toHaveCount(0);
}

/**
 * The surface of the screen an element takes.
 *
 * @param element the element
 * @returns its edges
 */
async function edges(
  element: Locator,
): Promise<{ left: number; right: number; top: number; bottom: number }> {
  return element.evaluate((shown) => {
    const { left, right, top, bottom } = shown.getBoundingClientRect();
    return { left, right, top, bottom };
  });
}

/**
 * What of a button is recognisable without colour: the width of its edge and its sign.
 *
 * @param button the button
 * @returns both as text
 */
async function shape(button: Locator): Promise<string> {
  return button.evaluate((element) => {
    const sign = getComputedStyle(element, '::before').content;
    return `${getComputedStyle(element).borderTopWidth} ${sign}`;
  });
}

test.describe.serial('Verwaltung', () => {
  /** The login of the administrator, which works only once with the start password. */
  let login: Awaited<ReturnType<ReturnType<Page['context']>['storageState']>>;

  test.beforeAll(async ({ browser }) => {
    const page = await browser.newPage();
    await loggedInAs(page, ADMINISTRATOR, 'Freigaben');
    login = await page.context().storageState();
    await page.close();
  });

  test.beforeEach(async ({ context, page }) => {
    await context.addCookies(login.cookies);
    await showStates(page);
  });

  test('US3-1, US3-2: Navigation neben oder über dem Inhalt, aktuelle Seite hervorgehoben', async ({
    page,
  }) => {
    test.slow();
    const navigation = page.getByRole('navigation', { name: 'Verwaltung' });
    const heading = page.locator('h1');
    await page.setViewportSize({ width: 1280, height: 900 });
    await open(page, '/verwaltung/organisation');
    for (const [width, beside] of [
      [1280, true],
      [1024, true],
      [1023, false],
      [320, false],
    ] as const) {
      await page.setViewportSize({ width, height: 900 });
      await expect(navigation.getByRole('link')).toHaveCount(PAGES.length);
      const [menu, content] = [await edges(navigation), await edges(heading)];
      if (beside) {
        expect(menu.right - menu.left).toBe(256);
        expect(content.left).toBeGreaterThanOrEqual(menu.right + 16);
        expect(menu.top).toBeLessThan(content.top + 1);
      } else {
        expect(content.top).toBeGreaterThanOrEqual(menu.bottom);
        expect(Math.abs(content.left - menu.left)).toBeLessThanOrEqual(1);
      }
      for (const name of PAGES) {
        const link = navigation.getByRole('link', { name: new RegExp(`^${name}`) });
        await link.click();
        await expect(heading).toBeVisible();
        await expect(link).toHaveAttribute('aria-current', 'page');
        await expect(link).toHaveCSS('font-weight', '600');
        await expect(link).toHaveCSS('border-inline-start-width', '3px');
        const others = navigation.locator('a:not([aria-current])');
        await expect(others).toHaveCount(PAGES.length - 1);
        await expect(others.first()).toHaveCSS('font-weight', '400');
      }
    }
  });

  test('US3-3: offene Aktion mit Zeichen, Text bei Maus und Tastaturfokus', async ({ page }) => {
    const navigation = page.getByRole('navigation', { name: 'Verwaltung' });
    for (const width of [1280, 320]) {
      await page.setViewportSize({ width, height: 900 });
      await open(page, '/verwaltung/freigaben');
      for (const name of ['Organisation', 'Aufbewahrung']) {
        const entry = navigation.getByRole('link', { name: new RegExp(`^${name}`) });
        const text = entry.getByText('(Aktion erforderlich)');
        await expect(entry.getByText('!', { exact: true })).toBeVisible();
        await expect(text).toHaveCSS('opacity', '0');
        const before = await edges(navigation);
        await entry.hover();
        await expect(text).toHaveCSS('opacity', '1');
        await page.mouse.move(0, 0);
        await expect(text).toHaveCSS('opacity', '0');
        await page.keyboard.press('Tab');
        await entry.focus();
        await expect(text).toHaveCSS('opacity', '1');
        expect(await edges(navigation)).toEqual(before);
        await entry.blur();
      }
      await expect(
        navigation.getByRole('link', { name: 'Freigaben' }).getByText('!', { exact: true }),
      ).toHaveCount(0);
    }
  });

  test('SC-002, SC-003, SC-006, FR-008, FR-009: Seiten mit jedem Zustand', async ({ page }) => {
    test.setTimeout(180_000);
    const breaches = await watchProtection(page);
    for (const path of PATHS) {
      await open(page, path);
      expect.soft(await appearanceProblems(page, path)).toEqual([]);
      // At most one main action in each form, and notices differ from the text without colour.
      const primary = await page
        .locator('main form')
        .evaluateAll((forms) => forms.map((form) => form.querySelectorAll('.primary').length));
      expect.soft(Math.max(0, ...primary), `${path}: Hauptaktionen`).toBeLessThanOrEqual(1);
      const notices = await page
        .getByRole('note')
        .evaluateAll((notes) =>
          notes.filter((note) => getComputedStyle(note, '::before').content === 'none'),
        );
      expect.soft(notices, `${path}: Hinweis ohne Zeichen`).toHaveLength(0);
    }

    // The notices stand above the content, not in the narrow navigation.
    await page.setViewportSize({ width: 1280, height: 900 });
    await open(page, '/verwaltung/freigaben');
    const notice = await edges(page.getByRole('note').first());
    const navigation = await edges(page.getByRole('navigation', { name: 'Verwaltung' }));
    expect(notice.left).toBeGreaterThan(navigation.right);

    // Success and failure of an action differ without colour.
    await page.route('**/api/admin/invitations/*/revocation', (route) =>
      route.fulfill({ status: 204 }),
    );
    await open(page, '/verwaltung/einladungen');
    /** Revokes the code of {@link STATES}. */
    const revoke = async (): Promise<void> => {
      await page.getByRole('button', { name: 'Widerrufen' }).click();
      await page.getByRole('button', { name: 'Code widerrufen' }).click();
    };
    const message = page.getByRole('status');
    /**
     * The sign in front of the message.
     *
     * @returns the sign
     */
    const sign = async (): Promise<string> =>
      message.evaluate((element) => getComputedStyle(element, '::before').content);
    await revoke();
    await expect(message).toContainText('wurde widerrufen');
    expect(await sign()).toContain('✓');
    await page.route('**/api/admin/invitations/*/revocation', (route) =>
      route.fulfill({
        status: 409,
        contentType: 'application/problem+json',
        json: { code: 'NOT_OPEN' },
      }),
    );
    await revoke();
    await expect(message).toContainText('nicht mehr offen');
    expect(await sign()).toContain('✕');
    expect(breaches).toEqual([]);
  });

  test('US3, FR-012: endgültige und umkehrbare Bestätigungen, Logo ersetzen und entfernen', async ({
    page,
  }) => {
    test.setTimeout(300_000);
    const breaches = await watchProtection(page);
    const shapes = { primary: new Set<string>(), danger: new Set<string>() };

    /**
     * Opens a confirmation, checks it and cancels it.
     *
     * @param button the button that opens it
     * @param title the title
     * @param kind whether the confirmed action is final
     */
    const check = async (
      button: Locator,
      title: string,
      kind: 'primary' | 'danger',
    ): Promise<void> => {
      await button.click();
      const dialog = page.getByRole('alertdialog', { name: title });
      const cancel = dialog.getByRole('button', { name: 'Abbrechen' });
      await expect(cancel).toBeFocused();
      const confirm = dialog.locator('.dialog-actions > .primary, .dialog-actions > .danger');
      await expect(confirm).toHaveClass(kind);
      shapes[kind].add(await shape(confirm));
      expect.soft(await appearanceProblems(page, title)).toEqual([]);
      if (kind === 'danger') {
        const [first, second] = [await edges(cancel), await edges(confirm)];
        const distance = Math.max(second.left - first.right, second.top - first.bottom);
        expect(distance).toBeGreaterThanOrEqual(DISTANCE);
      }
      await page.keyboard.press('Enter');
      await expect(dialog).toHaveCount(0);
    };
    /**
     * A button in the row of a table.
     *
     * @param row a text of the row
     * @param name name of the button
     * @returns the button
     */
    const inRow = (row: string, name: string): Locator =>
      page.getByRole('row').filter({ hasText: row }).getByRole('button', { name, exact: true });

    await open(page, '/verwaltung/freigaben');
    await check(inRow('vp-abcdefgh', 'Freischalten'), 'Konto freischalten', 'primary');
    await check(inRow('vp-abcdefgh', 'Ablehnen'), 'Konto ablehnen', 'danger');
    await open(page, '/verwaltung/einladungen');
    await check(inRow(NOTE, 'Widerrufen'), 'Code widerrufen', 'primary');
    await open(page, '/verwaltung/konten');
    await check(inRow('vp-abcdefgh', 'Zurücksetzen'), 'Zurücksetzen', 'primary');
    await check(inRow('vp-gesperrt', 'Entsperren'), 'Konto entsperren', 'primary');
    await check(
      inRow('vp-ruecksetzen', 'Rücksetzcode widerrufen'),
      'Rücksetzcode widerrufen',
      'primary',
    );
    const roles = page.getByRole('row').filter({ hasText: 'vp-abcdefgh' });
    await roles.getByRole('checkbox', { name: 'Export' }).check();
    await check(inRow('vp-abcdefgh', 'Rollen ändern'), 'Rollen ändern', 'primary');
    await inRow('vp-abcdefgh', 'Sperren').click();
    await page.getByLabel('Grund', { exact: true }).fill('Gerät verloren');
    await expect(page.getByRole('button', { name: 'Weiter' })).toHaveClass('primary');
    await check(page.getByRole('button', { name: 'Weiter' }), 'Konto sperren', 'primary');
    await open(page, '/verwaltung/aufbewahrung');
    await check(
      page.getByRole('button', { name: 'Löschung freigeben' }),
      'Löschung freigeben',
      'danger',
    );
    await check(inRow('Ganze Instanz', 'Aufheben'), 'Löschsperre aufheben', 'primary');
    await check(
      inRow('Mandat 12345', 'Aufhebung zurücknehmen'),
      'Aufhebung zurücknehmen',
      'primary',
    );
    expect([shapes.primary.size, shapes.danger.size]).toEqual([1, 1]);
    expect([...shapes.primary]).not.toEqual([...shapes.danger]);

    // The first logo replaces nothing; the stored one gets lost.
    await open(page, '/verwaltung/organisation');
    for (const [title, kind] of [
      ['Logo für die Programmoberfläche', 'primary'],
      ['Logo für den Versicherungsschein', 'danger'],
    ] as const) {
      const panel = page.getByRole('group', { name: title });
      await panel.getByLabel(/^Datei auswählen/).setInputFiles({
        name: 'logo.svg',
        mimeType: 'image/svg+xml',
        buffer: Buffer.from(LOGO),
      });
      await expect(panel.getByText('noch nicht gespeichert')).toBeVisible();
      await expect(panel.getByRole('button', { name: 'Logo speichern' })).toHaveClass(kind);
      if (kind === 'danger') {
        await expect(panel.getByRole('button', { name: 'Logo entfernen' })).toHaveClass(kind);
      }
    }
    expect.soft(await appearanceProblems(page, 'Logo gewählt')).toEqual([]);
    expect(breaches).toEqual([]);
  });

  test('FR-013, US4-1, US4-5: Tastatur, doppelt so große Schrift und Kontrastmodus', async ({
    page,
    baseURL,
  }) => {
    test.setTimeout(180_000);
    for (const path of PATHS) {
      await open(page, path);
      const stops = await page
        .locator('main')
        .evaluate(
          (main) =>
            [
              ...main.querySelectorAll<HTMLElement>(
                'a[href], button:enabled, input:enabled, select, textarea, [tabindex="0"]',
              ),
            ].filter((element) => element.checkVisibility()).length,
        );
      await page.locator('main').getByRole('link').first().focus();
      const { problems, names } = await walk(page, 'Tab', stops - 1);
      expect.soft(problems, path).toEqual([]);
      expect(names.length).toBe(stops - 1);
    }

    const large = await chromium.launch({ args: ['--blink-settings=defaultFontSize=32'] });
    const zoomed = await large.newPage({
      ...(baseURL === undefined ? {} : { baseURL }),
      storageState: login,
      viewport: { width: 320, height: 800 },
    });
    await showStates(zoomed);
    await page.emulateMedia({ forcedColors: 'active' });
    for (const [view, name] of [
      [zoomed, 'Schrift 200 %'],
      [page, 'Kontrastmodus'],
    ] as const) {
      for (const path of PATHS) {
        await open(view, path);
        if (view === page) {
          const forced = await view.evaluate(() => matchMedia('(forced-colors: active)').matches);
          expect.soft(forced, `${path}: Kontrastmodus an`).toBe(true);
        }
        const wide = await view.evaluate(
          () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
        );
        expect.soft(wide, `${path}, ${name}: scrollt seitlich`).toBe(0);
        await test.info().attach(`${path}, ${name}`, {
          body: await wholePage(view),
          contentType: 'image/png',
        });
      }
    }
    await large.close();

    // What only a surface shows elsewhere has an edge here.
    const navigation = page.getByRole('navigation', { name: 'Verwaltung' });
    await expect(navigation.locator('[aria-current]')).toHaveCSS(
      'border-inline-start-width',
      '3px',
    );
    // A transparent edge would be visible here, and every entry would look like the current one.
    await expect(navigation.locator('a:not([aria-current])').first()).toHaveCSS(
      'border-inline-start-width',
      '0px',
    );
    await expect(navigation.locator('.action-mark').first()).toHaveCSS('border-top-width', '1px');
  });
});
