/**
 * End-to-end tests of the second step of 031 (tasks.md T038, T046): confirmations and short dialogs
 * of a mandate stand in a window above the locked page (US2 scenarios 3 to 5, FR-011, FR-012,
 * FR-025), the forms for positions, groups and buildings beside the mandate (US2 scenarios 6 and 7,
 * FR-020, FR-024), and the pages of a mandate themselves (T054, US2 scenarios 1 and 2, SC-002).
 *
 * Uses the seeded accounts `e2e.112` to `e2e.115` and `e2e.122` to `e2e.125`. What the actions do is covered by us5 and us7;
 * here nothing final is confirmed.
 */
import { chromium, expect, test, type Locator, type Page } from '@playwright/test';
import { appearanceProblems, watchProtection, wholePage } from './support/appearance';
import { OUTSIDE, walk } from './support/keyboard';
import { addWholeSumPositions, createFarmMandate } from './support/mandates';
import { closeVersion, createMandate, goBackAfterLogout, loggedInAs } from './support/session';

/** Smallest distance between a final action and „Abbrechen“ (FR-012), in pixels. */
const DISTANCE = 24;

/**
 * Checks a window right after opening: its beginning names what it is about, it does not scroll
 * sideways, and neither mouse nor keyboard reaches the page behind.
 *
 * @param page the page
 * @param dialog the window
 * @param beginning texts at the beginning, for example the name of the policyholder
 */
async function expectWindow(
  page: Page,
  dialog: Locator,
  beginning: readonly string[],
): Promise<void> {
  await expect(dialog.getByRole('heading', { level: 2 })).toBeInViewport({ ratio: 1 });
  for (const text of beginning) {
    await expect(dialog.getByText(text, { exact: true }).first()).toBeInViewport({ ratio: 1 });
  }
  expect(await dialog.evaluate((box) => box.scrollWidth - box.clientWidth)).toBe(0);
  const covered = await page.evaluate(() =>
    [0.02, 0.5, 0.98].every((part) =>
      [0.02, 0.5, 0.98].every((other) => {
        const hit = document.elementFromPoint(innerWidth * part, innerHeight * other);
        return hit?.closest('.modal-backdrop') !== null;
      }),
    ),
  );
  expect(covered).toBe(true);
}

/**
 * Walks through a window with the Tab key. After its last element the focus is in the toolbar of the
 * browser and then in the window again, but never on the page behind.
 *
 * @param page the page
 * @param dialog the window
 */
async function expectFocusStays(page: Page, dialog: Locator): Promise<void> {
  for (let step = 0; step < 8; step += 1) {
    await page.keyboard.press('Tab');
    const inside = await dialog.evaluate((box) => box.contains(document.activeElement));
    expect(inside || !(await page.evaluate(() => document.hasFocus()))).toBe(true);
  }
  await dialog.getByRole('button', { name: 'Abbrechen' }).focus();
}

/**
 * Measures the distance between two buttons, beside or below each other.
 *
 * @param first the one button
 * @param second the other button
 * @returns the larger one of the two gaps, in pixels
 */
async function gap(first: Locator, second: Locator): Promise<number> {
  const [a, b] = [await first.boundingBox(), await second.boundingBox()];
  if (a === null || b === null) {
    throw new Error('button not shown');
  }
  return Math.max(
    Math.max(a.x, b.x) - Math.min(a.x + a.width, b.x + b.width),
    Math.max(a.y, b.y) - Math.min(a.y + a.height, b.y + b.height),
  );
}

test('US2-3, US2-4: Rückfrage über der gesperrten Seite, endgültige Aktion deutlich abgesetzt', async ({
  page,
}) => {
  test.slow();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.112');
  const id = await createMandate(page, 'Hof Fenster');
  await page.goto(`/mandate/${id}`);
  const title = page.getByRole('heading', { name: /^Mandat \d{5} – / });
  await expect(title).toBeVisible();
  const number = /\d{5}/.exec((await title.textContent()) ?? '')?.[0] ?? '';
  const beginning = [number, 'Hof Fenster'];
  const open = page.getByRole('button', { name: 'Als Fehlanlage löschen' });
  const question = page.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
  const cancel = question.getByRole('button', { name: 'Abbrechen' });
  const final = question.getByRole('button', { name: 'Endgültig löschen' });

  for (const width of [320, 1280]) {
    await page.setViewportSize({ width, height: 700 });
    await open.click();
    await expect(cancel).toBeFocused();
    await expectWindow(page, question, beginning);
    expect(await gap(cancel, final)).toBeGreaterThanOrEqual(DISTANCE);
    const { sign, edge } = await final.evaluate((element) => ({
      sign: getComputedStyle(element, '::before').content,
      edge: getComputedStyle(element).borderTopWidth,
    }));
    expect(sign).not.toBe('none');
    expect(edge).toBe('2px');
    await expectFocusStays(page, question);

    // A click beside the window does nothing.
    await page.mouse.click(3, 3);
    await expect(question).toBeVisible();
    await page.keyboard.press('Escape');
    await expect(question).toHaveCount(0);
    await expect(open).toBeFocused();
    await expect(page.locator('[inert]')).toHaveCount(0);
  }

  await open.click();
  expect.soft(await appearanceProblems(page, 'Als Fehlanlage löschen')).toEqual([]);
  // Enter cancels, also on the button of the final action.
  await final.focus();
  await page.keyboard.press('Enter');
  await expect(question).toHaveCount(0);

  // Dialogs with a date begin at their heading; the question that follows returns to the page.
  const exclude = page.getByRole('button', { name: 'Ausschluss wegen Nichtzahlung' });
  await exclude.click();
  const date = page.getByRole('dialog', { name: 'Ausschluss wegen Nichtzahlung' });
  await expect(date.getByRole('heading')).toBeFocused();
  await expectWindow(page, date, beginning);
  expect.soft(await appearanceProblems(page, 'Ausschluss, Datum')).toEqual([]);
  await date.getByLabel('wirksam zum (laut Bescheid)').fill('2026-06-30');
  await date.getByRole('button', { name: 'Weiter' }).click();
  const exclusion = page.getByRole('alertdialog', { name: /^Ausschluss wegen Nichtzahlung zum/ });
  await expect(exclusion.getByRole('button', { name: 'Abbrechen' })).toBeFocused();
  await expectWindow(page, exclusion, beginning);
  await page.keyboard.press('Escape');
  await expect(exclusion).toHaveCount(0);
  await expect(exclude).toBeFocused();

  await page.getByRole('button', { name: 'Kündigen' }).click();
  const termination = page.getByRole('dialog', { name: 'Kündigung erfassen' });
  await expect(termination.getByRole('heading')).toBeFocused();
  await termination.getByLabel('Eingang der Kündigung').fill('2026-06-30');
  await expect(termination.getByText('31.12.2026')).toBeVisible();
  const record = termination.getByRole('button', { name: 'Kündigung erfassen' });
  await expect(record).toHaveClass('primary');
  expect.soft(await appearanceProblems(page, 'Kündigung erfassen')).toEqual([]);
  await expectFocusStays(page, termination);
  await termination.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(page.locator('[inert]')).toHaveCount(0);
  expect(breaches).toEqual([]);
});

