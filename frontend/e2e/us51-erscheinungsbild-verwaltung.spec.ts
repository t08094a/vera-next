/**
 * End-to-end tests of the third step of 031 (tasks.md T062 and T066, US3): the navigation of the
 * administration beside or above the content, its open actions, and all pages of the administration,
 * „Einstellungen“, „Zugang verwalten“, „Export“ and „Beitragseinzug“ with their dialogs and messages.
 *
 * Uses the seeded administrator `e2eadmin.22`; outside of the administration the browser is told
 * that this account has every role. The states come from invented answers of the server
 * ({@link showStates}), so nothing is changed; what the actions do is covered by us8 to us32 and us41.
 */
import { chromium, expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection, wholePage } from './support/appearance';
import { walk } from './support/keyboard';
import { loggedInAs } from './support/session';
import { CHECKED_CONTRIBUTION, CONTRIBUTION_PREVIEW, VALUE_STATES } from './support/valueStates';

/** The administrator. */
const ADMINISTRATOR = 'e2eadmin.22';

/** Names of all pages in the navigation, in their order. */
const PAGES = [
  'Organisation',
  'Freigaben',
  'Einladungscodes',
  'Konten und Rollen',
  'Übergaben bei Ausfall',
  'Aufbewahrung',
  'Umsatzsteuersätze',
  'Prüfgrenzen',
  'Einzelstücke',
  'Positionsvorlagen',
  'Aushändigung der Unterlagen',
  'Überprüfung der Summen',
  'Anlagen zum Antrag',
  'Sonderkündigung',
  'Häufige Fragen',
  'Beitragseinzug',
] as const;

/**
 * The pages of this step in parts of similar size: the address, and a text that is there once the
 * content has loaded.
 */
const PARTS = {
  'Organisation und Zugänge': {
    '/verwaltung/organisation': 'Logo für den Versicherungsschein',
    '/verwaltung/freigaben': 'vp-abcdefgh',
    '/verwaltung/einladungen': 'Widerrufen',
    '/verwaltung/konten': 'vp-gesperrt',
    '/verwaltung/aufbewahrung': 'Löschung freigeben',
  },
  'Werte der Verwaltung': {
    '/verwaltung/steuersaetze': 'Umsatzsteuersätze speichern',
    '/verwaltung/pruefgrenzen': 'Verlauf der Referenzpreise',
    '/verwaltung/einzelstuecke': 'Regeln speichern',
    '/verwaltung/positionsvorlagen': 'Melkroboter',
    '/verwaltung/aushaendigung': 'Regeln speichern',
    '/verwaltung/ueberpruefung': 'Regeln speichern',
    '/verwaltung/anlagen': 'Text eingeben',
    '/verwaltung/sonderkuendigung': 'Regeln speichern',
    '/verwaltung/haeufige-fragen': 'Fragen speichern',
    '/verwaltung/beitragseinzug': 'Einstellungen speichern',
  },
  'Eigene Angaben, Export und Beitragseinzug': {
    '/einstellungen': 'Ältere Einträge anzeigen',
    '/konto': 'Alle anderen Sitzungen beenden',
    '/export': 'Herunterladen',
    '/beitragseinzug': 'Vorschau anzeigen',
  },
} as const;

/** The text of each page that tells that its content has loaded. */
const LOADED: Readonly<Record<string, string>> = Object.fromEntries(
  Object.values(PARTS).flatMap((pages) => Object.entries(pages)),
);

/** Smallest distance between a final action and „Abbrechen“ (FR-012), in pixels. */
const DISTANCE = 24;

/** An invented logo. */
const LOGO =
  '<svg xmlns="http://www.w3.org/2000/svg" width="300" height="120" viewBox="0 0 300 120"><rect width="300" height="120" fill="#446688"/></svg>';

/** A long note of an invented person, so tables get wide and long words break. */
const NOTE = 'Vertretung Gemeinschaftspraxis Musterstadt-Obermusterhausen';

/** The sign in front of each kind of message. */
const SIGNS = { success: '✓', failure: '✕', warning: '⚠' } as const;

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
  'position-templates': {
    templates: [
      {
        id: 'vorlage',
        insuredSum: 'deadStock',
        group: 'CATTLE_STABLE',
        title: 'Melkroboter mit Reinigungsautomat und Milchmengenmessung',
        kind: 'MACHINE',
        machineType: 'INDOOR_AND_INSTALLATIONS',
        measureUnit: 'KILOWATT',
        active: true,
        version: 1,
        updatedAt: '2041-01-15T09:00:00Z',
      },
    ],
    legacyListComplete: false,
  },
  'position-templates/history': [
    {
      occurredAt: '2041-01-15T09:00:00Z',
      userName: 'admin.muster',
      action: 'CHANGED',
      title: 'Melkroboter mit Reinigungsautomat und Milchmengenmessung',
      changes: [{ field: 'title', before: 'Melkanlage', after: 'Melkroboter' }],
    },
  ],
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
 * Shows the pages in the states of {@link STATES} and {@link VALUE_STATES}. The browser sees a valid
 * renewed login and outside of the administration every role, which only unlocks pages and buttons;
 * the server still asks for real ones.
 *
 * @param page the page
 * @param reauthenticatedUntil end of the renewed login, or null for none
 */