test('US2-5: hoher Dialog lässt sich scrollen, auch bei doppelt so großer Schrift', async ({
  page,
  baseURL,
}) => {
  test.slow();
  await page.clock.install();
  await loggedInAs(page, 'e2e.113');
  const id = await createFarmMandate(page, 'Hof Langdialog');
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    livestock: '23800.00',
    householdContents: '50000.00',
  });

  const large = await chromium.launch({ args: ['--blink-settings=defaultFontSize=32'] });
  const zoomed = await large.newPage({
    ...(baseURL === undefined ? {} : { baseURL }),
    storageState: await page.context().storageState(),
    viewport: { width: 320, height: 800 },
  });
  await page.setViewportSize({ width: 320, height: 480 });
  for (const [view, name] of [
    [page, 'niedriges Fenster'],
    [zoomed, 'Schrift 200 %'],
  ] as const) {
    await view.goto(`/mandate/${id}`);
    await view.getByRole('button', { name: 'Version abschließen' }).click();
    const dialog = view.getByRole('dialog', { name: 'Version 1 abschließen' });
    await expect(dialog.getByRole('heading', { name: 'Version 1 abschließen' })).toBeFocused();
    await expectWindow(view, dialog, ['Hof Langdialog']);
    await test.info().attach(`Version abschließen, ${name}`, {
      body: await view.screenshot(),
      contentType: 'image/png',
    });
    const confirm = dialog.getByRole('button', { name: 'Abschließen' });
    await expect(confirm).not.toBeInViewport();
    await confirm.scrollIntoViewIfNeeded();
    await expect(confirm).toBeInViewport({ ratio: 1 });
    await dialog.getByRole('button', { name: 'Abbrechen' }).click();
    await expect(dialog).toHaveCount(0);

    // The focus on „Abbrechen“ far down does not push the title out of sight.
    await view.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
    const question = view.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
    await expect(question.getByRole('button', { name: 'Abbrechen' })).toBeFocused();
    await expectWindow(view, question, ['Hof Langdialog']);
    await view.keyboard.press('Escape');
  }
  await large.close();

  // The warning lies above the question and is usable; afterwards the question goes on.
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.getByRole('button', { name: 'Als Fehlanlage löschen' }).click();
  const question = page.getByRole('alertdialog', { name: 'Als Fehlanlage löschen' });
  await page.clock.fastForward('13:05');
  const extend = page.getByRole('button', { name: 'Sitzung verlängern' });
  await expect(extend).toBeFocused();
  expect.soft(await appearanceProblems(page, 'Warnung über „Löschen“')).toEqual([]);
  await extend.click();
  await expect(extend).toHaveCount(0);
  await expect(question.getByRole('button', { name: 'Abbrechen' })).toBeFocused();

  // After the end of the session nothing of the mandate stays visible (FR-025).
  // The XSRF cookie outlives the session, so only the others go.
  await page.context().clearCookies({ name: /^(?!XSRF-TOKEN$)/ });
  await question.getByRole('button', { name: 'Endgültig löschen' }).click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Ihre Sitzung ist abgelaufen.')).toBeVisible();
  await expect(page.getByText('Hof Langdialog')).toHaveCount(0);
  await goBackAfterLogout(page);
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Hof Langdialog')).toHaveCount(0);
  await expect(question).toHaveCount(0);
});

/** Width of the form beside the mandate at the usual font size (30 rem), in pixels. */
const FORM_WIDTH = 480;

/**
 * Creates a mandate with positions, long enough to scroll, and opens it.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function openLongMandate(page: Page, name: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    livestock: '23800.00',
    householdContents: '50000.00',
  });
  await page.goto(`/mandate/${id}`);
  await expect(page.getByRole('region', { name: 'Versionen' })).toContainText('Noch keine Version');
  return id;
}

/**
 * Opens the form for a new position.
 *
 * @param page the page of the mandate
 * @returns the form
 */
async function openPositionForm(page: Page): Promise<Locator> {
  await page.getByRole('button', { name: 'Position hinzufügen' }).click();
  const form = page.getByRole('dialog', { name: 'Position hinzufügen' });
  await expect(form.getByRole('heading', { name: 'Position hinzufügen' })).toBeFocused();
  return form;
}

/**
 * Tries to focus every element outside the open form.
 *
 * @param page the page
 * @returns the names of those that take the focus; the reading area by its role
 */
async function focusableOutside(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const form = document.querySelector('[role="dialog"]');
    const before = document.activeElement as HTMLElement;
    const names: string[] = [];
    for (const element of document.querySelectorAll<HTMLElement>('body *')) {
      if (form?.contains(element) !== false || element.tabIndex < 0) {
        continue;
      }
      element.focus({ preventScroll: true });
      if (document.activeElement === element) {
        const title = element.getAttribute('aria-labelledby');
        const name = title === null ? element : document.getElementById(title);
        names.push((name?.textContent ?? '').trim());
      }
    }
    before.focus({ preventScroll: true });
    return names;
  });
}

/**
 * The distance of an element from the upper edge of the window.
 *
 * @param element the element
 * @returns the distance in pixels
 */
async function top(element: Locator): Promise<number> {
  return element.evaluate((node) => node.getBoundingClientRect().top);
}