async function showStates(
  page: Page,
  reauthenticatedUntil: string | null = '2099-01-01T10:00:00Z',
): Promise<void> {
  await page.route('**/api/auth/session', async (route) => {
    const response = await route.fetch();
    const session = (await response.json()) as { roles: string[] };
    const roles = new URL(page.url()).pathname.startsWith('/verwaltung')
      ? session.roles
      : ['ADMINISTRATOR', 'TRUSTED_PERSON', 'EXPORT', 'DIRECT_DEBIT'];
    await route.fulfill({ response, json: { ...session, roles, reauthenticatedUntil } });
  });
  for (const [path, json] of Object.entries(STATES)) {
    await page.route(`**/api/admin/${path}`, (route) => route.fulfill({ json }));
  }
  for (const [path, json] of Object.entries(VALUE_STATES)) {
    await page.route(`**/api/${path}`, (route) => route.fulfill({ json }));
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
 * Answers requests that change something; reading still shows the states.
 *
 * @param page the page
 * @param path the address below `/api`
 * @param status the status
 * @param json the body, if any
 */
async function answer(page: Page, path: string, status: number, json?: object): Promise<void> {
  await page.route(`**/api/${path}`, (route) =>
    route.request().method() === 'GET'
      ? route.fallback()
      : route.fulfill({
          status,
          contentType: status < 400 ? 'application/json' : 'application/problem+json',
          ...(json === undefined ? {} : { json }),
        }),
  );
}

/**
 * Opens a page and waits for its content.
 *
 * @param page the page
 * @param path the address
 */
async function open(page: Page, path: string): Promise<void> {
  await page.goto(path);
  await expect(page.locator('h1')).toBeVisible();
  await expect(
    page
      .locator('main')
      .getByText(LOADED[path] ?? '')
      .first(),
  ).toBeVisible();
  if (path.startsWith('/verwaltung')) {
    await expect(page.getByRole('note').first()).toBeVisible();
  }
  await expect(page.locator('main [aria-busy="true"]')).toHaveCount(0);
}

/**
 * What of the rules for forms, messages and tables the page breaks (FR-008 to FR-010).
 *
 * @param page the page
 * @returns the breaches
 */
async function ruleBreaches(page: Page): Promise<string[]> {
  return page.locator('main').evaluate((main) => {
    const found: string[] = [];
    // The recovery code of the renewed login stands beside the main action, not below its own.
    for (const form of main.querySelectorAll('form:not(section:has(> .primary) > form)')) {
      const count = form.querySelectorAll('.primary').length;
      if (count !== 1) {
        found.push(`Formular mit ${String(count)} Hauptaktionen`);
      }
    }
    // Buttons in a folded part have a size, but no place on the page.
    const buttons = [...main.querySelectorAll('button')]
      .filter((button) => button.checkVisibility())
      .map((button) => ({ name: button.textContent, box: button.getBoundingClientRect() }));
    for (const [index, { name, box }] of buttons.entries()) {
      const next = buttons[index + 1];
      if (next !== undefined && box.height > 0 && next.box.height > 0) {
        const [beside, below] = [next.box.left - box.right, next.box.top - box.bottom];
        if (beside < 8 && below < 8) {
          found.push(`Kein Abstand zwischen „${name}“ und „${next.name}“`);
        }
      }
    }
    // The size of a list is no message (design.md: status without a class), so it needs no sign.
    const size = /^(\d+ von \d+ Vorlagen|Der Katalog ist noch leer\.)$/;
    for (const message of main.querySelectorAll('[role="note"], [role="alert"], [role="status"]')) {
      if (
        message.textContent !== '' &&
        !size.test(message.textContent) &&
        getComputedStyle(message, '::before').content === 'none'
      ) {
        found.push(`Meldung ohne Zeichen: ${message.textContent}`);
      }
    }
    const fields = main.querySelectorAll<HTMLInputElement | HTMLSelectElement>(
      'input:not([type="checkbox"], [type="radio"], [hidden]), select',
    );
    for (const field of fields) {
      const label = field.labels?.[0];
      if (
        label !== undefined &&
        !label.contains(field) &&
        label.getBoundingClientRect().bottom > field.getBoundingClientRect().top
      ) {
        found.push(`Beschriftung nicht über dem Feld: ${label.textContent}`);
      }
    }
    for (const cell of main.querySelectorAll('td')) {
      if (/^(\d{1,4}|\d{1,3}(\.\d{3})+)(,\d\d)?( €)?$/.test(cell.textContent)) {
        const table = cell.closest('table');
        const head = table?.querySelectorAll('thead th')[cell.cellIndex];
        for (const part of [cell, head]) {
          if (part !== undefined && getComputedStyle(part).textAlign !== 'end') {
            found.push(`Betrag nicht rechtsbündig: ${part.textContent}`);
          }
        }
      }
    }
    return found;
  });
}

/**
 * Checks that each marked field has its reason below it (FR-009).
 *
 * @param page the page
 * @param count the number of marked fields
 */
async function expectReasons(page: Page, count: number): Promise<void> {
  const fields = page.locator('main [aria-invalid="true"]');
  await expect(fields).toHaveCount(count);
  for (const field of await fields.all()) {
    const id = (await field.getAttribute('aria-describedby'))?.split(' ').at(-1) ?? '';
    const reason = page.locator(`[id="${id}"]`);
    await expect(reason).toHaveClass('field-error');
    const [input, text] = [await edges(field), await edges(reason)];
    expect(text.top).toBeGreaterThanOrEqual(input.bottom);
    expect(text.top - input.bottom).toBeLessThanOrEqual(80);
  }
}

/**
 * Checks that a message shows its kind without colour.
 *
 * @param message the message
 * @param kind the kind
 */
async function expectSign(message: Locator, kind: keyof typeof SIGNS): Promise<void> {
  const sign = await message.evaluate((shown) => getComputedStyle(shown, '::before').content);
  expect(sign).toContain(SIGNS[kind]);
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

  // A page may load a state again while the test ends; its handler must not fail the finished test.
  test.afterEach(async ({ page }) => {
    await page.unrouteAll({ behavior: 'ignoreErrors' });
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

  for (const [part, pages] of Object.entries(PARTS)) {
    test(`SC-002, SC-003, SC-006, FR-008 bis FR-010: ${part} mit jedem Zustand`, async ({
      page,
    }) => {
      test.slow();
      const breaches = await watchProtection(page);
      for (const path of Object.keys(pages)) {
        await open(page, path);
        expect.soft(await appearanceProblems(page, path)).toEqual([]);
        expect.soft(await ruleBreaches(page), path).toEqual([]);
      }
      expect(breaches).toEqual([]);
    });
  }

  test('US3-2, FR-009: Hinweise über dem Inhalt, Erfolg und Misserfolg ohne Farbe', async ({
    page,
  }) => {
    const breaches = await watchProtection(page);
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
    await revoke();
    await expect(message).toContainText('wurde widerrufen');
    await expectSign(message, 'success');
    await page.route('**/api/admin/invitations/*/revocation', (route) =>
      route.fulfill({
        status: 409,
        contentType: 'application/problem+json',
        json: { code: 'NOT_OPEN' },
      }),
    );
    await revoke();
    await expect(message).toContainText('nicht mehr offen');
    await expectSign(message, 'failure');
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

  test('FR-009: Werte der Verwaltung mit abgewiesenen Angaben und Warnung', async ({ page }) => {
    test.slow();
    const breaches = await watchProtection(page);
    for (const [path, address, button, fields] of [
      [
        '/verwaltung/steuersaetze',
        'admin/organisation/vat-rates',
        'Umsatzsteuersätze speichern',
        [
          ['kinds[0].periods[1].validFrom', 'OVERLAP'],
          ['kinds[1].label', 'DUPLICATE'],
        ],
      ],
      [
        '/verwaltung/pruefgrenzen',
        'admin/organisation/sum-limits',
        'Prüfgrenzen speichern',
        [['clearanceMaxPercent', 'OUT_OF_RANGE']],
      ],
      [
        '/verwaltung/einzelstuecke',
        'admin/organisation/single-item-rules',
        'Regeln speichern',
        [['periods[0].floor', 'FLOOR_ABOVE_LIMIT']],
      ],
      [
        '/verwaltung/aushaendigung',
        'admin/organisation/handover-rules',
        'Regeln speichern',
        [['periods[0].days', 'OUT_OF_RANGE']],
      ],
      [
        '/verwaltung/ueberpruefung',
        'admin/organisation/review-rules',
        'Regeln speichern',
        [
          ['periods[0].years', 'OUT_OF_RANGE'],
          ['periods[1].harvestDeviationPercent', 'OUT_OF_RANGE'],
        ],
      ],
      [
        '/verwaltung/sonderkuendigung',
        'admin/organisation/acquirer-termination-rules',
        'Regeln speichern',
        [['periods[0].months', 'OUT_OF_RANGE']],
      ],
      [
        '/verwaltung/haeufige-fragen',
        'admin/organisation/faq',
        'Fragen speichern',
        [
          ['entries[0].question', 'TOO_SHORT'],
          ['entries[2].answer', 'REQUIRED'],
        ],
      ],
      [
        '/verwaltung/beitragseinzug',
        'admin/contribution/settings',
        'Einstellungen speichern',
        [
          ['creditor.id', 'INVALID'],
          ['reductionCutoffs[1].day', 'INVALID'],
        ],
      ],
    ] as const) {
      await open(page, path);
      await answer(page, address, 422, {
        code: 'VALIDATION_FAILED',
        errors: fields.map(([field, code]) => ({ field, code })),
      });
      const save = page.getByRole('button', { name: button });
      await expect(save).toHaveClass('primary');
      await save.click();
      await expect(page.getByRole('status')).toHaveText(/^Bitte die .* prüfen\.$/);
      await expectSign(page.getByRole('status'), 'failure');
      await expectReasons(page, fields.length);
      expect.soft(await appearanceProblems(page, `${path} abgewiesen`)).toEqual([]);
      expect.soft(await ruleBreaches(page), path).toEqual([]);
    }

    // A file exists for the year whose cutoff changes: warning, and saving only after a confirmation.
    await answer(page, 'admin/contribution/settings', 409, { code: 'CUTOFF_CHANGE_NOT_CONFIRMED' });
    const save = page.getByRole('button', { name: 'Einstellungen speichern' });
    await save.click();
    const warning = page.getByRole('alert').filter({ hasText: 'gibt es schon eine Datei' });
    await expectSign(warning, 'warning');
    await expect(save).toBeDisabled();
    expect.soft(await appearanceProblems(page, 'Warnung zum Stichtag')).toEqual([]);
    await warning.getByRole('checkbox').check();
    await expect(save).toBeEnabled();
    expect(breaches).toEqual([]);
  });

  test('FR-009, FR-012: Einstellungen, Zugang verwalten und erneute Anmeldung', async ({
    page,
  }) => {
    test.slow();
    const breaches = await watchProtection(page);
    const status = page.locator('main').locator('.success, .failure');
    await open(page, '/einstellungen');
    await expectSign(page.locator('main .warning'), 'warning');
    await answer(page, 'trusted-person/details', 422, {
      code: 'VALIDATION_FAILED',
      errors: [
        { field: 'name', code: 'REQUIRED' },
        { field: 'bankAccount.iban', code: 'INVALID_CHECKSUM' },
      ],
    });
    await page.getByRole('button', { name: 'Speichern' }).click();
    await expectReasons(page, 2);
    await expectSign(status, 'failure');
    expect.soft(await appearanceProblems(page, 'Einstellungen abgewiesen')).toEqual([]);

    await open(page, '/konto');
    const main = page.getByRole('button', { name: 'Passwort ändern' });
    const [removal, renewal] = [
      page.getByRole('button', { name: 'Entfernen' }).first(),
      page.getByRole('button', { name: 'Neue Ersatzcodes erzeugen' }),
    ];
    expect(await shape(removal)).toBe(await shape(renewal));
    expect(await shape(removal)).not.toBe(await shape(main));
    /** Fills in both passwords and sends them. */
    const change = async (): Promise<void> => {
      await page.getByLabel('Aktuelles Passwort').fill('ein altes Passwort');
      await page.getByLabel('Neues Passwort').fill('ein neues langes Passwort');
      await main.click();
    };
    await answer(page, 'account/password', 422, {
      code: 'VALIDATION_FAILED',
      errors: [{ field: 'currentPassword', code: 'WRONG_PASSWORD' }],
    });
    await change();
    await expectReasons(page, 1);
    expect.soft(await appearanceProblems(page, 'Passwort abgewiesen')).toEqual([]);
    await answer(page, 'account/password', 204);
    await change();
    await expect(status).toHaveText('Das Passwort wurde geändert.');
    await expectSign(status, 'success');
    expect.soft(await appearanceProblems(page, 'Passwort geändert')).toEqual([]);
    await answer(page, 'account/recovery-codes', 200, {
      recoveryCodes: Array.from({ length: 10 }, (_, i) => `ABCDEFGHIJKLMNOPQRSTUVWXY${String(i)}`),
    });
    await renewal.click();
    await expect(page.locator('.recovery-codes > li')).toHaveCount(10);
    expect.soft(await appearanceProblems(page, 'Neue Ersatzcodes')).toEqual([]);

    // Without a renewed login each step has one main action on a surface of its own.
    await page.unrouteAll();
    await showStates(page, null);
    await answer(page, 'account/reauthentication', 200, { step: 'AUTHENTICATED' });
    await open(page, '/konto');
    const section = page.getByRole('region', { name: 'Erneut anmelden' });
    await expect(section).toHaveCSS('border-top-width', '1px');
    await expect(section.getByRole('button', { name: 'Weiter' })).toHaveClass('primary');
    await expect(main).toBeDisabled();
    expect.soft(await appearanceProblems(page, 'Erneut anmelden: Passwort')).toEqual([]);
    await section.getByLabel('Passwort').fill('ein eigenes Passwort');
    await section.getByRole('button', { name: 'Weiter' }).click();
    await expect(section.locator('.primary')).toHaveText('Mit Passkey bestätigen');
    expect.soft(await appearanceProblems(page, 'Erneut anmelden: Passkey')).toEqual([]);
    expect(breaches).toEqual([]);
  });

  test('FR-009, FR-010: Export mit Passwort, Beitragseinzug mit Vorschau', async ({ page }) => {
    test.slow();
    const breaches = await watchProtection(page);
    await open(page, '/export');
    await page.getByRole('radio', { name: 'Mandate einer Vertrauensperson' }).check();
    await expect(page.getByLabel('Vertrauensperson', { exact: true })).toBeVisible();
    expect.soft(await ruleBreaches(page), 'Export: Vertrauensperson').toEqual([]);
    await page.getByRole('radio', { name: 'Zeitraum' }).check();
    expect.soft(await appearanceProblems(page, 'Export: Zeitraum')).toEqual([]);
    expect.soft(await ruleBreaches(page), 'Export: Zeitraum').toEqual([]);
    await page.getByRole('radio', { name: 'Vollexport für einen Systemwechsel' }).check();
    const create = page.getByRole('button', { name: 'Export erzeugen' });
    await create.click();
    await expectReasons(page, 1);
    expect.soft(await appearanceProblems(page, 'Export: Zweck fehlt')).toEqual([]);
    await page.getByRole('checkbox').check();
    await expect(page.locator('main [aria-invalid="true"]')).toHaveCount(0);
    await answer(page, 'exports', 202, {
      export: { id: 'neu', kind: 'FULL', scope: { type: 'ALL' }, status: 'RUNNING' },
      password: 'ABCD2345EFGH6789JKLMNPQR',
    });
    await create.click();
    const password = page.getByRole('alert').filter({ hasText: 'ABCD 2345' });
    await expectSign(password, 'warning');
    expect.soft(await appearanceProblems(page, 'Export: Passwort')).toEqual([]);

    await page.route('**/api/contribution', (route) =>
      route.fulfill({ json: CHECKED_CONTRIBUTION }),
    );
    await answer(page, 'contribution/preview', 200, CONTRIBUTION_PREVIEW);
    await open(page, '/beitragseinzug');
    await page.getByRole('radio', { name: 'Bestimmter Tag' }).check();
    for (const missing of ['keine Version', 'kein Prämiensatz', 'kein Stichtag']) {
      await expectSign(page.locator('main .warning', { hasText: missing }), 'warning');
    }
    expect.soft(await appearanceProblems(page, 'Beitragseinzug: Angaben fehlen')).toEqual([]);
    await page.getByRole('radio', { name: /^Heute/ }).check();
    await page.getByRole('button', { name: 'Vorschau anzeigen' }).click();
    const preview = page.getByRole('region', { name: 'Vorschau' });
    await expectSign(preview.locator('.warning'), 'warning');
    const file = page.getByRole('button', { name: /^Datei für 2041/ });
    await expect(file).toHaveClass('primary');
    await expect(file).toBeDisabled();
    expect.soft(await appearanceProblems(page, 'Beitragseinzug: Vorschau')).toEqual([]);
    expect.soft(await ruleBreaches(page), 'Beitragseinzug: Vorschau').toEqual([]);
    await preview.getByRole('checkbox').check();
    await expect(file).toBeEnabled();
    expect(breaches).toEqual([]);
  });

  for (const [part, pages] of Object.entries(PARTS)) {
    const paths = Object.keys(pages);
    test(`FR-013, US4-1, US4-5: ${part} mit Tastatur, großer Schrift und Kontrastmodus`, async ({
      page,
      baseURL,
    }) => {
      test.slow();
      for (const path of paths) {
        await open(page, path);
        const stops = await page
          .locator('main')
          .evaluate(
            (main) =>
              [
                ...main.querySelectorAll<HTMLElement>(
                  'a[href], button:enabled, input:enabled, select, textarea, summary, [tabindex="0"]',
                ),
              ].filter((element) => element.checkVisibility()).length,
          );
        await page
          .locator('main')
          .locator('a[href], button:enabled, input:enabled')
          .first()
          .focus();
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
        for (const path of paths) {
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
    });
  }

  test('US4-5: Navigation im Kontrastmodus', async ({ page }) => {
    await page.emulateMedia({ forcedColors: 'active' });
    await open(page, '/verwaltung/freigaben');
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