test('US2-6, US2-7: Formular neben dem lesbaren, gesperrten Mandat', async ({ page }) => {
  test.slow();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.114');
  await page.setViewportSize({ width: 1280, height: 800 });
  await openLongMandate(page, 'Hof Nebenan');
  const opener = page.getByRole('button', { name: 'Position hinzufügen' });
  const logout = page.getByRole('button', { name: 'Abmelden' });
  const mandate = page.getByRole('region', { name: /^Mandat \d{5} – / });

  // The page becomes narrower, but what was clicked stays where it is.
  await opener.evaluate((button) => {
    button.scrollIntoView({ block: 'center' });
  });
  const before = await top(opener);
  const form = await openPositionForm(page);
  expect(Math.abs((await top(opener)) - before)).toBeLessThan(2);
  expect(await form.boundingBox()).toEqual({
    x: 1280 - FORM_WIDTH,
    y: 0,
    width: FORM_WIDTH,
    height: 800,
  });
  await expect(form).not.toHaveAttribute('aria-modal');
  const edges = await page
    .locator('header, main')
    .evaluateAll((parts) => parts.map((part) => part.getBoundingClientRect().right));
  expect(Math.max(...edges)).toBeLessThanOrEqual(1280 - FORM_WIDTH);

  // Locked, and recognisable as such; only „Abmelden“ and the area to read remain.
  const number = await page.getByRole('heading', { level: 1 }).textContent();
  expect(await focusableOutside(page)).toEqual(['Abmelden', number]);
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  const menuItem = page.getByRole('link', { name: 'Meine Mandate' });
  await menuItem.click({ force: true });
  await expect(form).toBeVisible();
  await expect(menuItem).toHaveCSS('text-decoration-line', 'none');
  await expect(page.getByText('Hofweg 3')).toBeVisible();

  await test.info().attach('Formular neben dem Mandat, Fenster', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  // Reading with mouse and keyboard; the form keeps its place and the inputs.
  const title = form.getByLabel(/^Titel/);
  await title.fill('Traktor');
  await page.mouse.move(200, 400);
  const start = await page.evaluate(() => scrollY);
  await page.mouse.wheel(0, 300);
  await expect.poll(() => page.evaluate(() => scrollY)).toBeGreaterThan(start + 200);
  await page.mouse.move(1100, 400);
  const read = await page.evaluate(() => scrollY);
  await page.mouse.wheel(0, 3000);
  await expect.poll(() => form.evaluate((box) => box.scrollTop)).toBeGreaterThan(100);
  await page.mouse.wheel(0, 3000);
  expect(await page.evaluate(() => scrollY)).toBe(read);
  await mandate.focus();
  await page.evaluate(() => {
    scrollTo(0, 0);
  });
  await page.keyboard.press('PageDown');
  await expect.poll(() => page.evaluate(() => scrollY)).toBeGreaterThan(300);
  await expect(title).toHaveValue('Traktor');

  // Only the arrangement follows the width.
  await title.focus();
  await page.setViewportSize({ width: 320, height: 800 });
  await expect(form).toHaveAttribute('aria-modal', 'true');
  expect(await form.boundingBox()).toEqual({ x: 0, y: 0, width: 320, height: 800 });
  await expect(title).toBeFocused();
  await expect(title).toHaveValue('Traktor');
  await expect(logout).toBeDisabled();
  expect(await focusableOutside(page)).toEqual([]);
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(title).toBeFocused();
  await expect(logout).toBeEnabled();
  expect.soft(await appearanceProblems(page, 'Position hinzufügen')).toEqual([]);

  // Closing keeps what is read, far away from the button that opened the form.
  const line = page.getByRole('heading', { name: /^4\. Häusliches Inventar/ });
  await line.evaluate((heading) => {
    heading.scrollIntoView({ block: 'center' });
  });
  const place = await top(line);
  await form.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(form).toHaveCount(0);
  await expect(opener).toBeFocused();
  expect(Math.abs((await top(line)) - place)).toBeLessThan(24);
  await expect(page.locator(':disabled, [aria-disabled]')).toHaveCount(0);

  for (const [button, name] of [
    ['Raum oder Gruppe hinzufügen', 'Raum hinzufügen'],
    ['Gebäude hinzufügen', 'Gebäude hinzufügen'],
  ] as const) {
    await page.getByRole('button', { name: button }).click();
    const other = page.getByRole('dialog', { name });
    expect.soft(await appearanceProblems(page, name)).toEqual([]);
    await other.getByRole('button', { name: 'Abbrechen' }).click();
  }

  // The inputs stayed as a draft; its offer gets the first focus and then gives it to the form.
  await opener.click();
  const proceed = form.getByRole('button', { name: 'Entwurf fortsetzen' });
  await expect(proceed).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(form.getByRole('heading', { name: 'Position hinzufügen' })).toBeFocused();
  await expect(title).toHaveValue('Traktor');

  // „Abmelden“ asks above the form.
  await title.fill('Mähwerk');
  await logout.click();
  const question = page.getByRole('alertdialog', { name: 'Abmelden?' });
  await expect(question).toBeVisible();
  await expectFocusStays(page, question);
  await question.getByRole('button', { name: 'Abbrechen' }).click();
  await expect(title).toHaveValue('Mähwerk');
  await expect(logout).toBeFocused();
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await logout.click();
  await question.getByRole('button', { name: /Abmelden/ }).click();
  await expect(page.getByRole('heading', { name: 'Anmelden' })).toBeVisible();
  await expect(page.getByText('Hof Nebenan')).toHaveCount(0);
  await expect(page.getByText('Mähwerk')).toHaveCount(0);
  expect(breaches).toEqual([]);
});

test('US2-6: Trefferliste, fremde Änderung und fehlende Gestaltung', async ({ page }) => {
  test.slow();
  await loggedInAs(page, 'e2e.115');
  await page.setViewportSize({ width: 1440, height: 800 });
  const id = await openLongMandate(page, 'Hof Suchfeld');
  const search = page.getByLabel(/^Positionen im Entwurf/);
  await search.fill('Bestand');
  await search.press('Enter');
  const hits = page.getByRole('region', { name: 'Gefundene Positionen' });
  await expect(hits.getByText('3 Treffer')).toBeVisible();
  const heading = page.getByRole('heading', { level: 1 });

  // Three columns need 90 rem; below that the hits move above the page.
  const form = await openPositionForm(page);
  for (const [width, beside] of [
    [1440, true],
    [1424, false],
    [1024, false],
  ] as const) {
    await page.setViewportSize({ width, height: 800 });
    const [list, text] = [await hits.boundingBox(), await heading.boundingBox()];
    expect((list?.x ?? 0) + (list?.width ?? 0) <= (text?.x ?? 0), String(width)).toBe(beside);
    expect((list?.x ?? 0) + (list?.width ?? 0)).toBeLessThanOrEqual(width - FORM_WIDTH);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
  await expect(hits.getByRole('button', { name: 'Trefferliste schließen' })).toBeDisabled();
  expect.soft(await appearanceProblems(page, 'Treffer, Mandat und Formular')).toEqual([]);

  await test.info().attach('Treffer, Mandat und Formular, Fenster', {
    body: await page.screenshot(),
    contentType: 'image/png',
  });

  // Someone changes the mandate meanwhile: the server refuses, the inputs stay (FR-024).
  const title = form.getByLabel(/^Titel/);
  await title.fill('Ladewagen');
  await form.getByLabel(/^Betrag je Stück/).fill('5.000');
  const second = await page.context().newPage();
  await second.goto('/mandate');
  await addWholeSumPositions(second, id, { livestock: '100.00' });
  await second.close();
  await form.getByRole('button', { name: 'Speichern' }).click();
  await expect(form.getByRole('alert')).toBeVisible();
  await expect(title).toHaveValue('Ladewagen');
  await expect(page.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await form.getByRole('button', { name: 'Abbrechen' }).click();

  // Neither the list hides an opened position nor the element with the focus (FR-013).
  await page.setViewportSize({ width: 320, height: 640 });
  await hits.getByRole('link').nth(1).click();
  const opened = page.locator('.target-position');
  await expect(opened).toBeInViewport();
  const list = await hits.boundingBox();
  expect(await top(opened)).toBeGreaterThanOrEqual((list?.y ?? 0) + (list?.height ?? 0));
  await page.evaluate(() => {
    scrollTo(0, 0);
  });
  await page.getByRole('link', { name: 'Zugang verwalten' }).focus();
  for (const key of ['Tab', 'Shift+Tab']) {
    expect.soft((await walk(page, key, 30)).problems, key).toEqual([]);
  }

  // Without the stylesheets everything stands in the text of the page, but the lock holds.
  const plain = await page.context().newPage();
  await plain.route('**/*.css', (route) => route.abort());
  await plain.goto(`/mandate/${id}`);
  const plainForm = await openPositionForm(plain);
  expect(await plainForm.evaluate((box) => getComputedStyle(box).position)).toBe('static');
  await expect(plain.getByRole('button', { name: 'Kündigen' })).toBeDisabled();
  await expect(plain.getByRole('link', { name: 'Meine Mandate' })).not.toHaveAttribute('href');
  const name = await plain.getByRole('heading', { level: 1 }).textContent();
  expect(await focusableOutside(plain)).toEqual(['Abmelden', name]);
});

/**
 * The pages of the second step (tasks.md T054).
 *
 * @param id a mandate that has a closed version 1
 * @returns the paths
 */
function pagesOf(id: string): readonly string[] {
  return [
    '/mandate/neu',
    '/mandate/uebernahme',
    `/mandate/${id}`,
    `/mandate/${id}/bearbeiten`,
    `/mandate/${id}/version/1`,
    '/entwuerfe',
  ];
}

/** A PNG of one pixel. */
const PNG = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  'base64',
);

/** Two files of the old system: one without number and date, one that is refused. */
const PREVIEW = {
  entries: [
    {
      entryId: 'a'.repeat(64),
      entryName: 'Hof Altbestand.vera',
      status: 'IMPORTABLE',
      needsMandateNumber: true,
      needsValidFrom: true,
      mandateNumber: null,
      policyholderName: 'Hof Altbestand',
      totalSumNew: '188040.00',
      lastPrintTotal: '1040.00',
      validFrom: null,
      positionCount: 3,
      notes: [{ code: 'NOTES_TOO_LONG' }],
      errors: [],
    },
    {
      entryId: 'b'.repeat(64),
      entryName: 'Unlesbar.vera',
      status: 'REJECTED',
      needsMandateNumber: false,
      needsValidFrom: false,
      positionCount: 0,
      notes: [],
      errors: [{ code: 'FILE_UNREADABLE' }],
    },
  ],
  skipped: [],
};

/**
 * Switches the import from the old system on for this page only, with an invented preview. The real
 * switch counts for every other test.
 *
 * @param page the page
 */
async function offerImport(page: Page): Promise<void> {
  await page.route('**/api/legacy-import/status', (route) =>
    route.fulfill({ json: { enabled: true } }),
  );
  await page.route('**/api/legacy-import/preview', (route) => route.fulfill({ json: PREVIEW }));
}

/**
 * Creates a mandate whose version 1 is closed and whose version 2 is open, with a room, a second
 * building and a photo, and opens its page.
 *
 * @param page the logged in page
 * @param name the name of the policyholder
 * @returns the public ID
 */
async function openVersionedMandate(page: Page, name: string): Promise<string> {
  const id = await createFarmMandate(page, name);
  await addWholeSumPositions(page, id, {
    deadStock: { amount: '29750.00', quantity: '4' },
    householdContents: '50000.00',
  });
  for (const amount of ['23800.00', '900.00', '4711.50']) {
    await addWholeSumPositions(page, id, { livestock: amount });
  }
  await closeVersion(page, id);
  await page.goto(`/mandate/${id}`);
  await page.getByRole('button', { name: 'Versicherungsschein aktualisieren' }).click();
  await page.getByRole('button', { name: 'Raum oder Gruppe hinzufügen' }).click();
  const room = page.getByRole('dialog', { name: 'Raum hinzufügen' });
  await room.getByLabel(/^Art/).selectOption('KITCHEN');
  await room.getByRole('button', { name: 'Speichern' }).click();
  await expect(room).toHaveCount(0);
  await page.getByRole('button', { name: 'Gebäude hinzufügen' }).click();
  const building = page.getByRole('dialog', { name: 'Gebäude hinzufügen' });
  await building.getByLabel(/^Bezeichnung/).fill('Altenteil');
  await building.getByRole('button', { name: 'Speichern' }).click();
  await expect(building).toHaveCount(0);
  await page
    .getByLabel('Foto hinzufügen')
    .first()
    .setInputFiles({ name: 'foto.png', mimeType: 'image/png', buffer: PNG });
  await expect(page.getByLabel('Foto ersetzen')).toHaveCount(1);
  return id;
}

/**
 * Looks for fields that break the rules for forms (FR-008): the label stands above its field, and
 * the field in a section with an edge.
 *
 * @param page the page
 * @returns the problems
 */
async function formProblems(page: Page): Promise<string[]> {
  return page.locator('main form').evaluate((form) => {
    const problems: string[] = [];
    for (const field of form.querySelectorAll('.field')) {
      const label = field.querySelector('label');
      const control = field.querySelector('input, select, textarea, output');
      if (label === null || control === null) {
        continue;
      }
      const name = label.textContent;
      const [above, below] = [label.getBoundingClientRect(), control.getBoundingClientRect()];
      if (above.bottom > below.top || Math.abs(above.left - below.left) > 1) {
        problems.push(`${name}: Beschriftung nicht über dem Feld`);
      }
      const section = field.closest('fieldset');
      if (section === null || getComputedStyle(section).borderTopWidth !== '1px') {
        problems.push(`${name}: nicht in einem Abschnitt`);
      }
    }
    return problems;
  });
}

/**
 * Looks for field errors that do not stand directly at their field, or whose field does not differ
 * without colour (FR-009).
 *
 * @param page the page
 * @returns the number of errors, and the problems
 */
async function errorProblems(
  page: Page,
): Promise<{ readonly count: number; readonly problems: string[] }> {
  return page.locator('main form').evaluate((form) => {
    const problems: string[] = [];
    const errors = form.querySelectorAll('.field-error');
    for (const error of errors) {
      const control = error.parentElement?.querySelector('input, select, textarea');
      const name = error.parentElement?.querySelector('label')?.textContent ?? error.textContent;
      if (control?.getAttribute('aria-invalid') !== 'true') {
        problems.push(`${name}: nicht als fehlerhaft gekennzeichnet`);
      } else if (getComputedStyle(control).borderTopWidth !== '2px') {
        problems.push(`${name}: Feld nur an der Farbe erkennbar`);
      }
      if (control?.getAttribute('aria-describedby')?.includes(error.id) !== true) {
        problems.push(`${name}: Meldung nicht mit dem Feld verbunden`);
      }
      const distance =
        error.getBoundingClientRect().top - (control?.getBoundingClientRect().bottom ?? 0);
      if (distance < 0 || distance > 64) {
        problems.push(`${name}: Meldung nicht am Feld (${String(distance)})`);
      }
      if (getComputedStyle(error, '::before').content === 'none') {
        problems.push(`${name}: Meldung ohne Zeichen`);
      }
    }
    return { count: errors.length, problems };
  });
}

/**
 * Measures where the first text of each element ends, for example of amounts below each other.
 *
 * @param elements the elements
 * @returns the different right edges, rounded to pixels
 */
async function rightEdges(elements: Locator): Promise<number[]> {
  const edges = await elements.evaluateAll((found) =>
    found.map((element) => {
      const range = document.createRange();
      range.selectNodeContents(element.firstChild ?? element);
      return Math.round(range.getBoundingClientRect().right);
    }),
  );
  return [...new Set(edges)];
}

/**
 * The value of an entry by its label.
 *
 * @param area the area
 * @param label the label
 * @returns the values
 */
function values(area: Locator, label: string | RegExp): Locator {
  const term = area.page().getByRole('term').filter({ hasText: label });
  return area.locator('.entry').filter({ has: term }).locator('dd');
}

test('US2-1, US2-2: Formular in Abschnitten, Fehler direkt am Feld, nur mit der Tastatur', async ({
  page,
}) => {
  test.slow();
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.122');
  await page.goto('/mandate/neu');
  await expect(page.getByRole('heading', { name: 'Neues Mandat' })).toBeVisible();
  expect(await formProblems(page)).toEqual([]);
  const save = page.getByRole('button', { name: 'Mandat anlegen' });
  await expect(page.locator('main .primary')).toHaveCount(1);
  await expect(save).toHaveClass('primary');
  await save.click();
  const street = page.locator('.field', { has: page.getByLabel(/^Straße/) });
  await expect(street.locator('.field-error')).toBeVisible();
  const { count, problems } = await errorProblems(page);
  expect(count).toBeGreaterThan(5);
  expect(problems).toEqual([]);
  expect.soft(await appearanceProblems(page, 'Neues Mandat mit Fehlern')).toEqual([]);

  /**
   * Goes on with the Tab key to a field and types.
   *
   * @param label the beginning of the label
   * @param text the keys
   */
  const type = async (label: string, text: string): Promise<void> => {
    /**
     * Whether the field has the focus.
     *
     * @returns true if it does
     */
    const reached = (): Promise<boolean> =>
      page.evaluate((beginning) => {
        const field = document.activeElement as HTMLInputElement | null;
        return field?.labels?.[0]?.textContent.trim().startsWith(beginning) === true;
      }, label);
    // A date field alone takes four steps: day, month, year and calendar.
    for (let step = 0; step < 30 && !(await reached()); step += 1) {
      await page.keyboard.press('Tab');
    }
    expect(await reached(), label).toBe(true);
    await page.keyboard.type(text);
  };
  await page.locator('h1').click();
  await type('Firma', 'Hof Tastatur');
  await type('Straße', 'Hofweg');
  await type('Hausnummer', '3');
  await type('Postleitzahl', '84028');
  await type('Ort', 'Landshut');
  await type('Ja', '');
  await page.keyboard.press('ArrowDown');
  await type('Gültig ab', '01012026');
  await page.keyboard.press('Enter');
  const title = page.getByRole('heading', { name: /^Mandat \d{5} – Hof Tastatur$/ });
  await expect(title).toBeVisible();

  // The insured sums follow in the version in progress (033 FR-001, FR-003).
  await page.getByRole('link', { name: 'Bearbeiten' }).click();
  const sums = page.getByRole('group', { name: 'Versicherungssummen in Euro' });
  await expect(sums.locator('input')).toHaveCount(3);
  expect(await rightEdges(sums.locator('output'))).toHaveLength(1);
  await expect(sums.locator('input').first()).toHaveCSS('text-align', 'end');
  for (const sum of await sums.locator('input').all()) {
    await sum.fill('');
  }
  // The form itself finds the empty amounts.
  await page.getByRole('button', { name: 'Änderungen speichern' }).click();
  await expect(page.getByText('Bitte die markierten Felder prüfen.')).toBeVisible();
  expect(await errorProblems(page)).toEqual({ count: 3, problems: [] });
  await page.locator('h1').click();
  await type('5. ', '100');
  await type('6. ', '100');
  await type('7. ', '0');
  await page.keyboard.press('Enter');
  await expect(title).toBeVisible();
  await expect(page.getByText(/^100,00/).first()).toBeVisible();
  expect(breaches).toEqual([]);
});

test('US2-1, FR-010, FR-023: Seiten zum Mandat, Entwürfe und Übernahme', async ({ page }) => {
  test.setTimeout(240_000);
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.123');
  const id = await openVersionedMandate(page, 'Hof Übersichtlich');

  // Sections with an edge, the status as a mark, one main action.
  await expect(page.locator('.status .badge')).toHaveText('aktiv');
  await expect(page.locator('main .primary')).toHaveText('Version abschließen …');
  for (const name of ['Versicherungsnehmer', 'Adresse', 'Daten', 'Versionen']) {
    const section = page.getByRole('region', { name, exact: true });
    await expect(section, name).toHaveCSS('border-top-width', '1px');
  }

  // Amounts stand under each other, their digits equally wide.
  const sums = page.getByRole('region', { name: 'Versicherungssummen in Euro' });
  expect(await rightEdges(values(sums, /^([1-7]|Gesamte)/))).toHaveLength(1);
  const livestock = page.getByRole('region', { name: '3. Lebendes Inventar' });
  const amounts = values(livestock, 'Betrag');
  await expect(amounts).toHaveCount(3);
  expect(await rightEdges(amounts)).toHaveLength(1);
  for (const amount of [amounts.first(), values(sums, /^3\./)]) {
    await expect(amount).toHaveCSS('font-variant-numeric', 'tabular-nums');
  }

  // Narrow rows, also with their buttons; the heading of the sum stays while they scroll.
  const row = await livestock.getByRole('listitem').first().boundingBox();
  expect(row?.height).toBeLessThan(110);
  await page.setViewportSize({ width: 1280, height: 260 });
  await livestock
    .getByRole('listitem')
    .nth(2)
    .evaluate((item) => {
      item.scrollIntoView({ block: 'end' });
    });
  expect(await top(livestock.getByRole('heading', { level: 3 }))).toBe(0);
  await page.setViewportSize({ width: 1280, height: 900 });

  // „Foto ersetzen“ deletes the old photo at once, so it looks final (FR-012).
  const replace = page.locator('label', { hasText: 'Foto ersetzen' });
  await expect(replace).toHaveCSS('border-top-width', '2px');
  expect(await replace.evaluate((label) => getComputedStyle(label, '::before').content)).not.toBe(
    'none',
  );

  // The keyboard reaches everything, never behind a heading that stays.
  await page.locator('h1').click();
  for (const key of ['Tab', 'Shift+Tab']) {
    const { problems, names } = await walk(page, key, 60);
    expect.soft(problems, key).toEqual([]);
    // Once around the whole page; a focus lost on the way would count as well.
    expect
      .soft(
        names.filter((name) => name === OUTSIDE),
        key,
      )
      .toHaveLength(1);
  }

  // A draft: hint at the field, offer and list.
  await page.goto(`/mandate/${id}/bearbeiten`);
  expect(await formProblems(page)).toEqual([]);
  await expect(page.locator('main .primary')).toHaveText('Änderungen speichern');
  await page.getByLabel('Telefon', { exact: true }).fill('0123 456');
  await expect(page.getByText(/^Entwurf gesichert um/)).toBeVisible();
  await page.reload();
  const discard = page.getByRole('button', { name: 'Entwurf verwerfen' });
  const proceed = page.getByRole('button', { name: 'Entwurf fortsetzen' });
  await expect(proceed).toBeFocused();
  await expect(proceed).toHaveClass('primary');
  await expect(discard).toHaveClass('danger');
  expect(await gap(proceed, discard)).toBeGreaterThanOrEqual(DISTANCE);
  expect.soft(await appearanceProblems(page, 'Angebot eines Entwurfs')).toEqual([]);

  await offerImport(page);
  for (const path of pagesOf(id)) {
    await page.goto(path);
    await expect(page.locator('h1')).toBeVisible();
    await expect(page.locator('main [aria-busy="true"]')).toHaveCount(0);
    if (path.endsWith('/version/1')) {
      const cells = page
        .getByRole('table')
        .getByRole('row')
        .locator('td:last-child')
        .filter({ hasText: ',' });
      await expect(cells.first()).toHaveCSS('text-align', 'end');
    }
    const name = path.replace(id, 'id');
    expect.soft(await appearanceProblems(page, name)).toEqual([]);
  }

  await page.getByRole('button', { name: 'Löschen' }).click();
  await expect(page.getByRole('alertdialog', { name: 'Entwurf löschen' })).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Entwurf löschen')).toEqual([]);

  await page.goto('/mandate/uebernahme');
  await page
    .getByLabel('Datei (.zip oder .vera)')
    .setInputFiles({ name: 'alt.zip', mimeType: 'application/zip', buffer: Buffer.from('x') });
  await expect(page.locator('main .primary')).toHaveText('Vorschau anzeigen');
  await page.getByRole('button', { name: 'Vorschau anzeigen' }).click();
  await expect(page.locator('main .primary')).toHaveText('Ausgewählte übernehmen');
  await page.getByRole('button', { name: 'Ausgewählte übernehmen' }).click();
  await expect(page.getByRole('alert')).toBeVisible();
  expect.soft(await appearanceProblems(page, 'Vorschau der Übernahme')).toEqual([]);
  expect(breaches).toEqual([]);
});

test('US2-3, SC-002: jeder übrige Dialog zum Mandat', async ({ page }) => {
  test.setTimeout(300_000);
  const breaches = await watchProtection(page);
  await loggedInAs(page, 'e2e.124');
  const id = await openVersionedMandate(page, 'Hof Dialoge');

  /**
   * Opens a dialog, checks it and cancels it.
   *
   * @param button the button that opens it
   * @param name the title
   */
  const check = async (button: Locator, name: string | RegExp): Promise<void> => {
    await button.click();
    const dialog = page.getByRole('dialog', { name }).or(page.getByRole('alertdialog', { name }));
    await expect(dialog).toBeVisible();
    expect(await dialog.locator('.primary, .danger').count(), String(name)).toBe(1);
    expect.soft(await appearanceProblems(page, String(name))).toEqual([]);
    await dialog.getByRole('button', { name: 'Abbrechen' }).click();
    await expect(dialog).toHaveCount(0);
  };
  /**
   * A button of the page.
   *
   * @param name its name
   * @returns the first one
   */
  const button = (name: string): Locator => page.getByRole('button', { name, exact: true }).first();
  await check(button('Löschen'), 'Position löschen');
  await check(button('Foto entfernen'), 'Foto entfernen');
  await check(button('Raum „Küche“ löschen'), 'Raum löschen');
  await check(button('Raum „Küche“ bearbeiten'), 'Raum ändern');
  await check(button('Gebäude „Altenteil“ bearbeiten'), 'Gebäude bearbeiten');
  await check(button('Gebäude „Altenteil“ löschen'), 'Gebäude löschen');
  await check(button('Version verwerfen …'), 'Version 2 verwerfen');
  await check(button('Version abschließen …'), 'Version 2 abschließen');

  await page.getByRole('button', { name: 'Kündigen' }).click();
  await page.getByLabel('Eingang der Kündigung').fill('2026-06-30');
  await page
    .getByRole('dialog', { name: 'Kündigung erfassen' })
    .getByRole('button', { name: 'Kündigung erfassen' })
    .click();
  await expect(page.getByRole('dialog')).toHaveCount(0);
  await expect(page.locator('.status .badge')).toHaveCSS('border-top-style', 'dashed');
  await check(button('Kündigung zurücknehmen'), 'Kündigung zurücknehmen');
  await check(button('Kündigung irrtümlich erfasst'), 'Kündigung irrtümlich erfasst');
  await check(button('Kündigungsschreiben hinzufügen'), 'Kündigungsschreiben hinzufügen');

  // The states after the end of a contract, shown without waiting for them.
  await page.route(`**/api/mandates/${id}`, async (route) => {
    const response = await route.fetch();
    const mandate = (await response.json()) as object;
    await route.fulfill({
      response,
      json: { ...mandate, status: 'ARCHIVED', objectionPossibleUntil: null },
    });
  });
  await page.goto(`/mandate/${id}`);
  await expect(page.locator('.status .badge')).toHaveCSS('border-top-style', 'double');
  await check(button('Einzugsermächtigung widerrufen'), 'Einzugsermächtigung widerrufen');

  // A termination taken back, with its letter, while an objection is still possible.
  await page.unroute(`**/api/mandates/${id}`);
  await page.route(`**/api/mandates/${id}`, async (route) => {
    const response = await route.fetch();
    const mandate = (await response.json()) as object;
    const letter = { mediaType: 'application/pdf', bytes: 4711, storedAt: '2026-07-01T10:00:00Z' };
    await route.fulfill({
      response,
      json: {
        ...mandate,
        termination: null,
        pastTerminations: [
          {
            number: 1,
            kind: 'ORDINARY',
            receivedOn: '2026-06-30',
            endsOn: '2026-12-31',
            letter,
            end: 'REVOKED',
            revokedOn: '2026-07-15',
            revocationLetter: null,
          },
        ],
        revocationUndo: { archivesImmediately: false },
        lettersAddable: true,
        objectionPossibleUntil: '2099-12-31',
      },
    });
  });
  await page.goto(`/mandate/${id}`);
  await check(button('Rücknahme irrtümlich erfasst'), 'Rücknahme irrtümlich erfasst');
  await check(button('Kündigungsschreiben ersetzen'), 'Kündigungsschreiben ersetzen');
  await check(button('Kündigungsschreiben entfernen'), 'Kündigungsschreiben entfernen');
  await check(button('Widerspruch erfassen'), 'Widerspruch erfassen');
  await button('Widerspruch erfassen').click();
  await page.getByLabel('Eingang des Widerspruchs').fill('2026-06-30');
  await check(button('Weiter'), /^Widerspruch mit Eingang am/);

  // Leaving a form with changes.
  await page.goto('/einstellungen');
  await page.getByLabel(/^Name/).fill('Vera Beispiel');
  await page.getByRole('link', { name: 'Entwürfe' }).click();
  const leaving = page.getByRole('alertdialog', { name: 'Änderungen verwerfen?' });
  await expect(leaving.locator('.primary, .danger')).toHaveClass('danger');
  expect.soft(await appearanceProblems(page, 'Änderungen verwerfen')).toEqual([]);
  expect(breaches).toEqual([]);
});

test('US4-1, US4-5: Mandatsseiten mit doppelt so großer Schrift und im Kontrastmodus', async ({
  page,
  baseURL,
}) => {
  test.setTimeout(180_000);
  await loggedInAs(page, 'e2e.125');
  const id = await openVersionedMandate(page, 'Hof Großschrift');
  const large = await chromium.launch({ args: ['--blink-settings=defaultFontSize=32'] });
  const zoomed = await large.newPage({
    ...(baseURL === undefined ? {} : { baseURL }),
    storageState: await page.context().storageState(),
    viewport: { width: 320, height: 800 },
  });
  await page.emulateMedia({ forcedColors: 'active' });
  for (const [view, name] of [
    [zoomed, 'Schrift 200 %'],
    [page, 'Kontrastmodus'],
  ] as const) {
    await offerImport(view);
    for (const path of pagesOf(id)) {
      await view.goto(path);
      await expect(view.locator('h1')).toBeVisible();
      await expect(view.locator('main [aria-busy="true"]')).toHaveCount(0);
      const label = `${path.replace(id, 'id')}, ${name}`;
      const wide = await view.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
      );
      expect.soft(wide, `${label}: scrollt seitlich`).toBe(0);
      await test.info().attach(label, {
        body: await wholePage(view),
        contentType: 'image/png',
      });
    }
  }
  await large.close();

  // What only a surface shows elsewhere has an edge here.
  await page.goto(`/mandate/${id}`);
  const group = page.getByRole('region', { name: '3. Lebendes Inventar' });
  await expect(group).toHaveCSS('border-top-width', '1px');
  await page.getByLabel('Foto ersetzen').focus();
  await expect(page.locator('label', { hasText: 'Foto ersetzen' })).toHaveCSS(
    'outline-style',
    'solid',
  );
});
